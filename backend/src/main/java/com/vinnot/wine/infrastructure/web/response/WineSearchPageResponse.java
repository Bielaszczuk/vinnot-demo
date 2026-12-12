package com.vinnot.wine.infrastructure.web.response;

import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.shared.infrastructure.web.dto.PageResponseWrapper;

import java.util.List;

/**
 * A catalog search page: the shared pagination contract plus {@code totalExact}. Search totals are counted only
 * up to the page that was read, so {@code totalItems} is exact only when {@code totalExact} is true; otherwise it is
 * a lower bound (or the capped public window) that clients must present as "more than".
 *
 * @param <T> the page element type
 */
public record WineSearchPageResponse<T>(
        List<T> items,
        List<T> content,
        int pageNumber,
        int pageSize,
        long totalItems,
        int totalPages,
        boolean first,
        boolean last,
        boolean hasNext,
        boolean hasPrevious,
        boolean empty,
        boolean totalExact
) {

    /**
     * Builds the response from the public page and the exactness of its total.
     *
     * @param page       the page exposed by the public catalog
     * @param totalExact whether {@code page.totalElements()} is the exact number of matching wines
     * @param <T>        the page element type
     * @return the search page response
     */
    public static <T> WineSearchPageResponse<T> of(PageResult<T> page, boolean totalExact) {
        PageResponseWrapper<T> wrapper = PageResponseWrapper.from(page);
        return new WineSearchPageResponse<>(
                wrapper.items(),
                wrapper.content(),
                wrapper.pageNumber(),
                wrapper.pageSize(),
                wrapper.totalItems(),
                wrapper.totalPages(),
                wrapper.first(),
                wrapper.last(),
                wrapper.hasNext(),
                wrapper.hasPrevious(),
                wrapper.empty(),
                totalExact);
    }
}
