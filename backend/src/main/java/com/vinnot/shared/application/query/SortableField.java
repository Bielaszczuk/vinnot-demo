package com.vinnot.shared.application.query;

/**
 * A column a staff list can be ordered by: the key clients send as {@code sortBy} and the model field, or
 * comma-separated fields, the persistence adapter orders by.
 */
public interface SortableField {

    /** The {@code sortBy} value clients send, in camelCase. */
    String key();

    /** The model field, or comma-separated fields ordered in turn, all in the requested direction. */
    String property();

    /** Whether the field may be empty; rows without a value then go last in both directions. */
    default boolean nullable() {
        return false;
    }
}
