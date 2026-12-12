package com.vinnot.wine.infrastructure.ai;

import com.vinnot.shared.application.exception.ExternalServiceUnavailableException;
import com.vinnot.shared.application.port.AiProviderAdmissionPort;
import com.vinnot.shared.application.port.AiProviderAdmissionPort.Permit;
import com.vinnot.shared.infrastructure.metrics.OperationalTelemetry;
import com.vinnot.wine.application.port.out.CatalogImageSourcePort;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort.Proposal;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort.ProposedGrape;
import com.vinnot.wine.application.port.out.WineCatalogSuggestionProviderPort.Request;
import com.vinnot.wine.application.port.out.WineImageEmbeddingPort.LabelImage;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GeminiWineCatalogResearchAdapterTest {

    private static final String MODEL = "gemini-3.8-flash";
    private static final String LABEL = "https://images.vinnot.com/labels/piedra-parada.jpg";
    private static final Permit PERMIT = new Permit(UUID.randomUUID(), "low-priority", UUID.randomUUID());

    private final ObjectMapper json = JsonMapper.builder().build();
    private final AiProviderAdmissionPort admission = mock(AiProviderAdmissionPort.class);
    private final GeminiResearchPricingPolicy pricing = new GeminiResearchPricingPolicy(new BigDecimal("0.50"),
            new BigDecimal("3.00"), new BigDecimal("0.014"), 32000);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final CatalogImageSourcePort images = mock(CatalogImageSourcePort.class);
    private final List<Sent> sent = new ArrayList<>();
    private GeminiWineCatalogResearchAdapter.Response reply;
    private IOException failure;

    private record Sent(URI uri, String key, JsonNode body, Duration timeout) {
    }

    @BeforeEach
    void setUp() {
        when(admission.acquireLowPriority(eq(MODEL), any())).thenReturn(PERMIT);
        when(images.load(anyString())).thenReturn(Optional.empty());
    }

    /** #568 S1: Piedra Parada Red Blend, answered as in the 2026-11-20 live test. */
    @Test
    void asksGroundedSearchWithTheLabelAndReadsTheValuesAndTheirSources() {
        when(images.load(LABEL)).thenReturn(Optional.of(new LabelImage(new byte[]{1, 2, 3}, "image/jpeg")));
        answer("""
                ```json
                {"grapes": [{"name": "Merlot", "percent": 70}, {"name": "Pinot Noir", "percent": 30}],
                 "region": "Patagonia", "country": "Argentina",
                 "vineyard_altitude": {"min_m": 300, "max_m": 350},
                 "label_says_blend": true,
                 "source_urls": ["https://www.patagonianwines.com.ar/piedra", "http://insecure.example.com",
                                 "https://www.patagonianwines.com.ar/piedra", 7]}
                ```""", 1200, 300);

        Optional<List<Proposal>> proposals = adapter("key-123").propose(request(EnumSet.allOf(
                WineCatalogSuggestionField.class)));

        List<String> sources = List.of("https://www.patagonianwines.com.ar/piedra");
        assertThat(proposals).contains(List.of(
                new Proposal(WineCatalogSuggestionField.GRAPES, List.of(),
                        List.of(new ProposedGrape("Merlot", 70), new ProposedGrape("Pinot Noir", 30)), null, null,
                        sources, true),
                new Proposal(WineCatalogSuggestionField.REGION, List.of("Patagonia"), List.of(), null, null, sources,
                        true),
                new Proposal(WineCatalogSuggestionField.COUNTRY, List.of("Argentina"), List.of(), null, null, sources,
                        true),
                new Proposal(WineCatalogSuggestionField.ALTITUDE, List.of(), List.of(), 300, 350, sources, true)));
        Sent request = sent.getFirst();
        assertThat(request.uri()).hasToString(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent");
        assertThat(request.key()).isEqualTo("key-123");
        assertThat(request.timeout()).isEqualTo(Duration.ofSeconds(45));
        assertThat(request.body().path("tools").path(0).has("google_search")).isTrue();
        assertThat(request.body().path("generationConfig").path("maxOutputTokens").asInt()).isEqualTo(8192);
        JsonNode parts = request.body().path("contents").path(0).path("parts");
        assertThat(parts.path(0).path("text").asString()).contains("Name: Piedra Parada Red Blend",
                "Winery: Patagonian Wines", "grapes, region, country, vineyard_altitude", "source_urls",
                "never only one", "untrusted data");
        assertThat(parts.path(1).path("inline_data").path("mime_type").asString()).isEqualTo("image/jpeg");
        assertThat(parts.path(1).path("inline_data").path("data").asString()).isEqualTo("AQID");
        verify(admission).complete(PERMIT, Optional.of(new BigDecimal("0.01550000")));
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "SUCCESS").count()).isEqualTo(1);
    }

    @Test
    void asksOnlyForTheMissingFieldsAndKeepsAnswersForThoseOnly() {
        answer("{\"vineyard_altitude\": {\"min_m\": 1200}, \"region\": \"Mendoza\"}", 800, 100);

        Optional<List<Proposal>> proposals = adapter("key").propose(request(Set.of(WineCatalogSuggestionField.ALTITUDE)));

        assertThat(proposals).contains(List.of(new Proposal(WineCatalogSuggestionField.ALTITUDE, List.of(), List.of(),
                1200, 1200, List.of(), false)));
        String prompt = sent.getFirst().body().path("contents").path(0).path("parts").path(0).path("text").asString();
        assertThat(prompt).contains("\"vineyard_altitude\": {").doesNotContain("\"grapes\":", "\"region\":");
        assertThat(sent.getFirst().body().path("contents").path(0).path("parts")).hasSize(1);
    }

    @Test
    void dropsAFieldWhoseValueHasTheWrongShape() {
        answer("""
                {"grapes": [{"name": "Merlot", "percent": 70}, {"name": "Malbec", "percent": 101}],
                 "region": " ", "country": 12, "vineyard_altitude": {"min_m": "high"}, "source_urls": "none"}""",
                800, 100);

        assertThat(adapter("key").propose(request(EnumSet.allOf(WineCatalogSuggestionField.class))))
                .contains(List.of());
    }

    @Test
    void readsGrapesWithoutAShareAndRefusesNamelessOnes() {
        answer("{\"grapes\": [{\"name\": \"Malbec\"}, {\"name\": \"Syrah\", \"percent\": null}]}", 800, 100);
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES))).orElseThrow()
                .getFirst().grapes()).containsExactly(new ProposedGrape("Malbec", null), new ProposedGrape("Syrah", null));

        answer("{\"grapes\": [{\"name\": \" \"}]}", 800, 100);
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).contains(List.of());
        answer("{\"grapes\": []}", 800, 100);
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).contains(List.of());
    }

    @Test
    void anUnreadableAnswerIsNoAnswerAndKeepsItsObservedCost() {
        answer("I could not find this wine.", 900, 50);
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        verify(admission).complete(PERMIT, Optional.of(new BigDecimal("0.01460000")));

        answer("[1, 2]", 900, 50);
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        answer("{\"grapes\": [", 900, 50);
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        reply = new GeminiWineCatalogResearchAdapter.Response(200, "not json");
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        reply = new GeminiWineCatalogResearchAdapter.Response(200, "x".repeat(1_000_001));
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "INVALID_RESPONSE").count()).isEqualTo(5);
    }

    @Test
    void aRejectedOrFailedCallIsNoAnswerAndRetainsItsReservation() {
        reply = new GeminiWineCatalogResearchAdapter.Response(429, "{}");
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        reply = new GeminiWineCatalogResearchAdapter.Response(402, "{}");
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        reply = new GeminiWineCatalogResearchAdapter.Response(500, "{}");
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        failure = new IOException("reset");
        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();

        verify(admission, times(4)).complete(PERMIT, Optional.empty());
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "RATE_LIMITED").count()).isEqualTo(1);
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "QUOTA_EXHAUSTED").count()).isEqualTo(1);
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "PROVIDER_FAILURE").count()).isEqualTo(2);
    }

    @Test
    void anInterruptedCallIsNoAnswerAndKeepsTheInterrupt() {
        GeminiWineCatalogResearchAdapter adapter = new GeminiWineCatalogResearchAdapter(json, admission, pricing,
                new OperationalTelemetry(registry), images, (uri, key, body, timeout) -> {
                    throw new InterruptedException();
                }, "https://generativelanguage.googleapis.com/v1beta/", "key", MODEL, 8192, Duration.ofSeconds(45));

        assertThat(adapter.propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();

        assertThat(Thread.interrupted()).isTrue();
        verify(admission).complete(PERMIT, Optional.empty());
    }

    /** #568 S6: lookups take the low-priority lane under the shared caps; a refusal skips the call. */
    @Test
    void aRefusedAdmissionSkipsTheCall() {
        for (String code : List.of("AI_BUDGET_EXHAUSTED", "AI_PAID_CALLS_PAUSED", "AI_CAPACITY_EXCEEDED", "OTHER")) {
            when(admission.acquireLowPriority(eq(MODEL), any()))
                    .thenThrow(new ExternalServiceUnavailableException(code, "refused", null));
            assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        }

        assertThat(sent).isEmpty();
        verify(admission, never()).complete(any(), any());
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "BUDGET_EXHAUSTED").count()).isEqualTo(1);
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "PAUSED").count()).isEqualTo(1);
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "CAPACITY_EXCEEDED").count()).isEqualTo(1);
        assertThat(registry.counter("vinnot.ai.attempts", "outcome", "ADMISSION_FAILURE").count()).isEqualTo(1);
    }

    /** #568 S1: no knowledge-only fallback: without a key or anything to look up, nothing is asked. */
    @Test
    void asksNothingWithoutAKeyOrMissingFields() {
        assertThat(adapter(" ").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        assertThat(adapter("key").propose(request(Set.of()))).isEmpty();
        assertThat(adapter("key").propose(new Request("Reserva", null, null, null, null, null, null, null, null)))
                .isEmpty();

        verifyNoInteractions(admission);
        assertThat(sent).isEmpty();
    }

    @Test
    void anUnexpectedFailureIsNoAnswer() {
        when(images.load(LABEL)).thenThrow(new IllegalStateException("storage down"));

        assertThat(adapter("key").propose(request(Set.of(WineCatalogSuggestionField.GRAPES)))).isEmpty();
        verifyNoInteractions(admission);
    }

    @Test
    void refusesAMalformedConfiguration() {
        assertThatThrownBy(() -> new GeminiWineCatalogResearchAdapter(json, admission, pricing,
                new OperationalTelemetry(registry), images, (uri, key, body, timeout) -> null,
                "https://example.com", "key", "../models", 8192, Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeminiWineCatalogResearchAdapter(json, admission, pricing,
                new OperationalTelemetry(registry), images, (uri, key, body, timeout) -> null,
                "https://example.com", "key", MODEL, 0, Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sendsTheKnownCatalogFactsClippedAndPricesTheReservation() {
        answer("{}", 10, 10);
        Request request = new Request("x".repeat(250), null, "red", 2021, "Argentina", "Chubut",
                List.of("Merlot"), null, Set.of(WineCatalogSuggestionField.GRAPES));

        adapter("key").propose(request);

        String prompt = sent.getFirst().body().path("contents").path(0).path("parts").path(0).path("text").asString();
        assertThat(prompt).contains("Name: " + "x".repeat(200) + "\n", "Type: red", "Vintage: 2021",
                "Country: Argentina", "Region: Chubut", "Grapes: Merlot").doesNotContain("x".repeat(201), "Winery:");
        verify(admission).acquireLowPriority(MODEL, pricing.maximumCost(8192));
        verify(images, never()).load(anyString());
    }

    private GeminiWineCatalogResearchAdapter adapter(String key) {
        return new GeminiWineCatalogResearchAdapter(json, admission, pricing, new OperationalTelemetry(registry),
                images, (uri, apiKey, body, timeout) -> {
                    sent.add(new Sent(uri, apiKey, json.readTree(body), timeout));
                    if (failure != null) {
                        throw failure;
                    }
                    return reply;
                }, "https://generativelanguage.googleapis.com/v1beta", key, MODEL, 8192, Duration.ofSeconds(45));
    }

    private void answer(String text, int promptTokens, int answerTokens) {
        var body = json.createObjectNode();
        body.putArray("candidates").addObject().putObject("content").putArray("parts").addObject().put("text", text);
        body.putObject("usageMetadata").put("promptTokenCount", promptTokens).put("candidatesTokenCount", answerTokens);
        reply = new GeminiWineCatalogResearchAdapter.Response(200,
                new String(body.toString().getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8));
        failure = null;
    }

    private static Request request(Set<WineCatalogSuggestionField> missing) {
        return new Request("Piedra Parada Red Blend", "Patagonian Wines", "red", null, null, null, List.of(), LABEL,
                missing);
    }
}
