package com.vinnot.shared.infrastructure.persistence;

import com.vinnot.shared.domain.valueobject.PageQuery;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

class PageMapperTest {

    @Test
    void breaksTiesOfTheRequestedSortById() {
        Pageable pageable = PageMapper.toPageable(
                PageQuery.of(2, 20, "ratingAverage", PageQuery.SortDirection.DESC));

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("ratingAverage"), Sort.Order.asc("id"));
    }

    @Test
    void ordersUnsortedPagesById() {
        Pageable pageable = PageMapper.toPageable(PageQuery.of(0, 10));

        assertThat(pageable.getSort()).containsExactly(Sort.Order.asc("id"));
    }

    @Test
    void keepsTheRequestedDirectionWhenSortingById() {
        Pageable pageable = PageMapper.toPageable(
                PageQuery.of(0, 10, "id", PageQuery.SortDirection.DESC));

        assertThat(pageable.getSort()).containsExactly(Sort.Order.desc("id"));
    }

    @Test
    void defaultsToAscendingWhenTheDirectionIsMissing() {
        Pageable pageable = PageMapper.toPageable(PageQuery.of(0, 10, "name", null));

        assertThat(pageable.getSort()).containsExactly(Sort.Order.asc("name"), Sort.Order.asc("id"));
    }

    @Test
    void ordersBySeveralFieldsInTheRequestedDirectionThenById() {
        Pageable pageable = PageMapper.toPageable(
                PageQuery.of(0, 10, "locked, active", PageQuery.SortDirection.DESC));

        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("locked"), Sort.Order.desc("active"), Sort.Order.asc("id"));
    }

    @Test
    void putsMissingValuesLastWhenAsked() {
        Pageable pageable = PageMapper.toPageable(
                PageQuery.sorted(0, 10, "lastLoginAt", PageQuery.SortDirection.DESC, true));

        assertThat(pageable.getSort()).containsExactly(
                Sort.Order.desc("lastLoginAt").nullsLast(), Sort.Order.asc("id"));
    }
}
