package com.vinnot.marketing.infrastructure.render;

import com.vinnot.marketing.application.model.RenderedSlide;
import com.vinnot.marketing.application.model.SlideDeck;
import com.vinnot.marketing.application.model.SlideFormat;
import com.vinnot.marketing.application.port.out.SlideRenderer;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;
import com.vinnot.marketing.infrastructure.render.DesignedSlidePainter.Kind;
import com.vinnot.marketing.infrastructure.render.DesignedSlidePainter.Placed;
import com.vinnot.marketing.infrastructure.render.DesignedSlidePainter.Plan;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #556 S59e: content slides with a design are drawn with their spot, big headline and torn-paper caption strip; charts draw
 * their values; slides without a design keep the plain card.
 */
class DesignedSlidePainterTest {
    private static final String WORDS_ES = "Mendoza guarda viñedos de altura donde el Malbec madura lento bajo un sol intenso y noches "
            + "frescas. ";
    private static final String WORDS_EN = "Mendoza keeps high vineyards where Malbec ripens slowly under a strong sun and cool "
            + "nights. ";
    private static final Map<String, String> WORDS = Map.of("es", WORDS_ES, "en", WORDS_EN);

    private final RenderAssets assets = SyntheticAssets.complete();
    private final SlideRenderer renderer = new Java2dSlideRenderer(assets);

    @ParameterizedTest
    @EnumSource(SlideFormat.class)
    void aSpotSlideDrawsItsSpotWhereThePlainCardHasNone(SlideFormat format) {
        PostCopy.Slide spot = new PostCopy.Slide("El terroir", "Suelo, clima, relieve y la mano de quien cuida la viña.",
                SlideLayout.SPOT, SpotKey.SOIL_CLAY, null, null);
        PostCopy.Slide plain = new PostCopy.Slide("El terroir", "Suelo, clima, relieve y la mano de quien cuida la viña.");

        List<RenderedSlide> slides = renderer.render(deck(List.of(spot, plain), "es"), format);

        BufferedImage designed = decode(slides.get(1));
        assertThat(designed.getWidth()).isEqualTo(format.width());
        assertThat(designed.getHeight()).isEqualTo(format.height());
        assertThat(countNear(designed, SyntheticAssets.SPOT)).isGreaterThan(5_000);
        assertThat(countNear(designed, SyntheticAssets.VIGNETTE)).isZero();
        assertThat(countNear(designed, SlidePalette.STRIP)).as("the torn-paper strip").isGreaterThan(5_000);
        assertThat(countNear(decode(slides.get(2)), SyntheticAssets.SPOT)).isZero();
    }

    @Test
    void aSlideWithoutASpotShowsThePillarVignette() {
        PostCopy.Slide noSpot = new PostCopy.Slide("Sin spot", "Usa la viñeta del pilar.", SlideLayout.SPOT, null, null, null);

        BufferedImage slide = decode(renderer.render(deck(List.of(noSpot), "es"), SlideFormat.INSTAGRAM).get(1));

        assertThat(countNear(slide, SyntheticAssets.VIGNETTE)).isGreaterThan(5_000);
        assertThat(countNear(slide, SyntheticAssets.SPOT)).isZero();
    }

    @Test
    void aSpotWithoutArtAndNoVignetteLeavesTheWordsAlone() {
        DesignedSlidePainter painter = painter(SlideFormat.INSTAGRAM, new DesignedSlidePainter.SpotArt() {
            @Override
            public Optional<BufferedImage> spot(SpotKey spot) {
                return Optional.empty();
            }

            @Override
            public Optional<BufferedImage> fallback() {
                return Optional.empty();
            }
        });
        PostCopy.Slide slide = new PostCopy.Slide("Sin arte", "Solo palabras.", SlideLayout.SPOT, SpotKey.RAIN, null, null);

        Plan plan = painter.paint(canvas(SlideFormat.INSTAGRAM).createGraphics(), slide, 1, 1);

        assertThat(plan.parts()).extracting(Placed::kind).containsExactly(Kind.HEADLINE, Kind.STRIP, Kind.CAPTION);
    }

    @Test
    void aVersusSlideDrawsTheFirstSpotOnTheLeftAndTheSecondOnTheRight() {
        PostCopy.Slide versus = new PostCopy.Slide("Barrica o tanque", "La barrica suma vainilla; el tanque guarda la fruta.",
                SlideLayout.VERSUS, SpotKey.BARREL, SyntheticAssets.OTHER_SPOT_KEY, null);

        BufferedImage slide = decode(renderer.render(deck(List.of(versus), "es"), SlideFormat.INSTAGRAM).get(1));

        BufferedImage left = slide.getSubimage(0, 0, slide.getWidth() / 2, slide.getHeight());
        BufferedImage right = slide.getSubimage(slide.getWidth() / 2, 0, slide.getWidth() / 2, slide.getHeight());
        assertThat(countNear(left, SyntheticAssets.SPOT)).isGreaterThan(3_000);
        assertThat(countNear(left, SyntheticAssets.OTHER_SPOT)).isZero();
        assertThat(countNear(right, SyntheticAssets.OTHER_SPOT)).isGreaterThan(3_000);
        assertThat(countNear(right, SyntheticAssets.SPOT)).isZero();
    }

    @Test
    void aChartSlideDrawsItsSpotAndEveryFilledDotWhereThePlanPutsIt() {
        BufferedImage canvas = canvas(SlideFormat.INSTAGRAM);
        Graphics2D graphics = graphics(canvas);
        PostCopy.Slide chart = new PostCopy.Slide("Perfil del Merlot", "Cuerpo medio y taninos suaves.", SlideLayout.CHART,
                SpotKey.GRAPE_MERLOT, null, new MiniChart(MiniChart.Kind.DOTS, null, null,
                List.of(new MiniChart.Row("Cuerpo", 3), new MiniChart.Row("Taninos", 2), new MiniChart.Row("Acidez", 4))));

        Plan plan = painter(SlideFormat.INSTAGRAM, art()).paint(graphics, chart, 2, 5);
        graphics.dispose();

        assertThat(plan.parts()).extracting(Placed::kind)
                .containsExactly(Kind.SPOT, Kind.HEADLINE, Kind.CHART, Kind.STRIP, Kind.CAPTION);
        Rectangle2D spot = plan.of(Kind.SPOT).get(0).bounds();
        assertThat(new Color(canvas.getRGB((int) spot.getCenterX(), (int) spot.getCenterY()))).isEqualTo(SyntheticAssets.SPOT);
        Rectangle2D box = plan.of(Kind.CHART).get(0).bounds();
        List<MiniChartPainter.Mark> filled = plan.chart().marks().stream().filter(MiniChartPainter.Mark::filled).toList();
        assertThat(filled).hasSize(9);
        for (MiniChartPainter.Mark mark : filled) {
            Rectangle2D dot = mark.shape().getBounds2D();
            Color sampled = new Color(canvas.getRGB((int) (box.getX() + dot.getCenterX()), (int) (box.getY() + dot.getCenterY())));
            assertThat(sampled).isEqualTo(MiniChartPainter.FIRST_SIDE);
        }
    }

    @ParameterizedTest
    @EnumSource(SlideFormat.class)
    void copyAtItsLimitsFitsEveryLayoutInBothLanguages(SlideFormat format) {
        for (String language : List.of("es", "en")) {
            for (PostCopy.Slide slide : longest(language)) {
                Plan plan = painter(format, art()).paint(canvas(format).createGraphics(), slide, PostCopy.SLIDES_MAX, PostCopy.SLIDES_MAX);

                assertInside(plan, SlideGeometry.of(format), language + " " + slide.layout());
            }
            assertThat(renderer.render(deck(longest(language), language), format)).hasSize(longest(language).size() + 2);
        }
    }

    @Test
    void plainSlidesRenderTheSameBytesWhateverTheirNeighbours() {
        PostCopy.Slide plain = new PostCopy.Slide("Altura y sol", "Los viñedos de altura dan vinos intensos y frescos.");
        PostCopy.Slide other = new PostCopy.Slide("Otro", "Una tarjeta simple.");
        PostCopy.Slide designed = new PostCopy.Slide("Otro", "Una tarjeta simple.", SlideLayout.SPOT, SpotKey.RAIN, null, null);

        RenderedSlide besidePlain = renderer.render(deck(List.of(plain, other), "es"), SlideFormat.INSTAGRAM).get(1);
        RenderedSlide besideDesigned = renderer.render(deck(List.of(plain, designed), "es"), SlideFormat.INSTAGRAM).get(1);

        assertThat(besideDesigned.jpeg()).isEqualTo(besidePlain.jpeg());
    }

    @Test
    void theSameDesignedDeckAlwaysRendersTheSameImages() {
        List<PostCopy.Slide> slides = longest("es");

        List<RenderedSlide> first = renderer.render(deck(slides, "es"), SlideFormat.TIKTOK);
        List<RenderedSlide> second = renderer.render(deck(slides, "es"), SlideFormat.TIKTOK);

        IntStream.range(0, first.size()).forEach(index -> assertThat(second.get(index).jpeg()).isEqualTo(first.get(index).jpeg()));
    }

    /** Every part inside the free region and the safe width (the strip may bleed into the margin), stacked without overlap. */
    private static void assertInside(Plan plan, SlideGeometry geometry, String description) {
        for (Placed part : plan.parts()) {
            Rectangle2D bounds = part.bounds();
            assertThat(bounds.getMinY()).as("%s %s top", description, part.kind()).isGreaterThanOrEqualTo(plan.free().top() - 0.5);
            assertThat(bounds.getMaxY()).as("%s %s bottom", description, part.kind()).isLessThanOrEqualTo(plan.free().bottom() + 0.5);
            float left = part.kind() == Kind.STRIP ? 0 : geometry.left();
            float right = part.kind() == Kind.STRIP ? geometry.width() : geometry.width() - geometry.right();
            assertThat(bounds.getMinX()).as("%s %s left", description, part.kind()).isGreaterThanOrEqualTo(left - 0.5);
            assertThat(bounds.getMaxX()).as("%s %s right", description, part.kind()).isLessThanOrEqualTo(right + 0.5);
        }
        Rectangle2D strip = plan.of(Kind.STRIP).get(0).bounds();
        assertThat(strip.contains(plan.of(Kind.CAPTION).get(0).bounds())).as("%s caption on the strip", description).isTrue();
        List<Rectangle2D> stacked = plan.parts().stream()
                .filter(part -> part.kind() == Kind.SPOT || part.kind() == Kind.HEADLINE || part.kind() == Kind.CHART
                        || part.kind() == Kind.STRIP)
                .map(Placed::bounds).sorted(Comparator.comparingDouble(Rectangle2D::getMinY)).toList();
        for (int index = 1; index < stacked.size(); index++) {
            assertThat(stacked.get(index).getMinY()).as("%s parts do not overlap", description)
                    .isGreaterThanOrEqualTo(stacked.get(index - 1).getMaxY() - 0.5);
        }
    }

    /** One slide per layout with the longest headline, caption and chart labels the copy allows. */
    private static List<PostCopy.Slide> longest(String language) {
        String title = words(language, PostCopy.SLIDE_TITLE_MAX);
        String body = words(language, PostCopy.SLIDE_BODY_MAX);
        List<MiniChart.Row> rows = IntStream.range(0, MiniChart.ROWS_MAX)
                .mapToObj(index -> new MiniChart.Row(words(language, MiniChart.LABEL_MAX), index + 1)).toList();
        List<MiniChart.Row> compared = IntStream.range(0, MiniChart.ROWS_MAX)
                .mapToObj(index -> new MiniChart.Row(words(language, MiniChart.LABEL_MAX), index + 1, MiniChart.VALUE_MAX - index)).toList();
        return List.of(new PostCopy.Slide(title, body, SlideLayout.SPOT, SpotKey.SOIL_SLATE, null, null),
                new PostCopy.Slide(title, body, SlideLayout.CHART, SpotKey.THERMOMETER, null,
                        new MiniChart(MiniChart.Kind.DOTS, null, null, rows)),
                new PostCopy.Slide(title, body, SlideLayout.CHART, null, null, new MiniChart(MiniChart.Kind.BARS, null, null, rows)),
                new PostCopy.Slide(title, body, SlideLayout.CHART, SpotKey.SUN_CLIMATE, null,
                        new MiniChart(MiniChart.Kind.SCALE, words(language, MiniChart.LABEL_MAX), words(language, MiniChart.LABEL_MAX),
                                rows)),
                new PostCopy.Slide(title, body, SlideLayout.VERSUS, SpotKey.GLASS_WHITE, SyntheticAssets.OTHER_SPOT_KEY, null),
                new PostCopy.Slide(title, body, SlideLayout.VERSUS, SpotKey.GLASS_WHITE, SyntheticAssets.OTHER_SPOT_KEY,
                        new MiniChart(MiniChart.Kind.BARS, null, null, compared)));
    }

    private static String words(String language, int length) {
        return WORDS.get(language).repeat(4).substring(0, length).strip();
    }

    private DesignedSlidePainter painter(SlideFormat format, DesignedSlidePainter.SpotArt art) {
        SlideGeometry geometry = SlideGeometry.of(format);
        DeckArt deckArt = new DeckArt(SyntheticAssets.opaque(geometry.width(), geometry.height(), SlidePalette.CREAM), null, null, null,
                null, null);
        return new DesignedSlidePainter(geometry, SlideFonts.bundled(), new SlidePainter(geometry, SlideFonts.bundled(), deckArt), art);
    }

    private DesignedSlidePainter.SpotArt art() {
        return new DesignedSlidePainter.SpotArt() {
            @Override
            public Optional<BufferedImage> spot(SpotKey spot) {
                return assets.spot(spot);
            }

            @Override
            public Optional<BufferedImage> fallback() {
                return assets.vignette("WINE_DAY");
            }
        };
    }

    private static BufferedImage canvas(SlideFormat format) {
        return new BufferedImage(format.width(), format.height(), BufferedImage.TYPE_INT_RGB);
    }

    private static Graphics2D graphics(BufferedImage canvas) {
        Graphics2D graphics = canvas.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return graphics;
    }

    private static SlideDeck deck(List<PostCopy.Slide> slides, String language) {
        PostLanguage postLanguage = "en".equals(language) ? PostLanguage.EN : PostLanguage.ES;
        return new SlideDeck("¿Qué es el terroir?", slides, "Contanos", postLanguage.legalLine(), null, "WINE_DAY", language);
    }

    private static BufferedImage decode(RenderedSlide slide) {
        try {
            return ImageIO.read(new ByteArrayInputStream(slide.jpeg()));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static int countNear(BufferedImage image, Color target) {
        int count = 0;
        for (int y = 0; y < image.getHeight(); y += 2) {
            for (int x = 0; x < image.getWidth(); x += 2) {
                Color color = new Color(image.getRGB(x, y));
                int distance = Math.abs(color.getRed() - target.getRed()) + Math.abs(color.getGreen() - target.getGreen())
                        + Math.abs(color.getBlue() - target.getBlue());
                if (distance < 40) {
                    count++;
                }
            }
        }
        return count;
    }
}
