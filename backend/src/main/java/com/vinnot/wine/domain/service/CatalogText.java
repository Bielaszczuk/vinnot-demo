package com.vinnot.wine.domain.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Compares catalog names and web page text without regard to case, accents or punctuation: "Merlót" and "merlot"
 * read the same, and a phrase only matches whole words.
 */
public final class CatalogText {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[^a-z0-9%]+");

    private CatalogText() {
    }

    /** Lower case, accents removed, every run of other characters turned into one space; null reads as empty. */
    public static String normalize(String text) {
        if (Objects.isNull(text)) {
            return "";
        }
        String unaccented = MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        return SEPARATORS.matcher(unaccented.toLowerCase(Locale.ROOT)).replaceAll(" ").strip();
    }

    /** True when the normalized text holds the phrase as whole words; a blank phrase never matches. */
    public static boolean containsPhrase(String normalizedText, String phrase) {
        String needle = normalize(phrase);
        return !needle.isEmpty() && (" " + normalizedText + " ").contains(" " + needle + " ");
    }
}
