package com.vinnot.wine.domain.model;

/**
 * The catalog fields of a wine the AI may propose when they are missing (#563), including the altitude range of the
 * wine's own vineyards (#568).
 */
public enum WineCatalogSuggestionField {
    GRAPES,
    REGION,
    COUNTRY,
    ALTITUDE
}
