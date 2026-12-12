package com.vinnot.marketing.application.service;

import com.vinnot.marketing.domain.model.CarouselFormat;
import com.vinnot.marketing.domain.model.DateRule;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopies;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;
import com.vinnot.marketing.domain.model.WineDay;
import com.vinnot.marketing.domain.model.WineDayKind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * S4, #497 S3-S5 and S7: the prompt carries the voice, the pillar brief, the wine day and the bilingual JSON contract. #556
 * S59b: posts answer one everyday question in plain words, define every term on its slide and leave institutional filler out.
 */
class SocialCopyPromptBuilderTest {
    private final SocialCopyPromptBuilder builder = new SocialCopyPromptBuilder();

    @Test
    void theCopyPromptNamesTheVoiceThePillarAndTheDay() {
        String prompt = builder.copyPrompt(MarketingFixtures.WINE_DAY, MarketingFixtures.MERLOT, LocalDate.of(2026, 11, 7));
        assertThat(prompt).contains(SocialCopyPromptBuilder.VOICE, "Celebrate the day.", "International Merlot Day",
                        "Día Internacional del Merlot", "Saturday 7 November 2026", "\"hook\"", "60", "\"slides\"", "3 to 7", "40", "160",
                        "\"caption\"", "600", "\"hashtags\"", "5 to 10", "#vinnot", "\"altText\"", "200", "\"cta\"")
                .doesNotContain(PostLanguage.ES.legalLine(), PostLanguage.EN.legalLine(), "vinnot.com/share");
    }

    @Test
    void oneAnswerCarriesTheSpanishAndTheEnglishCopyAndTheSharedIllustration() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains("\"es\": COPY", "\"en\": COPY", "Spanish and English hashtags may differ",
                "an adaptation, not a word-for-word translation", "N facts about X.");
    }

    @Test
    void theVoiceIsGlobalRefinedAndNeutralWithoutArgentineFramingOrALocalTime() {
        String prompt = builder.copyPrompt(MarketingFixtures.WINE_DAY, MarketingFixtures.MERLOT, LocalDate.of(2026, 11, 7));
        assertThat(prompt).contains("sommelier", "neutral Spanish", "\"tú\"", "no voseo", "no regional slang",
                        "malolactic fermentation", "explained in a few words", "not described as Argentine", "time zone")
                .doesNotContain("rioplatense", "una app argentina", "hora Argentina", "19:00", "anti snob");
    }

    @Test
    void everyPostAnswersOneEverydayQuestionInPlainWordsWithoutClichesOrLocalFolklore() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains(SocialCopyPromptBuilder.DEPTH, "one question a normal person would ask",
                        "why is this wine smoother?", "one idea", "plain words", "el vino es cultura", "local folklore")
                .doesNotContain("already interested wine lovers", "a casual wine drinker would not know",
                        "a specific name (a producer, an appellation, a grape, a person, a rule)");
    }

    @Test
    void everyTechnicalTermIsDefinedOnTheSameSlideItAppearsOn() {
        String prompt = builder.copyPrompt(MarketingFixtures.EDUCATION, null, LocalDate.of(2026, 11, 4));
        assertThat(prompt).contains("defined on the same slide where it appears", "never assume the reader already knows it",
                "a concrete fact, a comparison or an everyday image");
    }

    @Test
    void institutionalFillerIsLeftOut() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains("who created or promotes a day", "associations", "founding dates", "lists of producer names",
                "do not interest readers");
    }

    @Test
    void factsAreRequiredAndAWineDayIsOnlyTheHookForTheGrapeItself() {
        String prompt = builder.copyPrompt(MarketingFixtures.WINE_DAY, MarketingFixtures.MERLOT, LocalDate.of(2026, 11, 7));
        assertThat(prompt).contains("origin and history", "main regions", "body, acidity, tannin, aromatics", "ageing potential",
                        "the day is only the hook", "about the grape or style itself", "No filler",
                        "no jokes at the expense of wine culture")
                .doesNotContain("why the day exists", "at least two concrete facts");
    }

    @Test
    void pairingsGoByCategoryExplainedByStructureAndNeverStreetFood() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains("quesos de pasta dura y madurados (parmesano, pecorino)",
                        "quesos semiduros de tenor graso medio (fontina, gruyère)", "carnes rojas", "carnes blancas", "pescados grasos",
                        "hongos y verduras asadas", "fat, acidity, tannin, salt",
                        "Never street food or fast food (pizza, empanadas, choripán, hamburguesas, alfajores, helado)",
                        "never a single home dish")
                .doesNotContain("comida de todos los días", "maridajes anti snob");
    }

    @Test
    void onlyTheAppFeaturePillarMayNameTheAppAndItsLink() {
        String feature = builder.copyPrompt(MarketingFixtures.APP_FEATURE, null, LocalDate.of(2026, 11, 10));
        assertThat(feature).contains("vinnot.com/share", "Show one feature.").doesNotContain("International");
        String fact = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(fact).contains("Do not mention the app").doesNotContain("vinnot.com/share");
    }

    @Test
    void theFactCheckPromptQuotesBothLanguagesAndAsksForAVerdict() {
        String prompt = builder.factCheckPrompt(MarketingFixtures.COPIES);
        assertThat(prompt).contains("Fact-check", "[es]", "Merlot, el tinto amable", "Burdeos, siglo XVIII.", "Hoy es el día del Merlot.",
                        "[en]", "Merlot, the gentle red", "Bordeaux, 18th century.", "contradicts", "\"ok\"", "\"issues\"", "in Spanish")
                .doesNotContain(PostLanguage.ES.legalLine());
        assertThat(builder.factCheckPrompt(PostCopies.only(PostLanguage.ES, MarketingFixtures.COPY))).contains("[es]").doesNotContain("[en]");
    }

    @Test
    void aNationalWineDayNamesItsCountry() {
        WineDay torrontes = new WineDay("TORRONTES", "Día del Torrontés", "Torrontés Day", WineDayKind.GRAPE, DateRule.parse("fixed:10-04"),
                1, "AR");
        String prompt = builder.copyPrompt(MarketingFixtures.WINE_DAY, torrontes, LocalDate.of(2026, 10, 4));
        assertThat(prompt).contains("That day is Torrontés Day (in Spanish: Día del Torrontés), from AR: the day is only the hook.");
        String international = builder.copyPrompt(MarketingFixtures.WINE_DAY, MarketingFixtures.MERLOT, LocalDate.of(2026, 11, 7));
        assertThat(international).contains("(in Spanish: Día Internacional del Merlot): the day").doesNotContain(", from ");
    }

    @Test
    void theCopyPromptAsksForAnEnglishIllustrationSubjectWithoutTextOrPeople() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains("\"illustration\": \"in English").contains(String.valueOf(PostCopy.ILLUSTRATION_MAX))
                .contains("no text").contains("no people");
    }

    @Test
    void theLimitsAreHardCharacterLimitsAndARewriteQuotesTheRejection() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains("is a hard limit").contains("Spanish runs longer than English");
        assertThat(builder.rewritePrompt(prompt, "es: slide body must hold at most 160 characters")).startsWith(prompt)
                .contains("Your previous answer was rejected: es: slide body must hold at most 160 characters")
                .contains("Write the whole answer again");
    }

    @Test
    void aFactCorrectionQuotesEveryIssueTheCheckFound() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(builder.factCorrectionPrompt(prompt, List.of("El Malbec no es francés", "The 1855 date is wrong")))
                .startsWith(prompt)
                .contains("The fact check of your previous answer found these problems:", "- El Malbec no es francés",
                        "- The 1855 date is wrong", "Fix every one", "Write the whole answer again");
    }

    @Test
    void theCaptionGoesDeeperThanTheSlidesAndNeverRepeatsThem() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains(SocialCopyPromptBuilder.CAPTION, "never repeats a sentence of the slides, the hook or the \"cta\"",
                        "the why behind a slide, an example, a nuance or a practical tip", "its own short question",
                        "worded differently from the \"cta\"")
                .contains("\"caption\": \"up to 600 characters: goes deeper than the slides");
    }

    @Test
    void theCallToActionIsRequiredInEachLanguageAndSaysWhatItHolds() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains("\"cta\": \"required in both languages, never empty, up to 200 characters")
                .contains("the closing question for the comments")
                .contains("drawn on the last slide").contains("every COPY has every field").contains("at most 22 words");
        assertThat(prompt.indexOf("\"cta\"")).as("the call to action comes right after the hook, before the slides")
                .isLessThan(prompt.indexOf("\"slides\""));
    }

    @Test
    void eachSlideIsAShortHeadlineWithACaptionStripASpotFromTheCatalogAndAnOptionalChart() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains(SocialCopyPromptBuilder.SLIDES, "\"slides\": [SLIDE]", "where each SLIDE is:",
                "\"layout\": \"spot\", \"chart\" or \"versus\"", "the headline, 2 to 5 words, up to 40 characters",
                "the caption strip, up to 160 characters", "\"versusSpot\"", "CHART is {\"kind\": \"dots\", \"bars\" or \"scale\"",
                "1 to 5 rows", "up to 24 characters", "SPOT codes: soil-limestone, soil-clay,", "grape-torrontes", "food-dessert.");
        assertThat(SocialCopyPromptBuilder.SLIDES).contains("one idea", "2 to 5 big words", "caption strip", "Merlot vs Cabernet",
                "myth vs reality", "light to full body", "Use only values you are sure of");
    }

    @Test
    void theFactCheckReadsTheChartValuesAsClaims() {
        PostCopy.Slide chart = new PostCopy.Slide("El Merlot", "cuerpo medio.", SlideLayout.CHART, SpotKey.GRAPE_MERLOT, null,
                new MiniChart(MiniChart.Kind.SCALE, "Ligero", "Intenso", List.of(new MiniChart.Row("Merlot", 3))));
        PostCopy.Slide versus = new PostCopy.Slide("Merlot vs Cabernet", "otro cuerpo.", SlideLayout.VERSUS, null, null,
                new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Cuerpo", 3, 5))));
        PostCopy copy = PostCopy.of(PostLanguage.ES, "Hola", List.of(chart, versus, new PostCopy.Slide("Uno", "a")), "Texto",
                MarketingFixtures.TAGS, "Alt", "¿Y tú?");
        assertThat(builder.factCheckPrompt(PostCopies.only(PostLanguage.ES, copy))).contains(
                "Slide: El Merlot — cuerpo medio. [chart from Ligero to Intenso: Merlot 3/5]",
                "Slide: Merlot vs Cabernet — otro cuerpo. [chart: Cuerpo 3/5 vs 5/5]", "Slide: Uno — a\n");
    }

    @Test
    void thePromptListsEveryCarouselFormatWithItsCountAndSequenceAndTheAnswerNamesIt() {
        String prompt = builder.copyPrompt(MarketingFixtures.CURIOUS_FACT, null, LocalDate.of(2026, 11, 3));
        assertThat(prompt).contains("Pick the one carousel format that best answers the post's question",
                "- \"concept\": a concept split into its parts (terroir = soil + climate + relief + the people who work it), also a wine "
                        + "term explained in plain words; 3 to 6 slides; the first slide names the concept as the sum of its parts, then one "
                        + "part per slide.",
                "- \"scale\": ", "- \"versus\": two things side by side (Merlot vs Cabernet", "- \"region-map\": ",
                "- \"steps\": a process step by step (how a red wine is made); 4 to 7 slides", "- \"label\": how to read a wine label",
                "- \"myth-reality\": ", "- \"trivia\": trivia: a question with options A, B, C and D", "every answer on the last slide",
                "- \"pairing\": ", "- \"facts\": \"N facts about X\"; 3 to 5 slides; one fact per slide and the hook says how many as a digit",
                "\"format\": \"the code of the carousel format, the same for both languages\"")
                .doesNotContain("a short story built around one number");
        assertThat(SocialCopyPromptBuilder.FORMATS).containsOnlyKeys(CarouselFormat.values());
    }
}
