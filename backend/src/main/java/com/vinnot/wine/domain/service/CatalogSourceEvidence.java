package com.vinnot.wine.domain.service;

import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the text of one fetched web page states about a wine (#568): whether it names the wine or its winery, the
 * grapes, the share of each grape and an altitude. A suggested value counts as verified only when a page that names
 * the wine also states the value. Names are compared as whole words without case or accents; an altitude must appear
 * as a number followed by a unit (m, msnm, masl, metros, meters, or feet converted to meters), alone or as the end of
 * a range such as "entre 900 y 1.700 metros".
 */
public final class CatalogSourceEvidence {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final String NUMBER = "(?<![\\d.,])(\\d{1,3}(?:[.,]\\d{3})+|\\d{1,5})(?!\\d)";
    private static final String METERS =
            "(?:m\\.?s\\.?n\\.?m\\.?|m\\.?a\\.?s\\.?l\\.?|mts?\\.?|meters?|metres?|metros?|m)(?![a-z])";
    private static final String FEET = "(?:ft|feet|foot|pies)(?![a-z])";
    private static final String CONNECTOR = "\\s*(?:-|–|—|a|to|y|and|hasta|al)\\s*";
    private static final Pattern ALTITUDE = Pattern.compile(NUMBER + "\\s*(?:(" + METERS + ")|(" + FEET + ")|"
            + CONNECTOR + NUMBER + "\\s*(?:(" + METERS + ")|(" + FEET + ")))");
    /** Capturing groups of {@link #ALTITUDE}: a number with its unit, or a range whose unit follows its end. */
    private static final int FIRST_NUMBER = 1;
    private static final int SINGLE_FEET = 3;
    private static final int RANGE_END = 4;
    private static final int RANGE_FEET = 6;
    private static final Pattern SHARE = Pattern.compile(
            "(?<![\\d.,])(\\d{1,3})\\s*(?:%|por ciento|percent|per cent)");
    private static final double METERS_PER_FOOT = 0.3048;
    /** How far an altitude given in feet may differ from the proposed meters once converted (rounding). */
    private static final double FEET_TOLERANCE = 0.03;

    private final String words;
    private final Set<Integer> shares = new HashSet<>();
    private final Set<Integer> meters = new HashSet<>();
    private final List<Double> feetInMeters = new ArrayList<>();

    private CatalogSourceEvidence(String text) {
        this.words = CatalogText.normalize(text);
        String plain = MARKS.matcher(Normalizer.normalize(Objects.requireNonNullElse(text, ""), Normalizer.Form.NFD))
                .replaceAll("").toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        Matcher share = SHARE.matcher(plain);
        while (share.find()) {
            shares.add(Integer.parseInt(share.group(1)));
        }
        Matcher altitude = ALTITUDE.matcher(plain);
        while (altitude.find()) {
            boolean inFeet = Objects.nonNull(altitude.group(SINGLE_FEET))
                    || Objects.nonNull(altitude.group(RANGE_FEET));
            record(altitude.group(FIRST_NUMBER), inFeet);
            record(altitude.group(RANGE_END), inFeet);
        }
    }

    /** Reads the plain text of a page; null reads as an empty page. */
    public static CatalogSourceEvidence of(String pageText) {
        return new CatalogSourceEvidence(pageText);
    }

    private void record(String number, boolean inFeet) {
        if (Objects.isNull(number)) {
            return;
        }
        int value = Integer.parseInt(number.replace(".", "").replace(",", ""));
        if (inFeet) {
            feetInMeters.add(value * METERS_PER_FOOT);
        } else {
            meters.add(value);
        }
    }

    /** True when the page names the wine or its winery. */
    public boolean mentionsWine(String wineName, String wineryName) {
        return mentions(wineName) || mentions(wineryName);
    }

    /** True when the page holds the name as whole words. */
    public boolean mentions(String name) {
        return CatalogText.containsPhrase(words, name);
    }

    /** True when the page names every one of the given names; an empty list states nothing. */
    public boolean mentionsAll(List<String> names) {
        return !names.isEmpty() && names.stream().allMatch(this::mentions);
    }

    /** True when the composition has shares and the page states every one of them as a percentage. */
    public boolean statesShares(GrapeComposition composition) {
        return composition.hasPercentages() && composition.shares().stream()
                .map(GrapeComposition.Share::percent).filter(Objects::nonNull).allMatch(shares::contains);
    }

    /** True when the page gives both ends of the range (or the single altitude) as altitudes with a unit. */
    public boolean statesAltitude(VineyardAltitude altitude) {
        return statesMeters(altitude.minMeters()) && statesMeters(altitude.maxMeters());
    }

    private boolean statesMeters(int value) {
        return meters.contains(value) || feetInMeters.stream()
                .anyMatch(converted -> Math.abs(converted - value) <= value * FEET_TOLERANCE);
    }
}
