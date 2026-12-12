package com.vinnot.cellar.application.query.handler;

import com.vinnot.cellar.application.port.out.CellarStatsQueryPort;
import com.vinnot.cellar.application.query.model.GetCellarStatsQuery;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GetCellarStatsQueryHandlerTest {

    private final CellarStatsQueryPort cellarStats = mock(CellarStatsQueryPort.class);
    private final GetCellarStatsQueryHandler handler = new GetCellarStatsQueryHandler(cellarStats);

    @Test
    void answersTheAggregatedCellarFigures() {
        UUID userId = UUID.randomUUID();
        when(cellarStats.summarize(userId)).thenReturn(new CellarStatsQueryPort.CellarStats(
                3, 2, 3.25, 2, 2, Map.of("RED", 2, "WHITE", 1)));

        var stats = handler.execute(new GetCellarStatsQuery(userId));

        assertThat(stats.totalWines()).isEqualTo(3);
        assertThat(stats.ratedWines()).isEqualTo(2);
        assertThat(stats.averageRating()).isEqualTo(3.25);
        assertThat(stats.uniqueWineries()).isEqualTo(2);
        assertThat(stats.uniqueRegions()).isEqualTo(2);
        assertThat(stats.byType()).containsExactlyInAnyOrderEntriesOf(Map.of("RED", 2, "WHITE", 1));
    }
}
