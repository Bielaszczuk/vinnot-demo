package com.vinnot.wine.infrastructure.persistence.entity;

import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "wine_catalog_suggestions")
@Getter
@Setter
@NoArgsConstructor
public class WineCatalogSuggestionJpaEntity {

    @Id
    private UUID id;

    @Column(name = "wine_id", nullable = false)
    private UUID wineId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WineCatalogSuggestionField field;

    @Column(name = "proposed_value", nullable = false, length = 300)
    private String proposedValue;

    /** GRAPES only (#568): [{"grape": name, "percent": share or null}], highest share first. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "proposed_composition")
    private List<Map<String, Object>> proposedComposition;

    /** ALTITUDE only (#568): the proposed range of the wine's own vineyards, in meters. */
    @Column(name = "proposed_altitude_min_m")
    private Integer proposedAltitudeMinMeters;

    @Column(name = "proposed_altitude_max_m")
    private Integer proposedAltitudeMaxMeters;

    /** The verified pages (#568): [{"url": https address, "title": page title or null}]. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<Map<String, Object>> sources = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private WineCatalogSuggestionConfidence confidence;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WineCatalogSuggestionStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;
}
