package com.vinnot.shared.infrastructure.persistence;

import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public final class PageMapper {

    private PageMapper() {
    }

    /** Unique property that breaks ties so offset pages neither repeat nor skip rows. */
    static final String TIE_BREAKER = "id";

    /**
     * Converts a domain {@link PageQuery} to a Spring Data {@link Pageable}.
     *
     * <p>The requested sort, and any {@code ORDER BY} of the repository query, is
     * always followed by {@code id} ascending: ordering only by non-unique columns
     * lets the database return tied rows in a different order on every page. A
     * comma-separated {@code sortBy} orders by each field in turn, all in the
     * requested direction; {@code nullsLast} puts rows without a value last.
     */
    public static Pageable toPageable(PageQuery query) {
        Sort tieBreaker = Sort.by(Sort.Direction.ASC, TIE_BREAKER);
        if (Objects.nonNull(query.sortBy()) && !query.sortBy().isBlank()) {
            Sort.Direction direction = query.sortDirection() == PageQuery.SortDirection.DESC
                    ? Sort.Direction.DESC : Sort.Direction.ASC;
            List<Sort.Order> orders = Arrays.stream(query.sortBy().split(","))
                    .map(String::trim)
                    .filter(property -> !property.isEmpty())
                    .map(property -> query.nullsLast()
                            ? new Sort.Order(direction, property).nullsLast()
                            : new Sort.Order(direction, property))
                    .toList();
            Sort requested = Sort.by(orders);
            boolean endsWithId = orders.stream().anyMatch(order -> TIE_BREAKER.equals(order.getProperty()));
            Sort sort = endsWithId ? requested : requested.and(tieBreaker);
            return PageRequest.of(query.page(), query.size(), sort);
        }
        return PageRequest.of(query.page(), query.size(), tieBreaker);
    }

    /**
     * Converts a Spring Data {@link Page} to a domain {@link PageResult}.
     */
    public static <T> PageResult<T> toPageResult(Page<T> page) {
        return PageResult.of(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements()
        );
    }
}

