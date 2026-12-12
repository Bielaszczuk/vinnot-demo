package com.vinnot.marketing.domain.model;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The carousel formats a generated post follows (#556), taken from the reference carousels: each one gives the content
 * slides a count and a sequence. The cover (hook) and the closing card (call to action) come on top of them.
 */
public enum CarouselFormat {
    /** A concept split into its parts: first the whole as a sum, then one part per slide (terroir = soil + climate + relief + people). */
    CONCEPT("concept", 3, 6, "the first slide names the concept as the sum of its parts, then one part per slide"),
    /** Wines or places placed between two ends (light to full body, cold to warm climate). */
    SCALE("scale", 3, 5, "at least one slide is a \"chart\" slide with a \"scale\" chart"),
    /** Two things compared (Merlot vs Cabernet). */
    VERSUS("versus", 3, 5, "at least one slide is a \"versus\" slide"),
    /** A region on the map and what each part of it gives the wine. */
    REGION_MAP("region-map", 3, 6, "at least one slide shows the \"map-vineyard\" spot"),
    /** A process in order, one step per slide (how a red wine is made). */
    STEPS("steps", 4, 7, "one step per slide, in the order they happen"),
    /** How to read a label, one part of the label per slide. */
    LABEL("label", 4, 7, "one part of the label per slide"),
    /** Myths and what is true instead, one pair per slide. */
    MYTH_REALITY("myth-reality", 3, 5, "every slide is a \"versus\" slide: the myth against the reality"),
    /** Trivia: the questions or options first and the answers on the last slide. */
    TRIVIA("trivia", 3, 5, "the questions or options first and every answer on the last slide"),
    /** Pairing by food category, one category per slide. */
    PAIRING("pairing", 3, 6, "one food category per slide and at least one slide with a food spot"),
    /** "N facts about X": one fact per slide, with N written as a digit in the hook. */
    FACTS("facts", 3, 5, "one fact per slide and the hook says how many as a digit, the same as the slides");

    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private final String code;
    private final int minSlides;
    private final int maxSlides;
    private final String sequence;

    CarouselFormat(String code, int minSlides, int maxSlides, String sequence) {
        this.code = code;
        this.minSlides = minSlides;
        this.maxSlides = maxSlides;
        this.sequence = sequence;
    }

    public String code() {
        return code;
    }

    public int minSlides() {
        return minSlides;
    }

    public int maxSlides() {
        return maxSlides;
    }

    /** How the content slides of the format follow each other, as the prompt states it. */
    public String sequence() {
        return sequence;
    }

    /** The format of a code, ignoring case and surrounding spaces; empty for a blank or unknown code. */
    public static Optional<CarouselFormat> find(String code) {
        if (Objects.isNull(code) || code.isBlank()) {
            return Optional.empty();
        }
        String wanted = code.strip().toLowerCase(Locale.ROOT).replace('_', '-');
        return Arrays.stream(values()).filter(format -> format.code.equals(wanted)).findFirst();
    }

    /**
     * What the copy breaks of this format, or empty when it follows it: the slide count, and the slides the format
     * cannot do without. The order of the text is left to the prompt: only what can be checked by its shape is checked.
     */
    public Optional<String> violation(PostCopy copy) {
        Objects.requireNonNull(copy, "copy");
        List<PostCopy.Slide> slides = copy.slides();
        if (slides.size() < minSlides || slides.size() > maxSlides) {
            return Optional.of("format " + code + " needs " + minSlides + " to " + maxSlides + " slides, not " + slides.size());
        }
        return switch (this) {
            case SCALE -> need(slides, slide -> slide.layout() == SlideLayout.CHART && slide.chart().kind() == MiniChart.Kind.SCALE,
                    "a CHART slide with a SCALE chart");
            case VERSUS -> need(slides, slide -> slide.layout() == SlideLayout.VERSUS, "a VERSUS slide");
            case REGION_MAP -> need(slides, slide -> slide.spot() == SpotKey.MAP_VINEYARD, "a slide with the map-vineyard spot");
            case PAIRING -> need(slides, slide -> Objects.nonNull(slide.spot()) && slide.spot().code().startsWith("food-"),
                    "a slide with a food spot");
            case MYTH_REALITY -> slides.stream().allMatch(slide -> slide.layout() == SlideLayout.VERSUS) ? Optional.empty()
                    : Optional.of("format " + code + " needs every slide to be a VERSUS slide");
            case FACTS -> facts(copy.hook(), slides.size());
            default -> Optional.empty();
        };
    }

    private Optional<String> need(List<PostCopy.Slide> slides, Predicate<PostCopy.Slide> wanted, String what) {
        return slides.stream().anyMatch(wanted) ? Optional.empty() : Optional.of("format " + code + " needs " + what);
    }

    private Optional<String> facts(String hook, int count) {
        Matcher number = NUMBER.matcher(hook);
        return number.find() && String.valueOf(count).equals(number.group()) ? Optional.empty()
                : Optional.of("format " + code + " needs the hook to say " + count + " as a digit, one fact per slide");
    }
}
