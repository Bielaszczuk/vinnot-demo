package com.vinnot.marketing.domain.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** #556 S59d: the carousel formats of the reference posts, their slide counts and the slides each one cannot do without. */
class CarouselFormatTest {
    private static final List<String> TAGS = List.of("#vinnot", "#vino", "#tinto", "#copa", "#malbec");
    private static final PostCopy.Slide PLAIN = new PostCopy.Slide("Una idea", "explicada.", SlideLayout.SPOT, null, null, null);

    @Test
    void everyFormatHasACodeACountAndASequence() {
        assertThat(CarouselFormat.values()).extracting(CarouselFormat::code).containsExactly("concept", "scale", "versus", "region-map",
                "steps", "label", "myth-reality", "trivia", "pairing", "facts");
        assertThat(CarouselFormat.values()).allSatisfy(format -> {
            assertThat(format.minSlides()).isGreaterThanOrEqualTo(PostCopy.SLIDES_MIN);
            assertThat(format.maxSlides()).isLessThanOrEqualTo(PostCopy.SLIDES_MAX).isGreaterThanOrEqualTo(format.minSlides());
            assertThat(format.sequence()).isNotBlank();
        });
        assertThat(CarouselFormat.find(" Region_Map ")).contains(CarouselFormat.REGION_MAP);
        assertThat(CarouselFormat.find("listicle")).isEmpty();
        assertThat(CarouselFormat.find(null)).isEmpty();
    }

    @Test
    void theSlideCountMustFitTheFormat() {
        assertThat(CarouselFormat.CONCEPT.violation(copy("Terroir", slides(3)))).isEmpty();
        assertThat(CarouselFormat.CONCEPT.violation(copy("Terroir", slides(7)))).contains("format concept needs 3 to 6 slides, not 7");
        assertThat(CarouselFormat.STEPS.violation(copy("Un tinto", slides(3)))).contains("format steps needs 4 to 7 slides, not 3");
        assertThat(CarouselFormat.LABEL.violation(copy("La etiqueta", slides(4)))).isEmpty();
        assertThat(CarouselFormat.TRIVIA.violation(copy("¿Cuál?", slides(5)))).isEmpty();
    }

    @Test
    void eachFormatNeedsTheSlidesItCannotDoWithout() {
        MiniChart scale = new MiniChart(MiniChart.Kind.SCALE, "Ligero", "Intenso", List.of(new MiniChart.Row("Malbec", 4)));
        MiniChart dots = new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Cuerpo", 4)));
        PostCopy.Slide versus = new PostCopy.Slide("Mito vs realidad", "no es así.", SlideLayout.VERSUS, null, null, null);

        assertThat(CarouselFormat.SCALE.violation(copy("Cuerpo", with(new PostCopy.Slide("Escala", "de ligero a intenso.", SlideLayout.CHART,
                null, null, scale))))).isEmpty();
        assertThat(CarouselFormat.SCALE.violation(copy("Cuerpo", with(new PostCopy.Slide("Perfil", "el Malbec.", SlideLayout.CHART, null,
                null, dots))))).contains("format scale needs a CHART slide with a SCALE chart");
        assertThat(CarouselFormat.VERSUS.violation(copy("Merlot vs Cabernet", with(versus)))).isEmpty();
        assertThat(CarouselFormat.VERSUS.violation(copy("Merlot vs Cabernet", slides(3)))).contains("format versus needs a VERSUS slide");
        assertThat(CarouselFormat.REGION_MAP.violation(copy("Mendoza", with(new PostCopy.Slide("El mapa", "norte y sur.", SlideLayout.SPOT,
                SpotKey.MAP_VINEYARD, null, null))))).isEmpty();
        assertThat(CarouselFormat.REGION_MAP.violation(copy("Mendoza", slides(3)))).contains("format region-map needs a slide with the map-vineyard spot");
        assertThat(CarouselFormat.PAIRING.violation(copy("Quesos", with(new PostCopy.Slide("Quesos duros", "con taninos.", SlideLayout.SPOT,
                SpotKey.FOOD_CHEESE, null, null))))).isEmpty();
        assertThat(CarouselFormat.PAIRING.violation(copy("Quesos", with(new PostCopy.Slide("Copa", "roja.", SlideLayout.SPOT,
                SpotKey.GLASS_RED, null, null))))).contains("format pairing needs a slide with a food spot");
        assertThat(CarouselFormat.MYTH_REALITY.violation(copy("Mitos", List.of(versus, versus, versus)))).isEmpty();
        assertThat(CarouselFormat.MYTH_REALITY.violation(copy("Mitos", with(versus))))
                .contains("format myth-reality needs every slide to be a VERSUS slide");
    }

    @Test
    void factsSayHowManyInTheHookAsADigit() {
        assertThat(CarouselFormat.FACTS.violation(copy("3 datos del Merlot", slides(3)))).isEmpty();
        assertThat(CarouselFormat.FACTS.violation(copy("4 datos del Merlot", slides(3))))
                .contains("format facts needs the hook to say 3 as a digit, one fact per slide");
        assertThat(CarouselFormat.FACTS.violation(copy("Tres datos del Merlot", slides(3)))).isPresent();
        assertThat(CarouselFormat.CONCEPT.violation(copy("4 datos del Merlot", slides(3)))).as("only facts reads the hook").isEmpty();
    }

    private static List<PostCopy.Slide> slides(int count) {
        List<PostCopy.Slide> slides = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            slides.add(PLAIN);
        }
        return slides;
    }

    private static List<PostCopy.Slide> with(PostCopy.Slide special) {
        return List.of(special, PLAIN, PLAIN);
    }

    private static PostCopy copy(String hook, List<PostCopy.Slide> slides) {
        return PostCopy.of(PostLanguage.ES, hook, slides, "Texto", TAGS, "Alt", "¿Y tú?");
    }
}
