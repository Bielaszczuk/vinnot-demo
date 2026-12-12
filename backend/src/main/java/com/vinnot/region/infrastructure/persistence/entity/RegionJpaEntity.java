package com.vinnot.region.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "regions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"name", "country_id"})
})
public class RegionJpaEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 150)
    private String name;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "country_id", nullable = false)
    private CountryJpaEntity country;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Average vineyard altitude in meters; null when the region has no reliable average. */
    @Column(name = "average_altitude_m")
    private Integer averageAltitudeMeters;

    /** Lowest vineyard altitude in meters (#567); null until a reviewed research seed sets it. */
    @Column(name = "altitude_min_m")
    private Integer altitudeMinMeters;

    /** Highest vineyard altitude in meters (#567). */
    @Column(name = "altitude_max_m")
    private Integer altitudeMaxMeters;

    /** Typical vineyard altitude in meters (#567). */
    @Column(name = "altitude_typical_m")
    private Integer altitudeTypicalMeters;
}
