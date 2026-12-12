package com.vinnot.wineroute.application.query.model;

import com.vinnot.shared.application.query.SortableField;

/**
 * Columns the staff route list ({@code GET /admin/routes}) orders by ({@code sortBy}); ties are broken by ID.
 */
public enum WineRouteSortField implements SortableField {
    /** Name. */
    NAME("name", "name"),
    /** Status, by its code. */
    STATUS("status", "status"),
    /**
     * The duration the staff list shows: the Short, Medium or Long category, then the estimated minutes. Routes
     * without a category go last, and within a category routes without minutes go last.
     */
    ESTIMATED_DURATION("estimatedDuration", "durationRank,estimatedDurationMinutes", true);

    private final String key;
    private final String property;
    private final boolean nullable;

    WineRouteSortField(String key, String property) {
        this(key, property, false);
    }

    WineRouteSortField(String key, String property, boolean nullable) {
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
