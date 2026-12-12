package com.vinnot.shared.domain.valueobject;

import java.util.Objects;

/**
 * The vineyard altitude range of a wine region in meters (#567): lowest, highest and, when known, typical altitude.
 * Regions, and the wines and wineries that sit in them, carry it as a regional reference.
 */
public record AltitudeRange(int minMeters, int maxMeters, Integer typicalMeters) {

    public static final int MAX_METERS = 6000;

    public AltitudeRange {
        if (minMeters < 0 || maxMeters > MAX_METERS || minMeters > maxMeters
                || (Objects.nonNull(typicalMeters) && (typicalMeters < minMeters || typicalMeters > maxMeters))) {
            throw new IllegalArgumentException("An altitude range goes from 0 to " + MAX_METERS
                    + " m, lowest first, with its typical altitude inside it");
        }
    }

    /** The range, or null when its lowest or highest altitude is unknown. */
    public static AltitudeRange ofNullable(Integer minMeters, Integer maxMeters, Integer typicalMeters) {
        return Objects.isNull(minMeters) || Objects.isNull(maxMeters) ? null
                : new AltitudeRange(minMeters, maxMeters, typicalMeters);
    }

    /** "vineyards between 900 and 1700 m, typically 1100 m". */
    public String describe() {
        return "vineyards between " + minMeters + " and " + maxMeters + " m"
                + (Objects.nonNull(typicalMeters) ? ", typically " + typicalMeters + " m" : "");
    }
}
