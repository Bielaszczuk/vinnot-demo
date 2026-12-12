package com.vinnot.event.domain.valueobject;

import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventRegistrationNoteCodeTest {
    @Test
    void eachPresetExplainsTheActionsItIsOfferedFor() {
        assertThat(Arrays.stream(EventRegistrationNoteCode.values()).filter(EventRegistrationNoteCode::explainsRejection))
                .containsExactly(EventRegistrationNoteCode.EVENT_FULL, EventRegistrationNoteCode.REQUIREMENTS_NOT_MET,
                        EventRegistrationNoteCode.DUPLICATE_REGISTRATION);
        assertThat(Arrays.stream(EventRegistrationNoteCode.values()).filter(EventRegistrationNoteCode::explainsWaitlist))
                .containsExactly(EventRegistrationNoteCode.EVENT_FULL, EventRegistrationNoteCode.CONFIRMING_AVAILABILITY,
                        EventRegistrationNoteCode.GROUP_EXCEEDS_CAPACITY);
    }

    @Test
    void aSentCodeIsReadIgnoringCaseAndAMissingOneIsNoReason() {
        assertThat(EventRegistrationNoteCode.fromCode(" event_full ")).isEqualTo(EventRegistrationNoteCode.EVENT_FULL);
        assertThat(EventRegistrationNoteCode.fromCode(null)).isNull();
        assertThat(EventRegistrationNoteCode.fromCode(" ")).isNull();
    }

    @Test
    void anUnknownCodeIsRejectedListingTheAcceptedOnes() {
        assertThatThrownBy(() -> EventRegistrationNoteCode.fromCode("No spots are left"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(EventRegistrationNoteCode.CODES)
                .extracting("code").isEqualTo("INVALID_ORGANIZER_NOTE_CODE");
    }
}
