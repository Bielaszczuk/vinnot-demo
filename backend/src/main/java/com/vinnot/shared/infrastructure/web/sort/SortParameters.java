package com.vinnot.shared.infrastructure.web.sort;

import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.application.query.SortableField;
import com.vinnot.shared.domain.valueobject.PageQuery;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Reads the optional {@code sortBy} and {@code sortDirection} parameters of a staff list. Both ignore case;
 * {@code sortBy} must be one of the list's keys and {@code sortDirection} {@code asc} or {@code desc}. Anything
 * else is rejected with {@link InvalidSortParameterException}. Without {@code sortBy} the list keeps its default
 * order and {@code sortDirection} is ignored, whatever its value.
 */
public final class SortParameters {

    public static final String SORT_BY = "sortBy";
    public static final String SORT_DIRECTION = "sortDirection";
    private static final List<String> DIRECTIONS = List.of("asc", "desc");

    private SortParameters() {
    }

    /**
     * The requested order, or {@code null} for the list's default order.
     *
     * @param sortBy        the {@code sortBy} parameter, possibly missing
     * @param sortDirection the {@code sortDirection} parameter, possibly missing
     * @param fields        the list's sortable fields
     */
    public static <F extends Enum<F> & SortableField> ListSort<F> parse(String sortBy, String sortDirection,
                                                                         Class<F> fields) {
        if (Objects.isNull(sortBy) || sortBy.isBlank()) {
            return null;
        }
        PageQuery.SortDirection direction = direction(sortDirection);
        String requested = sortBy.trim();
        F field = Arrays.stream(fields.getEnumConstants())
                .filter(candidate -> candidate.key().equalsIgnoreCase(requested))
                .findFirst()
                .orElseThrow(() -> new InvalidSortParameterException(SORT_BY,
                        Arrays.stream(fields.getEnumConstants()).map(SortableField::key).toList()));
        return new ListSort<>(field, direction);
    }

    private static PageQuery.SortDirection direction(String sortDirection) {
        if (Objects.isNull(sortDirection) || sortDirection.isBlank()) {
            return PageQuery.SortDirection.ASC;
        }
        return switch (sortDirection.trim().toLowerCase(Locale.ROOT)) {
            case "asc" -> PageQuery.SortDirection.ASC;
            case "desc" -> PageQuery.SortDirection.DESC;
            default -> throw new InvalidSortParameterException(SORT_DIRECTION, DIRECTIONS);
        };
    }
}
