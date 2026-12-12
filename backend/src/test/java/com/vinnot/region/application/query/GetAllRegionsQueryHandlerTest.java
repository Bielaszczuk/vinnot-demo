package com.vinnot.region.application.query;

import com.vinnot.region.domain.model.Region;
import com.vinnot.region.domain.repository.RegionRepository;
import com.vinnot.shared.domain.valueobject.AltitudeRange;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GetAllRegionsQueryHandlerTest {

    @Test
    void mapsAndSortsRegionsCaseInsensitively() {
        RegionRepository repository = mock(RegionRepository.class);
        UUID countryId = UUID.randomUUID();
        when(repository.findAll()).thenReturn(List.of(
                region("Salta", countryId), region("mendoza", countryId)));

        var result = new GetAllRegionsQueryHandler(repository)
                .getAllRegions();

        assertThat(result).extracting("name")
                .containsExactly("mendoza", "Salta");
    }

    @Test
    void exposesTheAverageVineyardAltitudeAndKeepsItNullWhenUnknown() {
        RegionRepository repository = mock(RegionRepository.class);
        UUID countryId = UUID.randomUUID();
        when(repository.findAll()).thenReturn(List.of(
                new Region(UUID.randomUUID(), "Valle de Uco", countryId, "ar", "Argentina", Instant.now(), 1150),
                region("Wine of Argentina", countryId)));

        var result = new GetAllRegionsQueryHandler(repository).getAllRegions();

        assertThat(result).extracting("name", "averageAltitudeMeters")
                .containsExactly(tuple("Valle de Uco", 1150), tuple("Wine of Argentina", null));
    }

    /** #567 S5: the vineyard altitude range sits next to the V106 average, each part null when unknown. */
    @Test
    void exposesTheVineyardAltitudeRangeNextToTheAverage() {
        RegionRepository repository = mock(RegionRepository.class);
        UUID countryId = UUID.randomUUID();
        when(repository.findAll()).thenReturn(List.of(
                new Region(UUID.randomUUID(), "Valle de Uco", countryId, "ar", "Argentina", Instant.now(), 1150,
                        new AltitudeRange(900, 1700, 1100)),
                new Region(UUID.randomUUID(), "Valle de Cafayate", countryId, "ar", "Argentina", Instant.now(), null,
                        new AltitudeRange(1683, 2000, null)),
                region("Wine of Argentina", countryId)));

        var result = new GetAllRegionsQueryHandler(repository).getAllRegions();

        assertThat(result).extracting("name", "averageAltitudeMeters", "altitudeMinMeters", "altitudeMaxMeters",
                "altitudeTypicalMeters").containsExactly(
                tuple("Valle de Cafayate", null, 1683, 2000, null),
                tuple("Valle de Uco", 1150, 900, 1700, 1100),
                tuple("Wine of Argentina", null, null, null, null));
    }

    private Region region(String name, UUID countryId) {
        return new Region(UUID.randomUUID(), name, countryId,
                "ar", "Argentina", Instant.now());
    }
}
