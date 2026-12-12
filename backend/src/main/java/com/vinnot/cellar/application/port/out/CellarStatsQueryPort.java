package com.vinnot.cellar.application.port.out;

import java.util.Map;
import java.util.UUID;

/**
 * Aggregated figures of a person's cellar, computed where the data lives instead of loading every entry and wine.
 */
public interface CellarStatsQueryPort {

    /**
     * Summarizes a person's cellar.
     *
     * @param userId the cellar owner
     * @return the cellar figures; zeros and an empty type map for an empty cellar
     */
    CellarStats summarize(UUID userId);

    /**
     * @param totalWines     cellar entries
     * @param ratedWines     entries with a personal rating
     * @param averageRating  average personal rating of the rated entries, 0 without any
     * @param uniqueWineries distinct non-blank winery names of the cellar's wines
     * @param uniqueRegions  distinct non-blank region names of those wineries
     * @param byType         cellar wines per wine type
     */
    record CellarStats(
            int totalWines,
            int ratedWines,
            double averageRating,
            int uniqueWineries,
            int uniqueRegions,
            Map<String, Integer> byType
    ) {
    }
}
