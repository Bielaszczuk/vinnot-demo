package com.vinnot.admin.application.query.model;

import com.vinnot.shared.application.query.SortableField;

/**
 * Columns {@code GET /admin/users} orders by ({@code sortBy}); ties are broken by ID.
 */
public enum AdminUserSortField implements SortableField {
    /** Username. */
    USERNAME("username", "username"),
    /** Email address. */
    EMAIL("email", "email"),
    /** Account state: the lock flag, then the active flag (ascending: disabled, active, locked). */
    STATUS("status", "locked,active"),
    /** Last sign-in; accounts that never signed in go last. */
    LAST_LOGIN_AT("lastLoginAt", "lastLoginAt", true);

    private final String key;
    private final String property;
    private final boolean nullable;

    AdminUserSortField(String key, String property) {
        this(key, property, false);
    }

    AdminUserSortField(String key, String property, boolean nullable) {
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
