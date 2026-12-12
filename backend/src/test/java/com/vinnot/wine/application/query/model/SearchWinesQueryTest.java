package com.vinnot.wine.application.query.model;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchWinesQueryTest {

    @Test
    void acceptsRefinementsInsideTheirRanges() {
        assertThatCode(() -> query(1800, "0", "0", "0")).doesNotThrowAnyException();
        assertThatCode(() -> query(2100, "10.50", "10.50", "5")).doesNotThrowAnyException();
        assertThatCode(() -> query(null, null, null, null)).doesNotThrowAnyException();
    }

    @Test
    void rejectsAVintageOutsideTheCatalogRange() {
        assertRejected(() -> query(1799, null, null, null), "vintage");
        assertRejected(() -> query(2101, null, null, null), "vintage");
    }

    @Test
    void rejectsNegativePricesAndAnInvertedPriceRange() {
        assertRejected(() -> query(null, "-1", null, null), "price");
        assertRejected(() -> query(null, null, "-0.01", null), "price");
        assertRejected(() -> query(null, "50", "10", null), "price");
    }

    @Test
    void rejectsAMinimumRatingOutsideZeroToFive() {
        assertRejected(() -> query(null, null, null, "-0.5"), "rating");
        assertRejected(() -> query(null, null, null, "5.01"), "rating");
    }

    @Test
    void acceptsTypeAndActiveOrdersOnlyForTheStaffList() {
        for (String option : new String[] {"type", "active"}) {
            assertThatThrownBy(() -> new SearchWinesQuery(null, null, null, null, null, null,
                    null, null, null, null, null, option, "asc", false, 0, 20))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .extracting("code").isEqualTo("INVALID_SEARCH_OPTION");
            assertThat(new SearchWinesQuery(null, null, null, null, null, null,
                    null, null, null, null, null, option, "desc", true, 0, 20).sortBy()).isEqualTo(option);
        }
    }

    @Test
    void keepsRejectingAnUnsupportedSortOption() {
        assertThatThrownBy(() -> new SearchWinesQuery(null, null, null, null, null, null,
                null, null, null, null, null, "popularity", null, false, 0, 20))
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code").isEqualTo("INVALID_SEARCH_OPTION");
    }

    private static void assertRejected(Runnable creation, String field) {
        assertThatThrownBy(creation::run)
                .isInstanceOf(BusinessRuleViolationException.class)
                .satisfies(error -> {
                    assertThat(((BusinessRuleViolationException) error).getCode())
                            .isEqualTo("INVALID_SEARCH_RANGE");
                    assertThat(error.getMessage()).containsIgnoringCase(field);
                });
    }

    private static SearchWinesQuery query(Integer vintage, String minPrice, String maxPrice, String minRating) {
        return new SearchWinesQuery(null, null, null, null, null, null, vintage,
                decimal(minPrice), decimal(maxPrice), decimal(minRating), null, null, null, false, 0, 20);
    }

    private static BigDecimal decimal(String value) {
        return Objects.isNull(value) ? null : new BigDecimal(value);
    }
}
