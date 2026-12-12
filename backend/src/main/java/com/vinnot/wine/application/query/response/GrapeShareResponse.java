package com.vinnot.wine.application.query.response;

import com.vinnot.wine.domain.valueobject.GrapeComposition;

import java.util.List;
import java.util.Objects;

/** One grape and its share in percent, or a null share when unknown (#568). */
public record GrapeShareResponse(String grape, Integer percent) {

    /** The shares of a composition, highest first, or null when there is none. */
    public static List<GrapeShareResponse> from(GrapeComposition composition) {
        return Objects.isNull(composition) ? null : composition.shares().stream()
                .map(share -> new GrapeShareResponse(share.grape(), share.percent())).toList();
    }
}
