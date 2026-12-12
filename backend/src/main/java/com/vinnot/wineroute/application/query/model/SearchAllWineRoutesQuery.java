package com.vinnot.wineroute.application.query.model;

import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.application.util.SearchInputLimits;

/**
 * Query to search all wine routes (admin, no status filter).
 *
 * @param searchTerm keyword over the name, or {@code null}
 * @param page       zero-based page
 * @param size       page size
 * @param sort       requested order, or {@code null} for newest first
 */
public record SearchAllWineRoutesQuery(
        String searchTerm,
        int page,
        int size,
        ListSort<WineRouteSortField> sort
) {
    public SearchAllWineRoutesQuery {
        SearchInputLimits.text(searchTerm);
    }

    public SearchAllWineRoutesQuery(String searchTerm, int page, int size) {
        this(searchTerm, page, size, null);
    }
}
