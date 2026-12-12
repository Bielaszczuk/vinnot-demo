package com.vinnot.admin.application.query.model;

import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.application.util.SearchInputLimits;

public record SearchAdminEventsQuery(
        String search,
        String type,
        String city,
        int page,
        int size,
        ListSort<AdminEventSortField> sort
) {
    public SearchAdminEventsQuery {
        SearchInputLimits.text(search, type, city);
    }

    public SearchAdminEventsQuery(String search, String type, String city, int page, int size) {
        this(search, type, city, page, size, null);
    }
}
