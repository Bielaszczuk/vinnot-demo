package com.vinnot.region.domain.model;

import com.vinnot.shared.domain.valueobject.AltitudeRange;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Region {

    /** Highest average vineyard altitude a region may record, in meters. */
    public static final int MAX_ALTITUDE_METERS = 6000;

    private final UUID id;
    private final String name;
    private final UUID countryId;
    private final String countryCode;
    private final String countryName;
    private final Instant createdAt;
    private final Integer averageAltitudeMeters;
    private final AltitudeRange altitudeRange;

    /**
     * Constructs a Region.
     *
     * @param id          the ID
     * @param name        the region name
     * @param countryId   the country ID
     * @param countryCode the country code
     * @param countryName the country name
     * @param createdAt   the creation timestamp
     */
    public Region(UUID id, String name, UUID countryId, String countryCode,
                  String countryName, Instant createdAt) {
        this(id, name, countryId, countryCode, countryName, createdAt, null);
    }

    /**
     * Constructs a Region with its average vineyard altitude.
     *
     * @param averageAltitudeMeters the average vineyard altitude in meters, or null when unknown
     */
    public Region(UUID id, String name, UUID countryId, String countryCode,
                  String countryName, Instant createdAt, Integer averageAltitudeMeters) {
        this(id, name, countryId, countryCode, countryName, createdAt, averageAltitudeMeters, null);
    }

    /**
     * Constructs a Region with its average vineyard altitude and its vineyard altitude range (#567).
     *
     * @param altitudeRange the lowest, highest and typical vineyard altitude, or null when unknown
     */
    public Region(UUID id, String name, UUID countryId, String countryCode, String countryName, Instant createdAt,
                  Integer averageAltitudeMeters, AltitudeRange altitudeRange) {
        if (Objects.nonNull(averageAltitudeMeters) && (averageAltitudeMeters < 0 || averageAltitudeMeters > MAX_ALTITUDE_METERS)) {
            throw new IllegalArgumentException("Average altitude must be between 0 and " + MAX_ALTITUDE_METERS + " m");
        }
        this.averageAltitudeMeters = averageAltitudeMeters;
        this.altitudeRange = altitudeRange;
        this.id = id;
        this.name = name;
        this.countryId = countryId;
        this.countryCode = countryCode;
        this.countryName = countryName;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public UUID getCountryId() {
        return countryId;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getCountryName() {
        return countryName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Average vineyard altitude in meters, a regional reference; null when unknown. */
    public Integer getAverageAltitudeMeters() {
        return averageAltitudeMeters;
    }

    /** Lowest, highest and typical vineyard altitude of the region (#567); null when unknown. */
    public AltitudeRange getAltitudeRange() {
        return altitudeRange;
    }
}

