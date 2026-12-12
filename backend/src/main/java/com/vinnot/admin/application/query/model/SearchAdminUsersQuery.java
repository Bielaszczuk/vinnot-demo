package com.vinnot.admin.application.query.model;

import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.application.util.SearchInputLimits;

/**
 * Staff user list.
 *
 * @param search keyword over username, email and names, or {@code null}
 * @param page   zero-based page
 * @param size   page size
 * @param sort   requested order, or {@code null} for username order
 */
public record SearchAdminUsersQuery(
        String search,
        int page,
        int size,
        ListSort<AdminUserSortField> sort
) {
    public SearchAdminUsersQuery {
        SearchInputLimits.text(search);
    }

    public SearchAdminUsersQuery(String search, int page, int size) {
        this(search, page, size, null);
    }
}
