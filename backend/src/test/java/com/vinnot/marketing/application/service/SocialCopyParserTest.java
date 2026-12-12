package com.vinnot.marketing.application.service;

import com.vinnot.marketing.application.model.FactCheckResult;
import com.vinnot.marketing.domain.exception.InvalidPostCopyException;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopies;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S4, #497 S7: the model's JSON becomes validated copy in both languages, and its verdict becomes a fact-check result. */
class SocialCopyParserTest {
    private final SocialCopyParser parser = new SocialCopyParser();

    @Test
    void readsBothLanguagesAndAppendsEachLegalLine() {
        PostCopies copies = parser.copies(SocialCopyServiceTest.providerCopies("Hola"));
        PostCopy copy = copies.es();
        assertThat(copy.hook()).isEqualTo("Hola");
        assertThat(copy.slides()).as("a generated slide without a layout is a SPOT slide").containsExactly(spot("Uno", "Primero"),
                spot("Dos", "Segundo"), spot("Tres", "Tercero"));
        assertThat(copy.caption()).isEqualTo("Un texto corto.\n\n" + PostLanguage.ES.legalLine());
        assertThat(copy.hashtags()).containsExactlyElementsOf(MarketingFixtures.TAGS);
        assertThat(copy.altText()).isEqualTo("Copa de vino");
        assertThat(copy.cta()).isEqualTo("¿Y tú?");
        assertThat(copies.en().hook()).isEqualTo("Hola (en)");
        assertThat(copies.en().caption()).isEqualTo("A short text.\n\n" + PostLanguage.EN.legalLine());
        assertThat(copies.en().hashtags()).as("English hashtags may differ").containsExactlyElementsOf(MarketingFixtures.TAGS_EN);
    }

    @Test
    void bothLanguagesMustBePresentAndValid() {
        Map<String, Object> withoutEnglish = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        withoutEnglish.remove("en");
        assertThatThrownBy(() -> parser.copies(withoutEnglish)).isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("en: copy is required");

        Map<String, Object> invalidEnglish = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        Map<String, Object> english = new HashMap<>(SocialCopyServiceTest.providerCopy("Hello", "Text", MarketingFixtures.TAGS_EN));
        english.put("hashtags", List.of("#wine"));
        invalidEnglish.put("en", english);
        assertThatThrownBy(() -> parser.copies(invalidEnglish)).isInstanceOf(InvalidPostCopyException.class).hasMessageStartingWith("en: ");

        Map<String, Object> invalidSpanish = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        invalidSpanish.put("es", "texto");
        assertThatThrownBy(() -> parser.copies(invalidSpanish)).isInstanceOf(InvalidPostCopyException.class).hasMessage("es: copy is required");
    }

    @Test
    void missingOrMalformedFieldsAreInvalidCopy() {
        assertThatThrownBy(() -> parser.copies(Map.of("es", Map.of("hook", "Hola"), "en", Map.of("hook", "Hello"))))
                .isInstanceOf(InvalidPostCopyException.class);
        assertThatThrownBy(() -> parser.copies(Map.of("format", "concept", "es", Map.of("hook", "Hola", "slides", "no", "caption", "c",
                "hashtags", List.of(), "altText", "a", "cta", "c")))).isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("slides");
        assertThatThrownBy(() -> parser.copies(Map.of("es", Map.of("hook", "Hola", "slides", List.of("texto"), "caption", "c",
                "hashtags", MarketingFixtures.TAGS, "altText", "a", "cta", "c")))).isInstanceOf(InvalidPostCopyException.class);
    }

    @Test
    void theFactCheckVerdictDefaultsToOkWithoutIssues() {
        assertThat(parser.factCheck(Map.of("ok", true))).isEqualTo(new FactCheckResult(true, List.of()));
        assertThat(parser.factCheck(Map.of("ok", "false", "issues", List.of("Fecha equivocada", 3))))
                .isEqualTo(new FactCheckResult(false, List.of("Fecha equivocada", "3")));
        assertThat(parser.factCheck(Map.of("issues", List.of("algo")))).isEqualTo(new FactCheckResult(false, List.of("algo")));
        assertThat(parser.factCheck(Map.of())).isEqualTo(new FactCheckResult(true, List.of()));
    }

    @Test
    void aMissingTextFieldIsReportedByLanguageAndName() {
        Map<String, Object> withoutHook = new HashMap<>(SocialCopyServiceTest.providerCopy("Hola", "Un texto corto.", MarketingFixtures.TAGS));
        withoutHook.remove("hook");
        Map<String, Object> json = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        json.put("es", withoutHook);
        assertThatThrownBy(() -> parser.copies(json)).isInstanceOf(InvalidPostCopyException.class).hasMessage("es: hook is required");
        assertThatThrownBy(() -> parser.copies(null)).isInstanceOf(InvalidPostCopyException.class);
    }

    @Test
    void theOptionalSharedIllustrationSubjectIsReadAndAnUnusableOneIsDropped() {
        HashMap<String, Object> json = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        assertThat(parser.copies(json).illustration()).isNull();
        json.put("illustration", " a bunch of Merlot grapes on the vine ");
        assertThat(parser.copies(json).es().illustration()).isEqualTo("a bunch of Merlot grapes on the vine");
        assertThat(parser.copies(json).en().illustration()).isEqualTo("a bunch of Merlot grapes on the vine");
        json.put("illustration", "x".repeat(PostCopy.ILLUSTRATION_MAX + 1));
        assertThat(parser.copies(json).illustration()).as("an overlong subject must not discard valid copy").isNull();
        json.put("illustration", 42);
        assertThat(parser.copies(json).illustration()).isEqualTo("42");
    }

    @Test
    void theShapeOfARejectedAnswerNamesItsFieldsAndLengthsWithoutTheText() {
        Map<String, Object> spanish = new HashMap<>(SocialCopyServiceTest.providerCopy("Hola", "Un texto.", List.of("#vinnot")));
        spanish.remove("cta");
        spanish.put("callToAction", 42);
        Map<String, Object> answer = Map.of("es", spanish, "en", "not an object");

        String shape = parser.shape(answer);

        assertThat(shape).contains("es{").contains("hook=4").contains("caption=9").contains("slides=3").contains("hashtags=1")
                .contains("callToAction=Integer").doesNotContain("cta=").contains("en=13").doesNotContain("Hola");
        assertThat(parser.shape(null)).isEqualTo("empty");
    }

    @Test
    void aCaptionThatRepeatsASlideIsRejectedWithTheSlideItRepeats() {
        Map<String, Object> repeating = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        Map<String, Object> english = new HashMap<>(SocialCopyServiceTest.providerCopy("Hello", "A short text.", MarketingFixtures.TAGS_EN));
        english.put("slides", List.of(Map.of("title", "One", "body", "Cool climates keep the acidity of the grape high."),
                Map.of("title", "Two", "body", "Second"), Map.of("title", "Three", "body", "Third")));
        english.put("caption", "Cool climates keep the acidity of the grape high, which is why these wines taste fresh.");
        repeating.put("en", english);

        assertThatThrownBy(() -> parser.copies(repeating)).isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("en: caption repeats the text of slide 1; it must go deeper (the why, an example, a nuance or a "
                        + "practical tip) without repeating the slides");
    }

    @Test
    void eachSlideReadsItsLayoutSpotAndChart() {
        PostCopy copy = parser.copies(withSpanishSlides(List.of(
                Map.of("layout", "spot", "title", "El suelo", "body", "guarda el agua y el calor.", "spot", "Soil-Clay"),
                Map.of("layout", "CHART", "title", "El Merlot", "body", "cuerpo medio, taninos suaves.", "spot", "grape-merlot",
                        "chart", Map.of("kind", "dots", "rows", List.of(Map.of("label", "Cuerpo", "value", 3), Map.of("label", "Taninos", "value", "2")))),
                Map.of("layout", "versus", "title", "Merlot vs Cabernet", "body", "misma familia, otro cuerpo.", "spot", "grape-merlot",
                        "versusSpot", "grape-cabernet-sauvignon", "chart", Map.of("kind", "bars", "rows",
                                List.of(Map.of("label", "Cuerpo", "value", 3, "versus", 5))))))).es();

        assertThat(copy.slides().get(0)).isEqualTo(new PostCopy.Slide("El suelo", "guarda el agua y el calor.", SlideLayout.SPOT,
                SpotKey.SOIL_CLAY, null, null));
        assertThat(copy.slides().get(1)).isEqualTo(new PostCopy.Slide("El Merlot", "cuerpo medio, taninos suaves.", SlideLayout.CHART,
                SpotKey.GRAPE_MERLOT, null, new MiniChart(MiniChart.Kind.DOTS, null, null,
                        List.of(new MiniChart.Row("Cuerpo", 3), new MiniChart.Row("Taninos", 2)))));
        assertThat(copy.slides().get(2)).isEqualTo(new PostCopy.Slide("Merlot vs Cabernet", "misma familia, otro cuerpo.", SlideLayout.VERSUS,
                SpotKey.GRAPE_MERLOT, SpotKey.GRAPE_CABERNET_SAUVIGNON, new MiniChart(MiniChart.Kind.BARS, null, null,
                        List.of(new MiniChart.Row("Cuerpo", 3, 5)))));
    }

    @Test
    void aDesignElementTheModelGotWrongIsDroppedAndTheTextIsKept() {
        Map<String, Object> badChart = Map.of("kind", "pie", "rows", List.of(Map.of("label", "Cuerpo", "value", 3)));
        Map<String, Object> single = Map.of("kind", "dots", "rows", List.of(Map.of("label", "Cuerpo", "value", 3)));
        PostCopy copy = parser.copies(withSpanishSlides(List.of(
                Map.of("layout", "grid", "title", "Uno", "body", "a", "spot", "food-pizza"),
                Map.of("layout", "chart", "title", "Dos", "body", "b", "chart", badChart),
                Map.of("layout", "chart", "title", "Tres", "body", "c", "chart", Map.of("kind", "dots", "rows",
                        List.of(Map.of("label", "Cuerpo", "value", 9)))),
                Map.of("layout", "versus", "title", "Cuatro", "body", "d", "chart", single, "versusSpot", "nope"),
                Map.of("layout", "spot", "title", "Cinco", "body", "e", "chart", single, "versusSpot", "rain")))).es();

        assertThat(copy.slides()).containsExactly(spot("Uno", "a"), spot("Dos", "b"), spot("Tres", "c"),
                new PostCopy.Slide("Cuatro", "d", SlideLayout.VERSUS, null, null, null), spot("Cinco", "e"));
    }

    @Test
    void aGeneratedHeadlineOfMoreThanFiveWordsIsRejected() {
        assertThat(parser.copies(withSpanishSlides(List.of(Map.of("title", "Uno dos tres cuatro cinco", "body", "a"),
                Map.of("title", "B", "body", "b"), Map.of("title", "C", "body", "c")))).es().slides().get(0).title())
                .isEqualTo("Uno dos tres cuatro cinco");
        assertThatThrownBy(() -> parser.copies(withSpanishSlides(List.of(Map.of("title", "Uno dos tres cuatro cinco seis", "body", "a"),
                Map.of("title", "B", "body", "b"), Map.of("title", "C", "body", "c")))))
                .isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("es: slide title \"Uno dos tres cuatro cinco seis\" must be a headline of 2 to 5 words");
    }

    /** A blank title counts no words, so it is reported as missing rather than as a long headline (#556). */
    @Test
    void aBlankGeneratedTitleIsReportedAsRequired() {
        assertThatThrownBy(() -> parser.copies(withSpanishSlides(List.of(Map.of("title", "   ", "body", "a"),
                Map.of("title", "B", "body", "b"), Map.of("title", "C", "body", "c")))))
                .isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("es: slide title is required");
    }

    /** Every slide must be an object of title and body (#556). */
    @Test
    void aSlideThatIsNotAnObjectIsInvalidCopy() {
        Map<String, Object> answer = withSpanishSlides(List.of());
        Map<String, Object> spanish = new HashMap<>(SocialCopyServiceTest.providerCopy("Hola", "Un texto corto.", MarketingFixtures.TAGS));
        spanish.put("slides", List.of(Map.of("title", "A", "body", "a"), "texto", Map.of("title", "C", "body", "c")));
        answer.put("es", spanish);

        assertThatThrownBy(() -> parser.copies(answer))
                .isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("es: slides must be a list of title and body");
    }

    /** A chart whose rows are not objects or whose values are not numbers is dropped and its slide becomes SPOT (#556). */
    @Test
    void aChartWithRowsThatAreNotObjectsOrValuesThatAreNotNumbersIsDropped() {
        PostCopy copy = parser.copies(withSpanishSlides(List.of(
                Map.of("layout", "chart", "title", "Uno", "body", "a", "chart", Map.of("kind", "dots", "rows", List.of("Cuerpo 3"))),
                Map.of("layout", "chart", "title", "Dos", "body", "b", "chart", Map.of("kind", "dots", "rows",
                        List.of(Map.of("label", "Cuerpo", "value", "alto")))),
                Map.of("title", "Tres", "body", "c")))).es();

        assertThat(copy.slides()).containsExactly(spot("Uno", "a"), spot("Dos", "b"), spot("Tres", "c"));
    }

    /** A missing value is shown as null in the shape of a rejected answer, never as a length (#556). */
    @Test
    void theShapeOfARejectedAnswerShowsAMissingValueAsNull() {
        Map<String, Object> spanish = new HashMap<>();
        spanish.put("hook", null);
        Map<String, Object> answer = new HashMap<>();
        answer.put("es", spanish);
        answer.put("en", null);

        assertThat(parser.shape(answer)).isEqualTo("en=null es{hook=null}");
    }

    private static PostCopy.Slide spot(String title, String body) {
        return new PostCopy.Slide(title, body, SlideLayout.SPOT, null, null, null);
    }

    private static Map<String, Object> withSpanishSlides(List<Map<String, Object>> slides) {
        Map<String, Object> answer = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        answer.put("format", "trivia");
        Map<String, Object> spanish = new HashMap<>(SocialCopyServiceTest.providerCopy("Hola", "Un texto corto.", MarketingFixtures.TAGS));
        spanish.put("slides", slides);
        answer.put("es", spanish);
        return answer;
    }

    @Test
    void theAnswerNamesItsCarouselFormat() {
        Map<String, Object> answer = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        answer.put("format", " Concept ");
        assertThat(parser.copies(answer).complete()).isTrue();
        answer.remove("format");
        assertThatThrownBy(() -> parser.copies(answer)).isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("format must be one of concept, scale, versus, region-map, steps, label, myth-reality, trivia, pairing, facts");
        answer.put("format", "listicle");
        assertThatThrownBy(() -> parser.copies(answer)).isInstanceOf(InvalidPostCopyException.class).hasMessageStartingWith("format must be");
    }

    @Test
    void bothLanguagesMustFollowTheFormatAndTheReasonNamesWhatIsMissing() {
        Map<String, Object> versus = withSpanishSlides(List.of(Map.of("layout", "versus", "title", "Merlot vs Cabernet", "body", "a"),
                Map.of("title", "B", "body", "b"), Map.of("title", "C", "body", "c")));
        versus.put("format", "versus");
        assertThatThrownBy(() -> parser.copies(versus)).as("the English copy has no VERSUS slide")
                .isInstanceOf(InvalidPostCopyException.class).hasMessage("en: format versus needs a VERSUS slide");

        Map<String, Object> steps = new HashMap<>(SocialCopyServiceTest.providerCopies("Hola"));
        steps.put("format", "steps");
        assertThatThrownBy(() -> parser.copies(steps)).isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("es: format steps needs 4 to 7 slides, not 3");
    }
}
