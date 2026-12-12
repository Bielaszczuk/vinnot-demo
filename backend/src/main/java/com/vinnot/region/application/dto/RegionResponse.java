package com.vinnot.region.application.dto;

import com.vinnot.region.domain.model.Region;
import com.vinnot.shared.domain.valueobject.AltitudeRange;

import java.util.Objects;
import java.util.UUID;

/**
 * Response DTO for region data.
 *
 * @param id          the region ID
 * @param name        the region name
 * @param countryId   the country ID
 * @param countryCode the country code
 * @param countryName the country name
 * @param averageAltitudeMeters the average vineyard altitude in meters, or null when unknown
 * @param altitudeMinMeters     the lowest vineyard altitude in meters, or null when unknown (#567)
 * @param altitudeMaxMeters     the highest vineyard altitude in meters, or null when unknown
 * @param altitudeTypicalMeters the typical vineyard altitude in meters, or null when unknown
 */
public record RegionResponse(UUID id, String name, UUID countryId, String countryCode,
                             String countryName, Integer averageAltitudeMeters, Integer altitudeMinMeters,
                             Integer altitudeMaxMeters, Integer altitudeTypicalMeters) {

    /**
     * Creates a RegionResponse from a domain model.
     *
     * @param region the domain model
     * @return the response DTO
     */
    public static RegionResponse fromDomain(Region region) {
        AltitudeRange range = region.getAltitudeRange();
        return new RegionResponse(
                region.getId(),
                region.getName(),
                region.getCountryId(),
                region.getCountryCode(),
                region.getCountryName(),
                region.getAverageAltitudeMeters(),
                Objects.nonNull(range) ? range.minMeters() : null,
                Objects.nonNull(range) ? range.maxMeters() : null,
                Objects.nonNull(range) ? range.typicalMeters() : null
        );
    }
}

