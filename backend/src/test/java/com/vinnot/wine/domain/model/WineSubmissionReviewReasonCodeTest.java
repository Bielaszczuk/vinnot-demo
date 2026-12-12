package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WineSubmissionReviewReasonCodeTest {

    @Test
    void eachPresetExplainsOneDecisionAndOtherExplainsAll() {
        assertThat(WineSubmissionReviewReasonCode.codesFor(WineSubmissionDecision.APPROVE_NEW))
                .isEqualTo("VERIFIED_LABEL, NEW_TO_CATALOG, OTHER");
        assertThat(WineSubmissionReviewReasonCode.codesFor(WineSubmissionDecision.MERGE_EXISTING))
                .isEqualTo("ALREADY_IN_CATALOG, SAME_WINE_OTHER_NAME, OTHER");
        assertThat(WineSubmissionReviewReasonCode.codesFor(WineSubmissionDecision.REJECT))
                .isEqualTo("NOT_A_WINE, DUPLICATE_SUBMISSION, INAPPROPRIATE, OTHER");
        assertThat(WineSubmissionReviewReasonCode.codesFor(WineSubmissionDecision.REQUEST_CORRECTIONS))
                .isEqualTo("LABEL_UNREADABLE, MISSING_DETAILS, WRONG_DETAILS, OTHER");
    }

    @Test
    void readsACodeIgnoringCaseAndSurroundingSpaces() {
        assertThat(WineSubmissionReviewReasonCode.fromCode(" not_a_wine "))
                .isEqualTo(WineSubmissionReviewReasonCode.NOT_A_WINE);
        assertThat(WineSubmissionReviewReasonCode.isKnown("Other")).isTrue();
        assertThat(WineSubmissionReviewReasonCode.isKnown("STORM")).isFalse();
        assertThat(WineSubmissionReviewReasonCode.isKnown(null)).isFalse();
    }

    @Test
    void anUnknownCodeListsTheAcceptedOnes() {
        assertThatThrownBy(() -> WineSubmissionReviewReasonCode.fromCode("STORM"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining(WineSubmissionReviewReasonCode.CODES);
    }
}
