package com.vinnot.shared.domain.valueobject;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AltitudeRangeTest {

    @Test
    void describesTheRangeWithItsTypicalAltitudeWhenKnown() {
        assertThat(new AltitudeRange(900, 1700, 1100).describe())
                .isEqualTo("vineyards between 900 and 1700 m, typically 1100 m");
        assertThat(new AltitudeRange(1683, 2000, null).describe()).isEqualTo("vineyards between 1683 and 2000 m");
    }

    @Test
    void isAbsentWithoutBothEnds() {
        assertThat(AltitudeRange.ofNullable(null, 1700, 1100)).isNull();
        assertThat(AltitudeRange.ofNullable(900, null, null)).isNull();
        assertThat(AltitudeRange.ofNullable(900, 1700, null)).isEqualTo(new AltitudeRange(900, 1700, null));
    }

    @Test
    void refusesImpossibleRanges() {
        assertThatThrownBy(() -> new AltitudeRange(-1, 100, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AltitudeRange(100, 6001, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AltitudeRange(1700, 900, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AltitudeRange(900, 1700, 2000)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AltitudeRange(900, 1700, 800)).isInstanceOf(IllegalArgumentException.class);
    }
}
