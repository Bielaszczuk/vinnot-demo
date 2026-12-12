package com.vinnot.wine.domain.model;

import java.util.List;
import java.util.Objects;

/**
 * How well a suggested value is backed (#568): HIGH when pages on at least two different sites state it, MEDIUM when
 * only one site does. A value no fetched page states is never stored, so no lower level exists.
 */
public enum WineCatalogSuggestionConfidence {
    HIGH,
    MEDIUM;

    private static final int SITES_FOR_HIGH = 2;

    /** The level the verified sources support: two distinct registrable domains or more are HIGH. */
    public static WineCatalogSuggestionConfidence fromSources(List<WineCatalogSuggestionSource> sources) {
        long sites = Objects.requireNonNullElse(sources, List.<WineCatalogSuggestionSource>of()).stream()
                .map(WineCatalogSuggestionSource::registrableDomain).distinct().count();
        return sites >= SITES_FOR_HIGH ? HIGH : MEDIUM;
    }
}
