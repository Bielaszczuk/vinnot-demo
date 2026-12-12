package com.vinnot.winery.application.query.model;

import com.vinnot.shared.application.query.SortableField;

/**
 * Columns the staff winery list ({@code GET /admin/wineries}) orders by ({@code sortBy}); ties are broken by ID.
 */
public enum WinerySortField implements SortableField {
    /** Name. */
    NAME("name", "name"),
    /** Founding year; wineries without one go last. */
    ESTABLISHED_YEAR("establishedYear", "establishedYear", true);

    private final String key;
    private final String property;
    private final boolean nullable;

    WinerySortField(String key, String property) {
        this(key, property, false);
    }

    WinerySortField(String key, String property, boolean nullable) {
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
