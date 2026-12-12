package com.vinnot.wine.domain.valueobject;

import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VineyardAltitudeTest {

    @Test
    void describesARangeOrASingleAltitude() {
        assertThat(VineyardAltitude.of(900, 1700).describe()).isEqualTo("between 900 and 1700 m");
        assertThat(VineyardAltitude.of(1200, 1200).describe()).isEqualTo("about 1200 m");
        assertThat(VineyardAltitude.of(0, 6000).minMeters()).isZero();
        assertThat(VineyardAltitude.of(0, 6000).maxMeters()).isEqualTo(6000);
        assertThat(VineyardAltitude.of(900, 1700)).isEqualTo(VineyardAltitude.of(900, 1700))
                .hasSameHashCodeAs(VineyardAltitude.of(900, 1700));
    }

    @Test
    void anAbsentPairIsNoAltitude() {
        assertThat(VineyardAltitude.ofNullable(null, null)).isNull();
        assertThat(VineyardAltitude.ofNullable(800, 900)).isEqualTo(VineyardAltitude.of(800, 900));
    }

    @Test
    void rejectsIncompleteOrImpossibleAltitudes() {
        assertInvalid(null, 900);
        assertInvalid(900, null);
        assertInvalid(-1, 900);
        assertInvalid(900, 6001);
        assertInvalid(1700, 900);
        assertThatThrownBy(() -> VineyardAltitude.ofNullable(900, null)).isInstanceOf(DomainException.class);
    }

    private static void assertInvalid(Integer min, Integer max) {
        assertThatThrownBy(() -> VineyardAltitude.of(min, max))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo(VineyardAltitude.INVALID);
    }
}
