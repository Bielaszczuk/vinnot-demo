package com.vinnot.cellar.application.query.handler;

import com.vinnot.cellar.application.port.in.GetCellarStatsUseCase;
import com.vinnot.cellar.application.port.out.CellarStatsQueryPort;
import com.vinnot.cellar.application.query.model.GetCellarStatsQuery;
import com.vinnot.cellar.application.query.response.CellarStatsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cellar figures of a person. The figures are aggregated by {@link CellarStatsQueryPort}, so the handler no longer
 * loads every cellar entry and every wine of a large cellar.
 */
@Service
@RequiredArgsConstructor
public class GetCellarStatsQueryHandler implements GetCellarStatsUseCase {

    private final CellarStatsQueryPort cellarStats;

    @Override
    @Transactional(readOnly = true)
    public CellarStatsResponse execute(GetCellarStatsQuery query) {
        CellarStatsQueryPort.CellarStats stats = cellarStats.summarize(query.userId());
        return new CellarStatsResponse(
                stats.totalWines(),
                stats.ratedWines(),
                stats.averageRating(),
                stats.uniqueWineries(),
                stats.uniqueRegions(),
                stats.byType()
        );
    }
}
