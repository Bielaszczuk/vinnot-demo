package com.vinnot.cellar.infrastructure.persistence.adapter;

import com.vinnot.cellar.application.port.out.CellarStatsQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Read model for the cellar figures: aggregates over the person's cellar rows joined to their wines, wineries and
 * regions, so a large cellar is summarized by the database instead of being loaded with every wine.
 */
@Component
@RequiredArgsConstructor
public class JdbcCellarStatsAdapter implements CellarStatsQueryPort {

    private static final String TOTALS = """
            SELECT COUNT(*) AS total_wines,
                   COUNT(cellar.rating_decimal) AS rated_wines,
                   COALESCE(AVG(cellar.rating_decimal), 0) AS average_rating,
                   COUNT(DISTINCT CASE WHEN btrim(winery.name) <> '' THEN winery.name END) AS unique_wineries,
                   COUNT(DISTINCT CASE WHEN btrim(region.name) <> '' THEN region.name END) AS unique_regions
            FROM cellar_wines cellar
            LEFT JOIN wines wine ON wine.id = cellar.wine_id
            LEFT JOIN wineries winery ON winery.id = wine.winery_id
            LEFT JOIN regions region ON region.id = winery.region_id
            WHERE cellar.user_id = ?
            """;

    private static final String BY_TYPE = """
            SELECT COALESCE(wine.wine_type, 'UNKNOWN') AS wine_type, COUNT(*) AS wines
            FROM cellar_wines cellar
            JOIN wines wine ON wine.id = cellar.wine_id
            WHERE cellar.user_id = ?
            GROUP BY COALESCE(wine.wine_type, 'UNKNOWN')
            ORDER BY 1
            """;

    private final JdbcTemplate jdbc;

    @Override
    public CellarStats summarize(UUID userId) {
        Map<String, Integer> byType = new LinkedHashMap<>();
        jdbc.query(BY_TYPE, row -> {
            byType.put(row.getString("wine_type"), row.getInt("wines"));
        }, userId);
        return jdbc.queryForObject(TOTALS, (row, rowNumber) -> new CellarStats(
                row.getInt("total_wines"),
                row.getInt("rated_wines"),
                row.getBigDecimal("average_rating").doubleValue(),
                row.getInt("unique_wineries"),
                row.getInt("unique_regions"),
                byType), userId);
    }
}
