package com.vinnot.marketing.domain.service;

import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** #556 re-audit: each carousel image's alt text says what the image draws, in the post's language. */
class SlideAltTextTest {
    private static final List<String> TAGS = List.of("#vinnot", "#merlot", "#vino", "#tinto", "#copa");
    private static final MiniChart DOTS = new MiniChart(MiniChart.Kind.DOTS, null, null,
            List.of(new MiniChart.Row("Cuerpo", 3), new MiniChart.Row("Taninos", 4)));

    @Test
    void aSpotSlideNamesItsHeadlineItsIllustrationAndItsCaptionStrip() {
        PostCopy.Slide spot = new PostCopy.Slide("El suelo calcáreo", "guarda el agua y el calor.", SlideLayout.SPOT,
                SpotKey.SOIL_LIMESTONE, null, null);
        assertThat(SlideAltText.describe(spot, PostLanguage.ES))
                .isEqualTo("«El suelo calcáreo». Ilustración en acuarela: Suelo calcáreo. guarda el agua y el calor.");
        PostCopy.Slide english = new PostCopy.Slide("Limestone", "keeps water and heat.", SlideLayout.SPOT, SpotKey.SOIL_LIMESTONE, null, null);
        assertThat(SlideAltText.describe(english, PostLanguage.EN))
                .isEqualTo("“Limestone”. Watercolor illustration: Limestone soil. keeps water and heat.");
        assertThat(SlideAltText.describe(new PostCopy.Slide("Sin dibujo", "solo texto.", SlideLayout.SPOT, null, null, null),
                PostLanguage.ES)).isEqualTo("«Sin dibujo». solo texto.");
    }

    @Test
    void aChartSlideReadsEveryRowAndTheEndsOfAScale() {
        PostCopy.Slide chart = new PostCopy.Slide("El Merlot", "cuerpo medio.", SlideLayout.CHART, SpotKey.GRAPE_MERLOT, null, DOTS);
        assertThat(SlideAltText.describe(chart, PostLanguage.ES)).isEqualTo(
                "«El Merlot». Ilustración en acuarela: Uva Merlot. Gráfico de puntos: Cuerpo 3 de 5, Taninos 4 de 5. cuerpo medio.");
        MiniChart scale = new MiniChart(MiniChart.Kind.SCALE, "Light", "Full", List.of(new MiniChart.Row("Pinot", 1)));
        assertThat(SlideAltText.describe(new PostCopy.Slide("Body", "from light to full.", SlideLayout.CHART, null, null, scale),
                PostLanguage.EN)).isEqualTo("“Body”. Scale from Light to Full: Pinot 1 of 5. from light to full.");
        MiniChart bars = new MiniChart(MiniChart.Kind.BARS, null, null, List.of(new MiniChart.Row("Agua", 2)));
        assertThat(SlideAltText.describe(new PostCopy.Slide("La arcilla", "retiene agua.", SlideLayout.CHART, null, null, bars),
                PostLanguage.ES)).isEqualTo("«La arcilla». Gráfico de barras: Agua 2 de 5. retiene agua.");
    }

    @Test
    void aVersusSlideComparesBothSidesAndTheirValues() {
        MiniChart compared = new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("Cuerpo", 3, 4)));
        PostCopy.Slide versus = new PostCopy.Slide("Merlot vs Cabernet", "otro cuerpo.", SlideLayout.VERSUS, SpotKey.GRAPE_MERLOT,
                SpotKey.GRAPE_CABERNET_SAUVIGNON, compared);
        assertThat(SlideAltText.describe(versus, PostLanguage.ES)).isEqualTo("«Merlot vs Cabernet». Comparación: Uva Merlot frente a"
                + " Uva Cabernet Sauvignon. Gráfico de puntos: Cuerpo 3 frente a 4 de 5. otro cuerpo.");
        PostCopy.Slide english = new PostCopy.Slide("Merlot vs Cabernet", "another body.", SlideLayout.VERSUS, SpotKey.GRAPE_MERLOT,
                SpotKey.GRAPE_CABERNET_SAUVIGNON, compared);
        assertThat(SlideAltText.describe(english, PostLanguage.EN)).isEqualTo("“Merlot vs Cabernet”. Comparison: Merlot grape versus"
                + " Cabernet Sauvignon grape. Dot chart: Cuerpo 3 versus 4 of 5. another body.");
        assertThat(SlideAltText.describe(new PostCopy.Slide("Mito o realidad", "el corcho no hace al vino.", SlideLayout.VERSUS,
                null, null, null), PostLanguage.ES)).as("a stored versus slide without spots").isEqualTo("«Mito o realidad». el corcho no hace al vino.");
    }

    @Test
    void theTextStaysWithinTheAltTextLimitDroppingTheCaptionStripFirst() {
        MiniChart full = new MiniChart(MiniChart.Kind.DOTS, "Muy poco", "Muchísimo", List.of(new MiniChart.Row("Cuerpo del vino", 3, 4),
                new MiniChart.Row("Taninos maduros", 4, 5), new MiniChart.Row("Acidez natural", 2, 3), new MiniChart.Row("Alcohol", 3, 3),
                new MiniChart.Row("Persistencia final", 5, 4)));
        PostCopy.Slide busy = new PostCopy.Slide("Cabernet vs Sauvignon", "x".repeat(160), SlideLayout.VERSUS,
                SpotKey.GRAPE_CABERNET_SAUVIGNON, SpotKey.GRAPE_SAUVIGNON_BLANC, full);
        String text = SlideAltText.describe(busy, PostLanguage.ES);
        assertThat(text).hasSizeLessThanOrEqualTo(PostCopy.ALT_TEXT_MAX).endsWith("…").doesNotContain("xxx");
        PostCopy.Slide roomy = new PostCopy.Slide("El suelo", "y".repeat(160), SlideLayout.SPOT, SpotKey.RAIN, null, null);
        assertThat(SlideAltText.describe(roomy, PostLanguage.ES)).as("a strip that does not fit is left out")
                .isEqualTo("«El suelo». Ilustración en acuarela: Lluvia.");
    }

    @Test
    void theCarouselDescribesDesignedSlidesAndKeepsTheWrittenAltTextForTheRest() {
        PostCopy.Slide designed = new PostCopy.Slide("El Merlot", "cuerpo medio.", SlideLayout.CHART, null, null, DOTS);
        PostCopy copy = PostCopy.of(PostLanguage.ES, "Hola", List.of(new PostCopy.Slide("Uno", "a"), designed, new PostCopy.Slide("Tres", "c")),
                "Texto", TAGS, "Copa de vino tinto", "¿Y vos?");
        assertThat(SlideAltText.carousel(copy, PostLanguage.ES)).containsExactly("Copa de vino tinto", "Copa de vino tinto",
                SlideAltText.describe(designed, PostLanguage.ES), "Copa de vino tinto", "Copa de vino tinto");
    }
}
