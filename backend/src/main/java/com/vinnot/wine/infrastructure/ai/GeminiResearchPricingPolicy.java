package com.vinnot.wine.infrastructure.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Conservative cost of one grounded Gemini research call (#568): token prices of the research model plus the fee of a
 * Google Search grounded request, charged on every call because the answer does not say whether a search ran. The
 * admission reserves the maximum before the call and settles the observed cost after it.
 */
@Component
public class GeminiResearchPricingPolicy {

    private static final BigDecimal TOKENS_PER_MILLION = BigDecimal.valueOf(1_000_000);
    private static final int MONEY_SCALE = 8;

    private final BigDecimal inputPerMillion;
    private final BigDecimal outputPerMillion;
    private final BigDecimal groundedRequest;
    private final int maximumInputTokens;

    public GeminiResearchPricingPolicy(
            @Value("${services.google.gemini.research-pricing.input-per-million-usd:0.50}") BigDecimal inputPerMillion,
            @Value("${services.google.gemini.research-pricing.output-per-million-usd:3.00}") BigDecimal outputPerMillion,
            @Value("${services.google.gemini.research-pricing.grounded-request-usd:0.014}") BigDecimal groundedRequest,
            @Value("${services.google.gemini.research-pricing.maximum-input-tokens:32000}") int maximumInputTokens) {
        if (inputPerMillion.signum() <= 0 || outputPerMillion.signum() <= 0 || groundedRequest.signum() < 0
                || maximumInputTokens < 1) {
            throw new IllegalArgumentException("Gemini research needs positive token prices and an input bound");
        }
        this.inputPerMillion = inputPerMillion;
        this.outputPerMillion = outputPerMillion;
        this.groundedRequest = groundedRequest;
        this.maximumInputTokens = maximumInputTokens;
    }

    /** The most one call may cost: the whole input bound, every requested output token and the grounded fee. */
    public BigDecimal maximumCost(int maximumOutputTokens) {
        if (maximumOutputTokens < 1) {
            throw new IllegalArgumentException("Requested output must be positive");
        }
        return cost(maximumInputTokens, maximumOutputTokens);
    }

    /**
     * The cost the response's {@code usageMetadata} reports: prompt and tool-use prompt tokens as input, answer and
     * thinking tokens as output, plus the grounded fee; empty when the usage is missing or unreadable.
     */
    public Optional<BigDecimal> observedCost(JsonNode usage) {
        long prompt = count(usage, "promptTokenCount");
        long toolPrompt = count(usage, "toolUsePromptTokenCount");
        long answer = count(usage, "candidatesTokenCount");
        long thoughts = count(usage, "thoughtsTokenCount");
        if (!usage.path("promptTokenCount").isIntegralNumber() || prompt < 0 || toolPrompt < 0 || answer < 0
                || thoughts < 0) {
            return Optional.empty();
        }
        return Optional.of(cost(prompt + toolPrompt, answer + thoughts));
    }

    private static long count(JsonNode usage, String field) {
        JsonNode value = usage.path(field);
        if (value.isMissingNode()) {
            return 0;
        }
        return value.isIntegralNumber() && value.canConvertToLong() && value.longValue() >= 0 ? value.longValue() : -1;
    }

    private BigDecimal cost(long input, long output) {
        return inputPerMillion.multiply(BigDecimal.valueOf(input))
                .add(outputPerMillion.multiply(BigDecimal.valueOf(output)))
                .divide(TOKENS_PER_MILLION, MONEY_SCALE, RoundingMode.CEILING)
                .add(groundedRequest);
    }
}
