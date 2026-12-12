package com.vinnot.wine.application.query.model;

import com.vinnot.shared.application.query.ListSort;
import com.vinnot.wine.domain.model.WineSubmissionStatus;
import com.vinnot.shared.application.util.SearchInputLimits;

/**
 * Staff submission list.
 *
 * @param status   only this status, or {@code null}
 * @param search   keyword, or {@code null}
 * @param page     zero-based page
 * @param size     page size
 * @param sort     requested order, or {@code null} for newest first
 * @param language the reader's language ({@code es} or {@code en}) for reasons shown as text
 */
public record SearchWineSubmissionsQuery(
        WineSubmissionStatus status, String search, int page, int size, ListSort<WineSubmissionSortField> sort,
        String language) {
    public SearchWineSubmissionsQuery {
        SearchInputLimits.text(search);
    }

    public SearchWineSubmissionsQuery(WineSubmissionStatus status, String search, int page, int size) {
        this(status, search, page, size, null, "es");
    }
}
