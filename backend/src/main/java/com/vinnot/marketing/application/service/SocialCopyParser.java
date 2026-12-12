package com.vinnot.marketing.application.service;

import com.vinnot.marketing.application.model.FactCheckResult;
import com.vinnot.marketing.domain.exception.InvalidPostCopyException;
import com.vinnot.marketing.domain.model.CarouselFormat;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopies;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;
import com.vinnot.marketing.domain.service.CaptionRepetition;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Turns the model's JSON into validated copy in every language (#489, #497), and its verdict into a fact-check result.
 * Both languages must be valid: one invalid or missing language makes the whole answer invalid. A caption that repeats
 * the hook, a slide or the call to action instead of going deeper is invalid too (#556), so the model writes it again;
 * the editor's own captions are not checked. Each generated slide carries a design (#556): its headline must be short,
 * and a design element the model got wrong is dropped rather than discarding the answer. The answer names its
 * {@link CarouselFormat}, and both languages must follow its slide count and the slides it cannot do without.
 */
@Service
public class SocialCopyParser {
    /** A generated slide's title is a headline: the prompt asks for 2 to 5 words and more than 5 is rejected. */
    static final int HEADLINE_WORDS_MIN = 2;
    static final int HEADLINE_WORDS_MAX = 5;

    public PostCopies copies(Map<String, Object> response) {
        Map<String, Object> json = Objects.requireNonNullElse(response, Map.of());
        CarouselFormat format = CarouselFormat.find(string(json.get("format"))).orElseThrow(() -> new InvalidPostCopyException(
                "format must be one of " + Arrays.stream(CarouselFormat.values()).map(CarouselFormat::code).collect(Collectors.joining(", "))));
        String illustration = illustration(json.get("illustration"));
        return new PostCopies(copy(PostLanguage.ES, json.get(PostLanguage.ES.code()), illustration, format),
                copy(PostLanguage.EN, json.get(PostLanguage.EN.code()), illustration, format));
    }

    private static PostCopy copy(PostLanguage language, Object value, String illustration, CarouselFormat format) {
        if (!(value instanceof Map<?, ?> json)) {
            throw new InvalidPostCopyException(language.code() + ": copy is required");
        }
        try {
            PostCopy copy = PostCopy.of(language, string(json.get("hook")), slides(json.get("slides")), string(json.get("caption")),
                    strings(json.get("hashtags")), string(json.get("altText")), string(json.get("cta")), illustration);
            CaptionRepetition.find(copy).ifPresent(repeated -> {
                throw new InvalidPostCopyException("caption repeats the text of " + repeated + "; it must go deeper (the why, "
                        + "an example, a nuance or a practical tip) without repeating the slides");
            });
            format.violation(copy).ifPresent(violation -> {
                throw new InvalidPostCopyException(violation);
            });
            return copy;
        } catch (InvalidPostCopyException exception) {
            throw new InvalidPostCopyException(language.code() + ": " + exception.getMessage());
        }
    }

    /** The optional shared hero subject (#492); one too long to use is dropped rather than discarding valid copy. */
    private static String illustration(Object value) {
        String subject = string(value);
        return Objects.isNull(subject) || subject.strip().length() > PostCopy.ILLUSTRATION_MAX ? null : subject;
    }

    /**
     * The fields each language of an answer holds, with their lengths and never their text, so a rejected answer can
     * be logged (#501).
     */
    public String shape(Map<String, Object> response) {
        if (Objects.isNull(response) || response.isEmpty()) {
            return "empty";
        }
        return new TreeMap<>(response).entrySet().stream().map(entry -> entry.getKey() + describe(entry.getValue()))
                .collect(Collectors.joining(" "));
    }

    private static String describe(Object value) {
        if (value instanceof Map<?, ?> fields) {
            return fields.entrySet().stream().map(field -> field.getKey() + "=" + size(field.getValue())).sorted()
                    .collect(Collectors.joining(",", "{", "}"));
        }
        return "=" + size(value);
    }

    private static String size(Object value) {
        if (value instanceof String text) {
            return String.valueOf(text.length());
        }
        if (value instanceof List<?> items) {
            return String.valueOf(items.size());
        }
        return Objects.isNull(value) ? "null" : value.getClass().getSimpleName();
    }

    public FactCheckResult factCheck(Map<String, Object> response) {
        Map<String, Object> json = Objects.requireNonNullElse(response, Map.of());
        List<String> issues = strings(json.get("issues"));
        Object ok = json.get("ok");
        boolean verdict = Objects.isNull(ok) ? issues.isEmpty() : Boolean.parseBoolean(String.valueOf(ok));
        return new FactCheckResult(verdict, issues);
    }

    private static List<PostCopy.Slide> slides(Object value) {
        if (!(value instanceof List<?> items)) {
            throw new InvalidPostCopyException("slides must be a list of title and body");
        }
        return items.stream().map(item -> {
            if (!(item instanceof Map<?, ?> slide)) {
                throw new InvalidPostCopyException("slides must be a list of title and body");
            }
            return slide(slide);
        }).toList();
    }

    /**
     * A generated slide always has a design (#556): its text must be valid and its headline short, while a design element
     * the model got wrong is dropped instead of discarding the answer. A missing or unknown layout is {@code SPOT}, an
     * unknown spot is none, a {@code CHART} slide without a usable chart becomes {@code SPOT}, a {@code VERSUS} chart that
     * does not compare both sides is dropped, and only a {@code VERSUS} slide keeps a second spot.
     */
    private static PostCopy.Slide slide(Map<?, ?> json) {
        String title = string(json.get("title"));
        if (Objects.nonNull(title) && words(title) > HEADLINE_WORDS_MAX) {
            throw new InvalidPostCopyException("slide title \"" + title.strip() + "\" must be a headline of " + HEADLINE_WORDS_MIN
                    + " to " + HEADLINE_WORDS_MAX + " words");
        }
        SlideLayout layout = SlideLayout.find(string(json.get("layout"))).orElse(SlideLayout.SPOT);
        MiniChart chart = chart(json.get("chart"));
        if (layout == SlideLayout.CHART && (Objects.isNull(chart) || !chart.single())) {
            layout = SlideLayout.SPOT;
        }
        if (layout == SlideLayout.SPOT || (layout == SlideLayout.VERSUS && Objects.nonNull(chart)
                && (chart.kind() == MiniChart.Kind.SCALE || !chart.compares()))) {
            chart = null;
        }
        SpotKey versusSpot = layout == SlideLayout.VERSUS ? spot(json.get("versusSpot")) : null;
        return new PostCopy.Slide(title, string(json.get("body")), layout, spot(json.get("spot")), versusSpot, chart);
    }

    private static int words(String text) {
        String trimmed = text.strip();
        return trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
    }

    private static SpotKey spot(Object value) {
        return SpotKey.find(string(value)).orElse(null);
    }

    /** The chart of a generated slide, or none when it is missing or breaks a rule. */
    private static MiniChart chart(Object value) {
        if (!(value instanceof Map<?, ?> json) || !(json.get("rows") instanceof List<?> items)) {
            return null;
        }
        try {
            List<MiniChart.Row> rows = items.stream().map(item -> {
                if (!(item instanceof Map<?, ?> row)) {
                    throw new InvalidPostCopyException("chart rows must be objects");
                }
                return new MiniChart.Row(string(row.get("label")), number(row.get("value")),
                        Objects.isNull(row.get("versus")) ? null : number(row.get("versus")));
            }).toList();
            return MiniChart.Kind.find(string(json.get("kind")))
                    .map(kind -> new MiniChart(kind, string(json.get("from")), string(json.get("to")), rows)).orElse(null);
        } catch (InvalidPostCopyException exception) {
            return null;
        }
    }

    private static int number(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).strip());
        } catch (NumberFormatException exception) {
            throw new InvalidPostCopyException("chart values must be numbers");
        }
    }

    private static List<String> strings(Object value) {
        if (value instanceof List<?> items) {
            return items.stream().filter(Objects::nonNull).map(String::valueOf).toList();
        }
        return List.of();
    }

    private static String string(Object value) {
        return Objects.isNull(value) ? null : String.valueOf(value);
    }
}
