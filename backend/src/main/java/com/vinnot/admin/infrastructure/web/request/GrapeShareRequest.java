package com.vinnot.admin.infrastructure.web.request;

import com.vinnot.wine.domain.valueobject.GrapeComposition;

import java.util.List;
import java.util.Objects;

/**
 * One grape and its share in percent (null when unknown) in an admin wine request (#568). Shares are validated by the
 * wine's grape composition, which answers 400 INVALID_GRAPE_COMPOSITION.
 */
public record GrapeShareRequest(String grape, Integer percent) {

    /** The shares of a request, or null when the request has none. */
    public static List<GrapeComposition.Share> toShares(List<GrapeShareRequest> requests) {
        return Objects.isNull(requests) ? null : requests.stream()
                .map(request -> Objects.isNull(request) ? null : new GrapeComposition.Share(request.grape(),
                        request.percent()))
                .toList();
    }
}
