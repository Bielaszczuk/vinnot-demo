package com.vinnot.admin.application.query.model;

import com.vinnot.shared.application.query.SortableField;

/**
 * Columns {@code GET /admin/events} orders by ({@code sortBy}); ties are broken by ID.
 */
public enum AdminEventSortField implements SortableField {
    /** Title. */
    TITLE("title", "title"),
    /** Event type, by its code. */
    TYPE("type", "eventType"),
    /** Status, by its code. */
    STATUS("status", "status"),
    /** Start date. */
    START_DATE("startDate", "startDate"),
    /** City; events with an empty or blank city, or none, go last. */
    LOCATION_CITY("locationCity", "locationCitySortKey", true),
    /** Confirmed attendees. */
    CURRENT_ATTENDEES("currentAttendees", "currentAttendees");

    private final String key;
    private final String property;
    private final boolean nullable;

    AdminEventSortField(String key, String property) {
        this(key, property, false);
    }

    AdminEventSortField(String key, String property, boolean nullable) {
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
