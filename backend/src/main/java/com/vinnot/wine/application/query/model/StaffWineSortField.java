package com.vinnot.wine.application.query.model;

import com.vinnot.shared.application.query.SortableField;

/**
 * Columns the staff wine list ({@code GET /admin/wines}) orders by ({@code sortBy}). The property is the catalog search order option ({@link SearchWinesQuery#sortBy()}) the list passes on; ties are broken by name and ID, or by ID.
 */
public enum StaffWineSortField implements SortableField {
    /** Name. */
    NAME("name", "name"),
    /** Wine type, by its code, then name. */
    WINE_TYPE("wineType", "type"),
    /** Average rating. */
    RATING_AVERAGE("ratingAverage", "rating"),
    /** Active state (ascending: inactive first), then name. */
    IS_ACTIVE("isActive", "active");

    private final String key;
    private final String property;
    private final boolean nullable;

    StaffWineSortField(String key, String property) {
        this(key, property, false);
    }

    StaffWineSortField(String key, String property, boolean nullable) {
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
