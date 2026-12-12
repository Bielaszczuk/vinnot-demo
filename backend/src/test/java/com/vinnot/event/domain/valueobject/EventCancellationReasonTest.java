package com.vinnot.event.domain.valueobject;

import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventCancellationReasonTest {
    @Test
    void aCodeNamesItsReasonIgnoringCaseAndSurroundingSpaces() {
        assertThat(EventCancellationReason.fromCode("WEATHER")).isEqualTo(EventCancellationReason.WEATHER);
        assertThat(EventCancellationReason.fromCode(" health_and_safety ")).isEqualTo(EventCancellationReason.HEALTH_AND_SAFETY);
        assertThat(EventCancellationReason.isAccepted("other")).isTrue();
    }

    @Test
    void aMissingCodeIsNoChoiceSoTheDefaultApplies() {
        assertThat(EventCancellationReason.fromCode(null)).isNull();
        assertThat(EventCancellationReason.fromCode("  ")).isNull();
        assertThat(EventCancellationReason.isAccepted(null)).isTrue();
        assertThat(new EventCancellation(EventCancellationReason.fromCode(null), null).reason())
                .isEqualTo(EventCancellationReason.UNFORESEEN_CIRCUMSTANCES);
    }

    @Test
    void anUnknownCodeIsRejectedListingTheAcceptedOnes() {
        assertThat(EventCancellationReason.isAccepted("STORM")).isFalse();
        assertThatThrownBy(() -> EventCancellationReason.fromCode("STORM"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(EventCancellationReason.CODES)
                .extracting("code").isEqualTo("INVALID_CANCELLATION_REASON");
        assertThat(EventCancellationReason.CODES.split(", ")).hasSize(EventCancellationReason.values().length);
    }
}
