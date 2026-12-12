package com.vinnot.wine.domain.model;

import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WineSubmissionTest {

    @Test
    void recordsAdministratorAuditWhenApprovingAQuarantinedSubmission() {
        WineSubmission submission = pendingReview();
        UUID reviewerId = UUID.randomUUID();
        UUID wineId = UUID.randomUUID();

        submission.approveByAdmin(
                wineId, "/api/uploads/wine-labels/approved.jpg",
                reviewerId, new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.VERIFIED_LABEL, null));

        assertThat(submission.getStatus()).isEqualTo(WineSubmissionStatus.APPROVED);
        assertThat(submission.getCreatedWineId()).isEqualTo(wineId);
        assertThat(submission.getReviewedBy()).isEqualTo(reviewerId);
        assertThat(submission.getReviewedAt()).isNotNull();
        assertThat(submission.isImageQuarantined()).isFalse();
    }

    @Test
    void onlyAllowsAdministratorDecisionsFromNeedsReview() {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Malbec", "Bodega", "RED", 2022,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);

        assertThatThrownBy(() -> submission.rejectByAdmin(
                UUID.randomUUID(), WineSubmissionReviewReason.other("Invalid label")))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("pending-review");
    }

    @Test
    void requiresAnAuditableReasonForEveryAdministratorDecision() {
        WineSubmission submission = pendingReview();

        assertThatThrownBy(() -> submission.requestCorrections(UUID.randomUUID(), null))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("reason");
        assertThatThrownBy(() -> new WineSubmissionReviewReason(null, "Readable vintage"))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("reason");
    }

    @Test
    void storesAPresetReasonAsItsCodeWithoutText() {
        WineSubmission submission = pendingReview();

        submission.rejectByAdmin(UUID.randomUUID(),
                new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.NOT_A_WINE, "ignored detail"));

        assertThat(submission.getStatus()).isEqualTo(WineSubmissionStatus.REJECTED);
        assertThat(submission.getReviewReasonCode()).isEqualTo(WineSubmissionReviewReasonCode.NOT_A_WINE);
        assertThat(submission.getReviewReason()).isNull();
    }

    @Test
    void keepsTheTrimmedNoteOnlyForOtherAndAllowsOtherWithoutANote() {
        WineSubmission withNote = pendingReview();
        withNote.requestCorrections(UUID.randomUUID(), WineSubmissionReviewReason.other("  Readable vintage  "));
        WineSubmission withoutNote = pendingReview();
        withoutNote.requestCorrections(UUID.randomUUID(), WineSubmissionReviewReason.other(" "));

        assertThat(withNote.getReviewReasonCode()).isEqualTo(WineSubmissionReviewReasonCode.OTHER);
        assertThat(withNote.getReviewReason()).isEqualTo("Readable vintage");
        assertThat(withoutNote.getReviewReasonCode()).isEqualTo(WineSubmissionReviewReasonCode.OTHER);
        assertThat(withoutNote.getReviewReason()).isNull();
        assertThatThrownBy(() -> WineSubmissionReviewReason.other("x".repeat(501)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("500");
    }

    @Test
    void refusesAPresetThatDoesNotExplainTheDecisionAndLeavesTheSubmissionPending() {
        WineSubmission submission = pendingReview();

        assertThatThrownBy(() -> submission.rejectByAdmin(UUID.randomUUID(),
                new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.VERIFIED_LABEL, null)))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo("INVALID_SUBMISSION_REVIEW");
        assertThat(submission.getStatus()).isEqualTo(WineSubmissionStatus.NEEDS_REVIEW);
        assertThat(submission.getReviewReasonCode()).isNull();
    }

    @Test
    void anAutomaticTransitionClearsAnEarlierModeratorCode() {
        WineSubmission submission = WineSubmission.builder()
                .id(UUID.randomUUID()).submittedBy(UUID.randomUUID()).wineName("Malbec").wineryName("Bodega")
                .status(WineSubmissionStatus.PENDING)
                .reviewReasonCode(WineSubmissionReviewReasonCode.MISSING_DETAILS)
                .build();

        submission.approve(UUID.randomUUID(), "/label.jpg", 0.9);

        assertThat(submission.getReviewReasonCode()).isNull();
        assertThat(submission.getReviewReason()).isEqualTo("Automatically approved");
    }

    @Test
    void keepsTheStoredAutomaticReasonTextAndExposesItAsAStableCode() {
        WineSubmission approved = created();
        approved.approve(UUID.randomUUID(), "/label.jpg", 0.9);
        WineSubmission duplicate = created();
        duplicate.markDuplicate(UUID.randomUUID(), 0.95);

        assertThat(approved.getReviewReason()).isEqualTo("Automatically approved");
        assertThat(approved.systemReason()).contains(WineSubmissionSystemReason.AUTO_APPROVED);
        assertThat(duplicate.getReviewReason()).isEqualTo("Existing catalog match");
        assertThat(duplicate.systemReason()).contains(WineSubmissionSystemReason.CATALOG_MATCH);
    }

    @Test
    void mapsEveryKnownAutomaticTextToItsCodeAndAnyOtherTextToAGenericContentReview() {
        for (WineSubmissionSystemReason reason : WineSubmissionSystemReason.values()) {
            if (reason != WineSubmissionSystemReason.CONTENT_REVIEW) {
                WineSubmission submission = created();
                submission.requireReview(reason.storedText(), 0.5, "quarantine://label.jpg");
                assertThat(submission.systemReason()).contains(reason);
            }
        }
        assertThat(pendingReview().systemReason()).contains(WineSubmissionSystemReason.CONTENT_REVIEW);
        assertThatThrownBy(WineSubmissionSystemReason.CONTENT_REVIEW::storedText)
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void administratorDecisionsAndMissingReasonsHaveNoSystemReason() {
        WineSubmission rejected = pendingReview();
        rejected.rejectByAdmin(UUID.randomUUID(), WineSubmissionReviewReason.other("Automatically approved"));

        assertThat(rejected.systemReason()).isEmpty();
        assertThat(created().systemReason()).isEmpty();
    }

    @Test
    void aModeratorNoteIsNeverReadAsAnAutomaticReasonOnceTheModeratorAccountIsGone() {
        WineSubmission reviewerDeleted = WineSubmission.builder()
                .id(UUID.randomUUID()).submittedBy(UUID.randomUUID()).wineName("Malbec").wineryName("Bodega")
                .status(WineSubmissionStatus.REJECTED).reviewReason("Sin etiqueta")
                .reviewReasonCode(WineSubmissionReviewReasonCode.OTHER)
                .build();

        assertThat(reviewerDeleted.systemReason()).isEmpty();
    }

    private WineSubmission created() {
        return WineSubmission.create(
                UUID.randomUUID(), "Malbec", "Bodega", "RED", 2022,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);
    }

    private WineSubmission pendingReview() {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Malbec", "Bodega", "RED", 2022,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);
        submission.requireReview(
                "Provider unavailable", 0.72, "quarantine://label.jpg");
        return submission;
    }

    @Test
    void keepsCatalogReferencesAndProposedGrapesSubmittedByTheUser() {
        UUID winery = UUID.randomUUID();
        UUID country = UUID.randomUUID();
        UUID region = UUID.randomUUID();
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Bodega", null, null,
                List.of("Malbec", "Uva Nueva"), "Argentina", "Mendoza", null, null,
                new WineSubmissionCatalogReferences(winery, country, region, List.of("Uva Nueva")));

        assertThat(submission.getCatalogReferences())
                .isEqualTo(new WineSubmissionCatalogReferences(winery, country, region, List.of("Uva Nueva")));
    }

    @Test
    void rejectsAProposedGrapeThatWasNotSubmitted() {
        assertThatThrownBy(() -> WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Bodega", null, null, List.of("Malbec"), null, null, null, null,
                new WineSubmissionCatalogReferences(null, null, null, List.of("Syrah"))))
                .isInstanceOf(DomainException.class)
                .hasMessage("Proposed grapes must be submitted grapes");
    }

    @Test
    void rejectsACatalogRegionWithoutItsCatalogCountry() {
        assertThatThrownBy(() -> new WineSubmissionCatalogReferences(null, null, UUID.randomUUID(), List.of()))
                .isInstanceOf(DomainException.class)
                .hasMessage("A catalog region requires its catalog country");
    }

    @Test
    void submissionsCreatedWithoutReferencesHaveNone() {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Bodega", null, null, List.of("Malbec"), null, null, null, null);

        assertThat(submission.getCatalogReferences()).isEqualTo(WineSubmissionCatalogReferences.none());
    }

}
