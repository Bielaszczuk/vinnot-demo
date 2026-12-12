package com.vinnot.wine.application.query.model;

import com.vinnot.shared.application.query.Query;
import com.vinnot.shared.application.util.SearchInputLimits;
import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import com.vinnot.wine.application.query.response.WineSummaryResponse;
import com.vinnot.shared.domain.valueobject.PageResult;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import java.util.Set;

/**
 * Query to search wines with filters.
 *
 * @param searchTerm    the search term (searches wine name and winery name)
 * @param wineType      the wine type filter
 * @param wineryId      the winery ID filter
 * @param country       the country filter
 * @param region        the region filter
 * @param grapeVariety  the grape variety filter
 * @param vintage       the vintage filter
 * @param minPrice      the minimum price filter
 * @param maxPrice      the maximum price filter
 * @param minRating     the minimum rating filter
 * @param featured      the featured filter
 * @param sortBy        the sort field (NAME, VINTAGE, PRICE, RATING, CREATED_AT; the staff list also TYPE, ACTIVE)
 * @param sortDirection the sort direction (ASC, DESC)
 * @param page          the page number
 * @param size          the page size
 */
public record SearchWinesQuery(
        String searchTerm,
        String wineType,
        UUID wineryId,
        String country,
        String region,
        String grapeVariety,
        Integer vintage,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal minRating,
        Boolean featured,
        String sortBy,
        String sortDirection,
        boolean includeInactive,
        int page,
        int size
) implements Query<PageResult<WineSummaryResponse>> {

    public SearchWinesQuery {
        SearchInputLimits.text(searchTerm, wineType, country, region, grapeVariety);
        SearchInputLimits.option(sortBy, includeInactive ? STAFF_SORT_OPTIONS : PUBLIC_SORT_OPTIONS);
        SearchInputLimits.option(sortDirection, Set.of("asc", "desc"));
        requireRange(Objects.isNull(vintage) || (vintage >= MIN_VINTAGE && vintage <= MAX_VINTAGE),
                "vintage must be between 1800 and 2100");
        requireRange(isNullOrNonNegative(minPrice) && isNullOrNonNegative(maxPrice),
                "price filters cannot be negative");
        requireRange(Objects.isNull(minPrice) || Objects.isNull(maxPrice) || minPrice.compareTo(maxPrice) <= 0,
                "minPrice cannot be greater than maxPrice");
        requireRange(Objects.isNull(minRating)
                        || (minRating.signum() >= 0 && minRating.compareTo(MAX_RATING) <= 0),
                "minRating must be between 0 and 5");
    }

    private static final Set<String> PUBLIC_SORT_OPTIONS = Set.of("name", "vintage", "price", "pricemin",
            "pricemax", "rating", "ratingaverage", "created_at", "createdat");
    /** The staff list ({@code includeInactive}) may also order by type and by active state. */
    private static final Set<String> STAFF_SORT_OPTIONS = Set.of("name", "vintage", "price", "pricemin",
            "pricemax", "rating", "ratingaverage", "created_at", "createdat", "type", "active");
    private static final int MIN_VINTAGE = 1800;
    private static final int MAX_VINTAGE = 2100;
    private static final BigDecimal MAX_RATING = BigDecimal.valueOf(5);

    private static boolean isNullOrNonNegative(BigDecimal value) {
        return Objects.isNull(value) || value.signum() >= 0;
    }

    private static void requireRange(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolationException("INVALID_SEARCH_RANGE", message);
        }
    }

    public SearchWinesQuery(String searchTerm, String wineType, UUID wineryId, int page, int size) {
        this(searchTerm, wineType, wineryId, null, null, null, null,
                null, null, null, null, null, null, false, page, size);
    }

    public SearchWinesQuery(String searchTerm, String wineType, UUID wineryId,
                              int page, int size, boolean includeInactive) {
        this(searchTerm, wineType, wineryId, null, null, null, null,
                null, null, null, null, null, null, includeInactive, page, size);
    }
}
