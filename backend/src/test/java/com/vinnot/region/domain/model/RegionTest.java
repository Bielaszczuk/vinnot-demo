package com.vinnot.region.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegionTest {

    @Test
    void keepsAnAverageAltitudeWithinTheRecordedRangeOrNone() {
        Instant created = Instant.parse("2026-11-17T21:00:00Z");
        Region uco = new Region(UUID.randomUUID(), "Valle de Uco", UUID.randomUUID(), "ar", "Argentina", created, 1150);
        Region pseudo = new Region(UUID.randomUUID(), "Wine of Argentina", UUID.randomUUID(), "ar", "Argentina", created);

        assertThat(uco.getAverageAltitudeMeters()).isEqualTo(1150);
        assertThat(uco.getCreatedAt()).isEqualTo(created);
        assertThat(pseudo.getAverageAltitudeMeters()).isNull();
        assertThatThrownBy(() -> new Region(UUID.randomUUID(), "Bajo", UUID.randomUUID(), "ar", "Argentina", created, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Region(UUID.randomUUID(), "Alto", UUID.randomUUID(), "ar", "Argentina", created,
                Region.MAX_ALTITUDE_METERS + 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
