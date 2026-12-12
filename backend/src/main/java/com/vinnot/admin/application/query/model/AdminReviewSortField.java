package com.vinnot.admin.application.query.model;

import com.vinnot.shared.application.query.SortableField;

/**
 * Columns {@code GET /admin/reviews} orders by ({@code sortBy}); ties are broken by ID.
 */
public enum AdminReviewSortField implements SortableField {
    /** Rating. */
    RATING("rating", "rating"),
    /** Title; reviews with an empty or blank title, or none, go last. */
    TITLE("title", "titleSortKey", true),
    /** Likes. */
    LIKES_COUNT("likesCount", "likesCount"),
    /** Publication date. */
    CREATED_AT("createdAt", "createdAt");

    private final String key;
    private final String property;
    private final boolean nullable;

    AdminReviewSortField(String key, String property) {
        this(key, property, false);
    }

    AdminReviewSortField(String key, String property, boolean nullable) {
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
