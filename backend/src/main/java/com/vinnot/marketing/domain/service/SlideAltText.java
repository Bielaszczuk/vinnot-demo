package com.vinnot.marketing.domain.service;

import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * The alt text of each carousel image, built from what the image draws (#556 re-audit) instead of the model's single alt
 * text, which often describes something else. A designed slide reads its headline, its spot illustration (both sides on a
 * versus slide), every chart row and, when it fits, its caption strip, in the post's language and within
 * {@link PostCopy#ALT_TEXT_MAX} characters. The cover, the closing card and slides without design keep the written alt text.
 */
public final class SlideAltText {
    private static final String ELLIPSIS = "…";

    private SlideAltText() { }

    /** One alt text per carousel image, in render order: the cover, each content slide and the closing card. */
    public static List<String> carousel(PostCopy copy, PostLanguage language) {
        Objects.requireNonNull(copy, "copy");
        List<String> texts = new ArrayList<>(copy.slides().size() + 2);
        texts.add(copy.altText());
        copy.slides().forEach(slide -> texts.add(slide.designed() ? describe(slide, language) : copy.altText()));
        texts.add(copy.altText());
        return List.copyOf(texts);
    }

    /** What a designed slide draws, in {@code language}. */
    public static String describe(PostCopy.Slide slide, PostLanguage language) {
        Objects.requireNonNull(slide, "slide");
        Words words = Words.in(Objects.requireNonNull(language, "language"));
        StringBuilder drawn = new StringBuilder(words.quoted(slide.title())).append('.');
        if (slide.layout() == SlideLayout.VERSUS && Objects.nonNull(slide.spot()) && Objects.nonNull(slide.versusSpot())) {
            drawn.append(' ').append(words.comparison()).append(": ").append(slide.spot().label(language)).append(' ')
                    .append(words.versus()).append(' ').append(slide.versusSpot().label(language)).append('.');
        } else {
            SpotKey spot = Objects.nonNull(slide.spot()) ? slide.spot() : slide.versusSpot();
            if (Objects.nonNull(spot)) {
                drawn.append(' ').append(words.illustration()).append(": ").append(spot.label(language)).append('.');
            }
        }
        if (Objects.nonNull(slide.chart())) {
            drawn.append(' ').append(chart(slide.chart(), words)).append('.');
        }
        String withStrip = drawn + " " + slide.body();
        if (withStrip.length() <= PostCopy.ALT_TEXT_MAX) {
            return withStrip;
        }
        return drawn.length() <= PostCopy.ALT_TEXT_MAX ? drawn.toString() : shortened(drawn.toString());
    }

    private static String chart(MiniChart chart, Words words) {
        StringBuilder text = new StringBuilder(words.kind(chart.kind()));
        if (Objects.nonNull(chart.from()) && Objects.nonNull(chart.to())) {
            text.append(' ').append(words.from()).append(' ').append(chart.from()).append(' ').append(words.to()).append(' ')
                    .append(chart.to());
        }
        return text.append(": ").append(chart.rows().stream().map(row -> row(row, words)).collect(Collectors.joining(", ")))
                .toString();
    }

    private static String row(MiniChart.Row row, Words words) {
        String values = Objects.isNull(row.versus()) ? String.valueOf(row.value())
                : row.value() + " " + words.versus() + " " + row.versus();
        return row.label() + " " + values + " " + words.of() + " " + MiniChart.VALUE_MAX;
    }

    /** Cut at the last whole word that leaves room for the ellipsis. */
    private static String shortened(String text) {
        String cut = text.substring(0, PostCopy.ALT_TEXT_MAX - ELLIPSIS.length());
        int space = cut.lastIndexOf(' ');
        return (space > 0 ? cut.substring(0, space) : cut).stripTrailing() + ELLIPSIS;
    }

    /** The words of one language. */
    private record Words(String open, String close, String illustration, String comparison, String versus, String of, String from,
            String to, String dots, String bars, String scale) {
        private static final Words SPANISH = new Words("«", "»", "Ilustración en acuarela", "Comparación", "frente a", "de", "de", "a",
                "Gráfico de puntos", "Gráfico de barras", "Escala");
        private static final Words ENGLISH = new Words("“", "”", "Watercolor illustration", "Comparison", "versus", "of", "from", "to",
                "Dot chart", "Bar chart", "Scale");

        static Words in(PostLanguage language) {
            return language == PostLanguage.EN ? ENGLISH : SPANISH;
        }

        String quoted(String text) {
            return open + text + close;
        }

        String kind(MiniChart.Kind kind) {
            return switch (kind) {
                case DOTS -> dots;
                case BARS -> bars;
                case SCALE -> scale;
            };
        }
    }
}
