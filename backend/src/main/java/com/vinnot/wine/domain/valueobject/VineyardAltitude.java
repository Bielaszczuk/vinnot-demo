package com.vinnot.wine.domain.valueobject;

import com.vinnot.shared.domain.base.ValueObject;
import com.vinnot.shared.domain.exception.DomainException;

import java.util.Objects;

/**
 * The altitude range of a wine's own vineyards, in meters above sea level (#568). A single altitude is a range whose
 * lowest and highest values are equal.
 */
public final class VineyardAltitude extends ValueObject {

    public static final String INVALID = "INVALID_VINEYARD_ALTITUDE";
    public static final int MAX_METERS = 6000;

    private final int minMeters;
    private final int maxMeters;

    private VineyardAltitude(int minMeters, int maxMeters) {
        this.minMeters = minMeters;
        this.maxMeters = maxMeters;
    }

    /** A validated range: both ends from 0 to {@value #MAX_METERS} m and the lowest not above the highest. */
    public static VineyardAltitude of(Integer minMeters, Integer maxMeters) {
        if (Objects.isNull(minMeters) || Objects.isNull(maxMeters)) {
            throw new DomainException(INVALID, "A vineyard altitude needs its lowest and highest value");
        }
        if (minMeters < 0 || maxMeters > MAX_METERS || minMeters > maxMeters) {
            throw new DomainException(INVALID,
                    "A vineyard altitude goes from 0 to " + MAX_METERS + " m, lowest value first");
        }
        return new VineyardAltitude(minMeters, maxMeters);
    }

    /** No altitude when both ends are absent; otherwise {@link #of(Integer, Integer)}. */
    public static VineyardAltitude ofNullable(Integer minMeters, Integer maxMeters) {
        return Objects.isNull(minMeters) && Objects.isNull(maxMeters) ? null : of(minMeters, maxMeters);
    }

    public int minMeters() {
        return minMeters;
    }

    public int maxMeters() {
        return maxMeters;
    }

    /** "between 900 and 1700 m", or "about 1200 m" for a single altitude. */
    public String describe() {
        return minMeters == maxMeters ? "about " + minMeters + " m"
                : "between " + minMeters + " and " + maxMeters + " m";
    }

    @Override
    protected Object[] getEqualityComponents() {
        return new Object[]{minMeters, maxMeters};
    }
}
