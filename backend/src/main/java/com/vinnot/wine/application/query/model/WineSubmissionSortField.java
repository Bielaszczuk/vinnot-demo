package com.vinnot.wine.application.query.model;

import com.vinnot.shared.application.query.SortableField;

/**
 * Columns the staff submission list ({@code GET /admin/wine-submissions}) orders by ({@code sortBy}); ties are broken by ID.
 */
public enum WineSubmissionSortField implements SortableField {
    /** Proposed wine name. */
    WINE_NAME("wineName", "wineName"),
    /** Proposed winery name. */
    WINERY_NAME("wineryName", "wineryName"),
    /** Status, by its code. */
    STATUS("status", "status"),
    /** Submission date. */
    CREATED_AT("createdAt", "createdAt");

    private final String key;
    private final String property;
    private final boolean nullable;

    WineSubmissionSortField(String key, String property) {
        this(key, property, false);
    }

    WineSubmissionSortField(String key, String property, boolean nullable) {
        this.key = key;
        this.property = property;
        this.nullable = nullable;
    }

    @Override
    public String key() {
        return key;
    }

    @Override
    public String property() {
        return property;
    }

    @Override
    public boolean nullable() {
        return nullable;
    }
}
