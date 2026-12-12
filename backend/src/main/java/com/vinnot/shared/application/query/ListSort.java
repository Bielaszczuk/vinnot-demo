package com.vinnot.shared.application.query;

import com.vinnot.shared.domain.valueobject.PageQuery;

import java.util.Objects;

/**
 * An explicit order requested for a staff list: one of the list's sortable fields and a direction (ascending when
 * missing). A query without a {@code ListSort} keeps the list's default order.
 *
 * @param field     the field to order by
 * @param direction the direction
 * @param <F>       the list's sortable fields
 */
public record ListSort<F extends Enum<F> & SortableField>(F field, PageQuery.SortDirection direction) {

    public ListSort {
        Objects.requireNonNull(field, "field");
        direction = Objects.requireNonNullElse(direction, PageQuery.SortDirection.ASC);
    }

    /** Whether the order runs from the largest value to the smallest. */
    public boolean descending() {
        return direction == PageQuery.SortDirection.DESC;
    }

    /** The page in this order; the persistence adapter breaks ties by ID. */
    public PageQuery toPageQuery(int page, int size) {
        return PageQuery.sorted(page, size, field.property(), direction, field.nullable());
    }
}
