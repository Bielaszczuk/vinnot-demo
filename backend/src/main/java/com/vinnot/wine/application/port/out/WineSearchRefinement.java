package com.vinnot.wine.application.port.out;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

/**
 * Optional catalog-search refinements on top of text, type, winery, origin and grape.
 *
 * @param vintage    exact vintage, or {@code null}
 * @param minPrice   lowest accepted price: the wine's price range must reach it, or {@code null}
 * @param maxPrice   highest accepted price: the wine's price range must start at or below it, or {@code null}
 * @param minRating  lowest accepted average rating, or {@code null}
 * @param featured   only featured ({@code true}) or only non-featured ({@code false}) wines, or {@code null}
 * @param sortBy     requested order, or {@code null} for the default order (relevance for text, name otherwise)
 * @param descending whether {@code sortBy} runs in descending order
 */
public record WineSearchRefinement(
        Integer vintage,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal minRating,
        Boolean featured,
        SortField sortBy,
        boolean descending
) {

    private static final WineSearchRefinement NONE =
            new WineSearchRefinement(null, null, null, null, null, null, false);

    /** Sortable catalog fields. */
    public enum SortField {
        NAME, VINTAGE, PRICE_MIN, PRICE_MAX, RATING, CREATED_AT,
        /** Wine type; accepted only for the staff list. */
        TYPE,
        /** Active state; accepted only for the staff list. */
        ACTIVE;

        /**
         * Maps an accepted {@code sortBy} option (case-insensitive) to its field.
         *
         * @return the field, or {@code null} for a blank option
         */
        public static SortField fromOption(String option) {
            if (Objects.isNull(option) || option.isBlank()) {
                return null;
            }
            return switch (option.toLowerCase(Locale.ROOT)) {
                case "name" -> NAME;
                case "vintage" -> VINTAGE;
                case "price", "pricemin" -> PRICE_MIN;
                case "pricemax" -> PRICE_MAX;
                case "rating", "ratingaverage" -> RATING;
                case "created_at", "createdat" -> CREATED_AT;
                case "type" -> TYPE;
                case "active" -> ACTIVE;
                default -> throw new IllegalArgumentException("Unsupported sort option: " + option);
            };
        }
    }

    /** No refinement: the search keeps its default filters and order. */
    public static WineSearchRefinement none() {
        return NONE;
    }

    /**
     * Builds a refinement from the search options; a blank sort keeps the default order
     * and the direction defaults to ascending.
     */
    public static WineSearchRefinement of(Integer vintage, BigDecimal minPrice, BigDecimal maxPrice,
                                          BigDecimal minRating, Boolean featured,
                                          String sortBy, String sortDirection) {
        return new WineSearchRefinement(vintage, minPrice, maxPrice, minRating, featured,
                SortField.fromOption(sortBy), "desc".equalsIgnoreCase(sortDirection));
    }

    /** Whether no filter and no order is requested. */
    public boolean isEmpty() {
        return Objects.isNull(vintage) && Objects.isNull(minPrice) && Objects.isNull(maxPrice)
                && Objects.isNull(minRating) && Objects.isNull(featured) && Objects.isNull(sortBy);
    }
}
