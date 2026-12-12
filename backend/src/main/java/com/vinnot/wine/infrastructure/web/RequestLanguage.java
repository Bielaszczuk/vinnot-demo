package com.vinnot.wine.infrastructure.web;

import java.util.Locale;
import java.util.Objects;

/** The reader's language from {@code Accept-Language}: the first of {@code es} or {@code en} it ranks, else Spanish. */
public final class RequestLanguage {
    private static final String DEFAULT = "es";

    private RequestLanguage() {
    }

    public static String fromAcceptLanguage(String header) {
        if (Objects.isNull(header) || header.isBlank()) {
            return DEFAULT;
        }
        try {
            return Locale.LanguageRange.parse(header).stream()
                    .map(range -> range.getRange().split("-")[0].toLowerCase(Locale.ROOT))
                    .filter(language -> "es".equals(language) || "en".equals(language))
                    .findFirst().orElse(DEFAULT);
        } catch (IllegalArgumentException malformed) {
            return DEFAULT;
        }
    }
}
