package com.vinnot.wineroute.application.query.response;

import com.vinnot.wineroute.domain.model.RouteStop;
import com.vinnot.wineroute.domain.model.WineRoute;
import com.vinnot.wineroute.domain.valueobject.RouteStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Routes answer {@code "active"} for the stored {@code PUBLISHED} status (#556, S52): clients read it as
 * "published", and the write side accepts both {@code active} and {@code published}.
 */
class WineRouteSummaryResponseTest {

    @Test
    void activeIsThePublicNameOfThePublishedStatus() {
        assertThat(WineRouteSummaryResponse.mapStatus(RouteStatus.PUBLISHED)).isEqualTo("active");
        assertThat(WineRouteSummaryResponse.mapStatus(RouteStatus.DRAFT)).isEqualTo("draft");
        assertThat(WineRouteSummaryResponse.mapStatus(RouteStatus.ARCHIVED)).isEqualTo("archived");
    }

    @Test
    void aPublishedRouteIsListedAsActive() {
        WineRoute route = WineRoute.create("Ruta", UUID.randomUUID());
        route.replaceStops(List.of(RouteStop.create("Bodega", null, "WINERY", null,
                new BigDecimal("-32.9"), new BigDecimal("-68.8"), 1, null)));
        route.publish();

        assertThat(WineRouteSummaryResponse.fromDomain(route).status()).isEqualTo("active");
    }
}
