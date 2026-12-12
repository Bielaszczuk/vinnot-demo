package com.vinnot.marketing.infrastructure.render;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.awt.Font;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.text.Normalizer;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #556: accented letters on slides are drawn with the font's own precomposed glyphs, even when the copy arrives decomposed,
 * and each accent stands on its letter: the mark spans the centre of the letter and stays within the letter's advance, never
 * between two letters. Cormorant's
 * acutes are steep strokes that lean right from the centre by design, so the test does not ask for the mark to be centred.
 */
class SlideFontAccentsTest {
    private static final float SIZE = 1000f;
    /** How far a mark may miss the centre or the edges of its letter, as a share of the letter's width. */
    private static final double TOLERANCE = 0.05;
    private static final double X_HEIGHT_MARGIN = 30;
    private static final List<Font> UPRIGHT = List.of(SlideFonts.bundled().display(), SlideFonts.bundled().body(),
            SlideFonts.bundled().bodyMedium(), SlideFonts.bundled().bodySemiBold());

    @ParameterizedTest
    @CsvSource({
        "es, ¿Cuánto guarda el suelo? ¡Añejo y pingüino! áéíóúñü",
        "en, Rosé café jalapeño naïve über ¿¡ áéíóúñü"
    })
    void accentedLettersUseThePrecomposedGlyphOfEverySlideFont(String language, String text) {
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        for (Font font : fonts()) {
            String displayed = TextFitter.displayable(decomposed, font);
            assertThat(displayed).as("%s %s: decomposed copy is drawn composed", language, font.getFontName()).isEqualTo(text);

            Font shaped = shaping(font);
            GlyphVector laidOut = shaped.layoutGlyphVector(TextFitter.CONTEXT, displayed.toCharArray(), 0, displayed.length(),
                    Font.LAYOUT_LEFT_TO_RIGHT);
            assertThat(laidOut.getNumGlyphs()).as("%s %s: one glyph per letter", language, font.getFontName())
                    .isEqualTo(displayed.length());
            for (int index = 0; index < displayed.length(); index++) {
                char letter = displayed.charAt(index);
                if (letter > 0x7F) {
                    assertThat(shaped.canDisplay(letter)).isTrue();
                    int precomposed = shaped.createGlyphVector(TextFitter.CONTEXT, String.valueOf(letter)).getGlyphCode(0);
                    assertThat(laidOut.getGlyphCode(index)).as("%s %s: %s is its own glyph", language, font.getFontName(), letter)
                            .isEqualTo(precomposed).isNotEqualTo(shaped.getMissingGlyphCode());
                    if (!base(letter).equals(String.valueOf(letter))) {
                        assertThat(precomposed).isNotEqualTo(shaped.createGlyphVector(TextFitter.CONTEXT, base(letter)).getGlyphCode(0));
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"es, áéíóúñü", "en, éñü"})
    void everyAccentStandsCentredOnItsLetter(String language, String letters) {
        for (Font font : UPRIGHT) {
            Font sized = font.deriveFont(SIZE);
            double xHeight = sized.createGlyphVector(TextFitter.CONTEXT, "x").getVisualBounds().getMinY();
            for (char letter : letters.toCharArray()) {
                GlyphVector vector = sized.createGlyphVector(TextFitter.CONTEXT, String.valueOf(letter));
                Area glyph = new Area(vector.getGlyphOutline(0));
                float advance = vector.getGlyphMetrics(0).getAdvance();
                Rectangle2D all = glyph.getBounds2D();
                Rectangle2D letterBox = part(glyph, xHeight - X_HEIGHT_MARGIN, all.getMaxY() + 1);
                Rectangle2D mark = part(glyph, all.getMinY() - 1, xHeight - X_HEIGHT_MARGIN);
                double tolerance = letterBox.getWidth() * TOLERANCE;

                assertThat(mark.isEmpty()).as("%s %s %s has a mark", language, font.getFontName(), letter).isFalse();
                assertThat(letterBox.getCenterX()).as("%s %s: the mark of %s spans the centre of its letter", language,
                        font.getFontName(), letter).isBetween(mark.getMinX() - tolerance, mark.getMaxX() + tolerance);
                assertThat(mark.getMinX()).as("%s %s: the mark of %s starts within its letter's advance", language, font.getFontName(),
                        letter).isGreaterThanOrEqualTo(-advance * TOLERANCE);
                assertThat(mark.getMaxX()).as("%s %s: the mark of %s ends within its letter's advance", language, font.getFontName(),
                        letter).isLessThanOrEqualTo(advance * (1 + TOLERANCE));
            }
        }
    }

    private static List<Font> fonts() {
        SlideFonts fonts = SlideFonts.bundled();
        return List.of(fonts.display(), fonts.displayItalic(), fonts.body(), fonts.bodyMedium(), fonts.bodySemiBold());
    }

    /** The font with the size of a headline; the bundled fonts already carry kerning and ligatures. */
    private static Font shaping(Font font) {
        return font.deriveFont(Map.of(TextAttribute.SIZE, SIZE));
    }

    /** The letter without its mark, such as "a" for "á". */
    private static String base(char letter) {
        String decomposed = Normalizer.normalize(String.valueOf(letter), Normalizer.Form.NFD);
        return decomposed.substring(0, 1);
    }

    /** The ink of {@code glyph} between two heights. */
    private static Rectangle2D part(Area glyph, double top, double bottom) {
        Rectangle2D all = glyph.getBounds2D();
        Area band = new Area(new Rectangle2D.Double(all.getX() - 1, top, all.getWidth() + 2, bottom - top));
        band.intersect(glyph);
        return band.getBounds2D();
    }
}
