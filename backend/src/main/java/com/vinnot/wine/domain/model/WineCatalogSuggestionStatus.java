package com.vinnot.wine.domain.model;

/** Review state of a catalog suggestion: only a pending one can be approved or rejected. */
public enum WineCatalogSuggestionStatus {
    PENDING,
    APPROVED,
    REJECTED
}
