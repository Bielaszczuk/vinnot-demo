package com.vinnot.wine.infrastructure.persistence.jpa;

import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import com.vinnot.wine.infrastructure.persistence.entity.WineCatalogSuggestionJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WineCatalogSuggestionJpaRepository extends JpaRepository<WineCatalogSuggestionJpaEntity, UUID> {

    /** Reads a suggestion with its wine and winery names; the country is the wine's, else the winery's. */
    String VIEW_SELECT = """
            SELECT s AS suggestion, w.name AS wineName, wy.name AS wineryName,
                   COALESCE(wc.id, wyc.id) AS countryId
            FROM WineCatalogSuggestionJpaEntity s
            JOIN WineJpaEntity w ON w.id = s.wineId
            LEFT JOIN w.countryEntity wc
            LEFT JOIN WineryJpaEntity wy ON wy.id = w.wineryId
            LEFT JOIN wy.countryEntity wyc
            """;

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT suggestion FROM WineCatalogSuggestionJpaEntity suggestion WHERE suggestion.id = :id")
    Optional<WineCatalogSuggestionJpaEntity> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Inserts a pending suggestion; the partial unique index keeps one pending suggestion per wine and field.
     * {@code composition} and {@code sources} are JSON arrays.
     */
    @Modifying
    @Query(value = """
            INSERT INTO wine_catalog_suggestions (id, wine_id, field, proposed_value, proposed_composition,
                                                  proposed_altitude_min_m, proposed_altitude_max_m, sources,
                                                  confidence, status, created_at)
            VALUES (:id, :wineId, :field, :proposedValue, CAST(:composition AS jsonb),
                    CAST(:altitudeMin AS integer), CAST(:altitudeMax AS integer), CAST(:sources AS jsonb),
                    :confidence, 'PENDING', :createdAt)
            ON CONFLICT (wine_id, field) WHERE status = 'PENDING' DO NOTHING
            """, nativeQuery = true)
    int insertPendingIfAbsent(@Param("id") UUID id, @Param("wineId") UUID wineId, @Param("field") String field,
                              @Param("proposedValue") String proposedValue,
                              @Param("composition") String composition,
                              @Param("altitudeMin") Integer altitudeMin, @Param("altitudeMax") Integer altitudeMax,
                              @Param("sources") String sources, @Param("confidence") String confidence,
                              @Param("createdAt") Instant createdAt);

    List<WineCatalogSuggestionJpaEntity> findByWineIdAndStatusIn(UUID wineId,
                                                                 Collection<WineCatalogSuggestionStatus> statuses);

    @Query(value = VIEW_SELECT + " WHERE s.status = :status ORDER BY s.createdAt, s.id",
            countQuery = "SELECT count(s) FROM WineCatalogSuggestionJpaEntity s WHERE s.status = :status")
    Page<SuggestionRow> findViewsByStatus(@Param("status") WineCatalogSuggestionStatus status, Pageable pageable);

    @Query(VIEW_SELECT + " WHERE s.id = :id")
    Optional<SuggestionRow> findView(@Param("id") UUID id);

    /** Read-model row: the stored suggestion with the names reviewers need. */
    interface SuggestionRow {
        WineCatalogSuggestionJpaEntity getSuggestion();

        String getWineName();

        String getWineryName();

        UUID getCountryId();
    }
}
