package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidPostCopyException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** S4 limits and the legal line of the copy's language the domain always appends, never the model (#497 S7). */
class PostCopyTest {
    private static final List<PostCopy.Slide> SLIDES = List.of(new PostCopy.Slide("Uno", "Primero"),
            new PostCopy.Slide("Dos", "Segundo"), new PostCopy.Slide("Tres", "Tercero"));

    @Test
    void theLegalLineIsAppendedOnceToTheCaption() {
        PostCopy copy = PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Un Malbec para hoy.", List.of("#vinnot", "#malbec", "#vino", "#mendoza", "#tinto"),
                "Copa de vino tinto", "¿Con qué lo tomás?");
        assertThat(copy.caption()).isEqualTo("Un Malbec para hoy.\n\n" + PostLanguage.ES.legalLine());
        PostCopy again = PostCopy.of(PostLanguage.ES, "Hola", SLIDES, copy.caption(), copy.hashtags(), copy.altText(), copy.cta());
        assertThat(again.caption()).isEqualTo(copy.caption());
        assertThat(copy.captionWithoutLegalLine()).isEqualTo("Un Malbec para hoy.");
    }

    @Test
    void eachLanguageCarriesItsOwnLegalLineAndNeitherIsEverRepeated() {
        List<String> tags = List.of("#vinnot", "#malbec", "#wine", "#mendoza", "#red");
        PostCopy english = PostCopy.of(PostLanguage.EN, "Hello", SLIDES, "A Malbec for today.", tags, "A glass of red wine", "Cheers?");
        assertThat(english.caption()).isEqualTo("A Malbec for today.\n\nDrink responsibly. Not for sale to anyone under 18.");
        assertThat(PostLanguage.ES.legalLine()).isEqualTo("Beber con moderación. Prohibida su venta a menores de 18 años.");
        assertThat(PostCopy.of(PostLanguage.EN, "Hello", SLIDES, english.caption(), tags, "Alt", "Cheers?").caption())
                .isEqualTo(english.caption());
        assertThat(english.captionWithoutLegalLine()).isEqualTo("A Malbec for today.");
        PostCopy pasted = PostCopy.of(PostLanguage.ES, "Hola", SLIDES, english.caption(), tags, "Alt", "¿Salud?");
        assertThat(pasted.caption()).as("a legal line of the other language is replaced, not kept")
                .isEqualTo("A Malbec for today.\n\n" + PostLanguage.ES.legalLine());
    }

    @Test
    void hashtagsAreNormalisedAndMustIncludeVinnot() {
        PostCopy copy = PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", List.of(" Vinnot", "#Malbec", "vino ", "#mendoza", "#tinto"),
                "Alt", "¿Y vos?");
        assertThat(copy.hashtags()).containsExactly("#Vinnot", "#Malbec", "#vino", "#mendoza", "#tinto");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", List.of("#malbec", "#vino", "#mendoza", "#tinto", "#copa"),
                "Alt", "¿Y vos?")).isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("#vinnot");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", List.of("#vinnot", "#vino"), "Alt", "¿Y vos?"))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("5 to 10");
    }

    @Test
    void lengthsAndSlideCountsAreEnforced() {
        List<String> tags = List.of("#vinnot", "#malbec", "#vino", "#mendoza", "#tinto");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "x".repeat(61), SLIDES, "Texto", tags, "Alt", "¿Y vos?"))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("hook");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", SLIDES.subList(0, 2), "Texto", tags, "Alt", "¿Y vos?"))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("slides");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", List.of(new PostCopy.Slide("t".repeat(41), "b"), SLIDES.get(0), SLIDES.get(1)),
                "Texto", tags, "Alt", "¿Y vos?")).isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("title");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "c".repeat(601), tags, "Alt", "¿Y vos?"))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("caption");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "a".repeat(201), "¿Y vos?"))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("altText");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "Alt", " "))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("cta");
        assertThat(PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "c".repeat(600), tags, "Alt", "¿Y vos?").caption()).endsWith(PostLanguage.ES.legalLine());
    }

    @Test
    void theIllustrationSubjectIsOptionalBoundedAndPartOfTheMediaHash() {
        List<String> tags = List.of("#vinnot", "#malbec", "#vino", "#mendoza", "#tinto");
        PostCopy plain = PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "Alt", "¿Y vos?");
        assertThat(plain.illustration()).isNull();
        assertThat(PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "Alt", "¿Y vos?", "  ").illustration()).isNull();
        PostCopy illustrated = PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "Alt", "¿Y vos?", " a bunch of Malbec grapes ");
        assertThat(illustrated.illustration()).isEqualTo("a bunch of Malbec grapes");
        assertThatThrownBy(() -> PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "Alt", "¿Y vos?", "x".repeat(201)))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("illustration");
        assertThat(PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "Alt", "¿Y vos?", "x".repeat(200)).illustration()).hasSize(200);

        assertThat(plain.mediaHash()).matches("[0-9a-f]{64}").isEqualTo(PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Otro texto", tags, "Otro alt",
                "¿Y vos?").mediaHash());
        assertThat(illustrated.mediaHash()).isNotEqualTo(plain.mediaHash());
        assertThat(PostCopy.of(PostLanguage.ES, "Chau", SLIDES, "Texto", tags, "Alt", "¿Y vos?").mediaHash()).isNotEqualTo(plain.mediaHash());
        assertThat(PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", tags, "Alt", "¿Y ella?").mediaHash()).isNotEqualTo(plain.mediaHash());
        assertThat(PostCopy.of(PostLanguage.ES, "Hola", List.of(SLIDES.get(1), SLIDES.get(0), SLIDES.get(2)), "Texto", tags, "Alt", "¿Y vos?").mediaHash())
                .isNotEqualTo(plain.mediaHash());

        assertThat(plain.withIllustration("grapes").illustration()).isEqualTo("grapes");
        assertThat(plain.withIllustration("grapes").hook()).isEqualTo(plain.hook());
        assertThat(new PostCopy(plain.hook(), plain.slides(), plain.caption(), plain.hashtags(), plain.altText(), plain.cta()))
                .isEqualTo(plain);
    }

    @Test
    void copyWithoutSlideDesignsKeepsTheMediaHashItHadBeforeDesignsExisted() {
        PostCopy legacy = PostCopy.of(PostLanguage.ES, "Hola", SLIDES, "Texto", List.of("#vinnot", "#malbec", "#vino", "#mendoza", "#tinto"),
                "Alt", "¿Y vos?");
        assertThat(legacy.slides()).noneMatch(PostCopy.Slide::designed);
        assertThat(legacy.mediaHash()).isEqualTo("4df0608699e38848d7f1a55bb68173eb4f3c6fe77984de4b44f971215525b97f");
    }

    @Test
    void aSlideDesignIsOptionalAllOrNothingAndFollowsItsLayout() {
        MiniChart dots = new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Cuerpo", 3), new MiniChart.Row("Taninos", 4)));
        MiniChart compared = new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Cuerpo", 3, 4)));
        PostCopy.Slide spot = new PostCopy.Slide("El suelo", "guarda el agua y el calor.", SlideLayout.SPOT, SpotKey.SOIL_CLAY, null, null);
        assertThat(spot.designed()).isTrue();
        assertThat(spot.spot().code()).isEqualTo("soil-clay");
        assertThat(new PostCopy.Slide("El suelo", "y el clima.", SlideLayout.SPOT, null, null, null).spot()).isNull();
        assertThat(new PostCopy.Slide("Merlot", "un tinto amable.", SlideLayout.CHART, SpotKey.GRAPE_MERLOT, null, dots).chart()).isEqualTo(dots);
        PostCopy.Slide versus = new PostCopy.Slide("Merlot vs Cabernet", "mismo origen, otro cuerpo.", SlideLayout.VERSUS,
                SpotKey.GRAPE_MERLOT, SpotKey.GRAPE_CABERNET_SAUVIGNON, compared);
        assertThat(versus.versusSpot()).isEqualTo(SpotKey.GRAPE_CABERNET_SAUVIGNON);
        assertThat(new PostCopy.Slide("Mito o realidad", "el corcho no hace al vino.", SlideLayout.VERSUS, null, null, null).chart()).isNull();

        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", null, SpotKey.RAIN, null, null))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("layout is required");
        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", null, null, null, dots)).isInstanceOf(InvalidPostCopyException.class);
        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", SlideLayout.SPOT, null, null, dots))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("SPOT slide has no chart");
        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", SlideLayout.SPOT, null, SpotKey.RAIN, null))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("versusSpot");
        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", SlideLayout.CHART, null, null, null))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("CHART slide requires a chart");
        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", SlideLayout.CHART, null, null, compared))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("CHART slide requires a chart");
        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", SlideLayout.VERSUS, null, null, dots))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("VERSUS chart");
        MiniChart scale = new MiniChart(MiniChart.Kind.SCALE, "Ligero", "Intenso", List.of(new MiniChart.Row("Pinot", 1, 2)));
        assertThatThrownBy(() -> new PostCopy.Slide("Uno", "a", SlideLayout.VERSUS, null, null, scale))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("VERSUS chart");
    }

    @Test
    void aStoredVersusSlideWithoutBothSpotsStillLoadsButCannotBeWrittenAgain() {
        PostCopy.Slide stored = new PostCopy.Slide("Mito o realidad", "el corcho no hace al vino.", SlideLayout.VERSUS,
                SpotKey.BARREL, null, null);
        PostCopy copy = PostCopy.of(PostLanguage.ES, "Hola", List.of(SLIDES.get(0), SLIDES.get(1), stored), "Texto",
                List.of("#vinnot", "#malbec", "#vino", "#mendoza", "#tinto"), "Alt", "¿Y vos?");
        assertThat(copy.slides().get(2)).as("generated and stored copy keeps loading").isEqualTo(stored);
        assertThatThrownBy(copy::requireVersusSpots).isInstanceOf(InvalidPostCopyException.class)
                .hasMessage("slides[2]: a VERSUS slide requires spot and versusSpot");
        PostCopy complete = PostCopy.of(PostLanguage.ES, "Hola", List.of(SLIDES.get(0), SLIDES.get(1), new PostCopy.Slide("Mito o realidad",
                "el corcho no hace al vino.", SlideLayout.VERSUS, SpotKey.BARREL, SpotKey.STEEL_TANK, null)), "Texto",
                List.of("#vinnot", "#malbec", "#vino", "#mendoza", "#tinto"), "Alt", "¿Y vos?");
        assertThat(complete.requireVersusSpots()).isSameAs(complete);
    }

    @Test
    void everyPartOfASlideDesignIsPartOfTheMediaHash() {
        List<String> tags = List.of("#vinnot", "#malbec", "#vino", "#mendoza", "#tinto");
        MiniChart dots = new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Cuerpo", 3)));
        List<String> hashes = List.of(
                hash(tags, new PostCopy.Slide("Uno", "Primero")),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.SPOT, null, null, null)),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.SPOT, SpotKey.RAIN, null, null)),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.SPOT, SpotKey.BARREL, null, null)),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.VERSUS, SpotKey.BARREL, null, null)),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.VERSUS, SpotKey.BARREL, SpotKey.STEEL_TANK, null)),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.CHART, null, null, dots)),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.CHART, null, null,
                        new MiniChart(MiniChart.Kind.BARS, null, null, List.of(new MiniChart.Row("Cuerpo", 3))))),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.CHART, null, null,
                        new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Cuerpo", 4))))),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.CHART, null, null,
                        new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Acidez", 3))))),
                hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.CHART, null, null,
                        new MiniChart(MiniChart.Kind.DOTS, "Poco", null, List.of(new MiniChart.Row("Cuerpo", 3))))));
        assertThat(hashes).doesNotHaveDuplicates();
        assertThat(hash(tags, new PostCopy.Slide("Uno", "Primero", SlideLayout.CHART, null, null, dots)))
                .isEqualTo(hashes.get(6));
    }

    private static String hash(List<String> tags, PostCopy.Slide first) {
        return PostCopy.of(PostLanguage.ES, "Hola", List.of(first, SLIDES.get(1), SLIDES.get(2)), "Texto", tags, "Alt", "¿Y vos?").mediaHash();
    }
}
