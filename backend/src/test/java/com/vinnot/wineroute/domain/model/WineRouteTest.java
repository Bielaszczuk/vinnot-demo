package com.vinnot.wineroute.domain.model;

import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.wineroute.domain.valueobject.RouteStatus;
import com.vinnot.shared.domain.exception.BusinessRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import java.util.List;
import java.util.UUID;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WineRouteTest {

    @Test
    void requiresStopsToPublishAndMaintainsContiguousStopOrder() {
        WineRoute route = WineRoute.create("Ruta de Mendoza", UUID.randomUUID());

        assertThatThrownBy(route::publish)
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("CANNOT_PUBLISH");

        RouteStop second = located("Second", 20);
        RouteStop first = located("First", 10);
        route.replaceStops(List.of(second, first));
        route.reorderStops();
        route.publish();

        assertThat(route.getStops())
                .extracting(RouteStop::getName)
                .containsExactly("First", "Second");
        assertThat(route.getStops())
                .extracting(RouteStop::getStopOrder)
                .containsExactly(1, 2);
        assertThat(route.getStatus()).isEqualTo(RouteStatus.PUBLISHED);
    }

    @Test
    void copiesRecommendedTypesAndSupportsLifecycleChanges() {
        WineRoute route = WineRoute.create("Patagonia", UUID.randomUUID());
        List<String> types = new ArrayList<>(List.of("RED"));

        route.updateRecommendedWineTypes(types);
        types.add("WHITE");
        route.archive();

        assertThat(route.getRecommendedWineTypes()).containsExactly("RED");
        assertThat(route.getStatus()).isEqualTo(RouteStatus.ARCHIVED);

        route.setToDraft();
        assertThat(route.getStatus()).isEqualTo(RouteStatus.DRAFT);
    }

    @Test
    void publishingRequiresEveryStopToHaveCoordinates() {
        WineRoute route = WineRoute.create("Ruta sin GPS", UUID.randomUUID());
        route.replaceStops(List.of(located("Bodega", 1), RouteStop.create("Sin GPS", 2)));

        assertThatThrownBy(route::publish)
                .isInstanceOf(BusinessRuleViolationException.class)
                .extracting("code")
                .isEqualTo("ROUTE_STOP_COORDINATES_REQUIRED");
        assertThat(route.getStatus()).isEqualTo(RouteStatus.DRAFT);
    }

    private static RouteStop located(String name, int order) {
        return RouteStop.create(name, null, "WINERY", null,
                new BigDecimal("-32.9"), new BigDecimal("-68.8"), order, null);
    }
}
