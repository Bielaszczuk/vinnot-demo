package com.vinnot.admin.application.query.model;

import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.application.util.SearchInputLimits;

/**
 * Staff review list.
 *
 * @param search keyword over title, comment, username and wine name, or {@code null}
 * @param page   zero-based page
 * @param size   page size
 * @param sort   requested order, or {@code null} for newest first
 */
public record SearchAdminReviewsQuery(
        String search,
        int page,
        int size,
        ListSort<AdminReviewSortField> sort
) {
    public SearchAdminReviewsQuery {
        SearchInputLimits.text(search);
    }

    public SearchAdminReviewsQuery(String search, int page, int size) {
        this(search, page, size, null);
    }
}
