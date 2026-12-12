package com.vinnot.wine.application.query.response;

import com.vinnot.wine.domain.model.WineSubmission;
import com.vinnot.wine.domain.model.WineSubmissionCatalogReferences;
import com.vinnot.wine.domain.model.WineSubmissionReviewReason;
import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import com.vinnot.wine.domain.model.WineSubmissionStatus;
import com.vinnot.wine.domain.model.WineSubmissionSystemReason;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WineSubmissionDetailsResponseTest {

    @Test
    void exposesWhichValuesAreCatalogEntriesAndWhichGrapesAreProposed() {
        UUID winery = UUID.randomUUID();
        UUID country = UUID.randomUUID();
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Catena Zapata", "RED", 2020,
                List.of("Malbec", "Uva Nueva"), "Argentina", "Valle Oculto", null, null,
                new WineSubmissionCatalogReferences(winery, country, null, List.of("Uva Nueva")));

        var response = WineSubmissionDetailsResponse.fromDomain(submission, true);

        assertThat(response.wineryId()).isEqualTo(winery);
        assertThat(response.countryId()).isEqualTo(country);
        assertThat(response.regionId()).as("the region is a proposal").isNull();
        assertThat(response.region()).isEqualTo("Valle Oculto");
        assertThat(response.grapes()).as("every grape is still listed").containsExactly("Malbec", "Uva Nueva");
        assertThat(response.proposedGrapes()).containsExactly("Uva Nueva");
    }

    @Test
    void exposesTheAutomaticReasonAsAStableCodeTheAppsTranslate() {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Catena Zapata", "RED", 2020,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);
        submission.requireReview(
                WineSubmissionSystemReason.MODERATION_UNAVAILABLE.storedText(), 0.0, "quarantine://label.jpg");

        var response = WineSubmissionDetailsResponse.fromDomain(submission, false);

        assertThat(response.reasonCode()).isEqualTo("MODERATION_UNAVAILABLE");
        assertThat(response.reviewReason()).isEqualTo("Content moderation was unavailable");
    }

    @Test
    void keepsTheModeratorsOwnTextWithoutACode() {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Catena Zapata", "RED", 2020,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);
        submission.requireReview("Manual review", 0.5, "quarantine://label.jpg");
        submission.requestCorrections(UUID.randomUUID(), WineSubmissionReviewReason.other("Subí una foto más nítida"));

        var response = WineSubmissionDetailsResponse.fromDomain(submission, false);

        assertThat(response.reasonCode()).isNull();
        assertThat(response.decisionReasonCode()).isEqualTo("OTHER");
        assertThat(response.reviewReason()).isEqualTo("Subí una foto más nítida");
    }

    @Test
    void exposesTheModeratorsPresetAsADecisionCodeAndKeepsAutomaticReviewsWithoutOne() {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Catena Zapata", "RED", 2020,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);
        submission.requireReview("Manual review", 0.5, "quarantine://label.jpg");
        var automatic = WineSubmissionDetailsResponse.fromDomain(submission, false);
        submission.requestCorrections(UUID.randomUUID(),
                new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.LABEL_UNREADABLE, null));

        var response = WineSubmissionDetailsResponse.fromDomain(submission, false);

        assertThat(automatic.decisionReasonCode()).isNull();
        assertThat(response.decisionReasonCode()).isEqualTo("LABEL_UNREADABLE");
        assertThat(response.reasonCode()).isNull();
        assertThat(response.reviewReason()).isNull();
    }

    @Test
    void fillsAnEmptyReasonWithThePresetTextSoAppsThatReadOnlyReviewReasonStillShowIt() {
        WineSubmission preset = reviewed(new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.NOT_A_WINE, null));
        WineSubmission other = reviewed(WineSubmissionReviewReason.other("Es un vermut"));
        WineSubmission otherWithoutNote = reviewed(WineSubmissionReviewReason.other(null));
        WineSubmission legacy = WineSubmission.builder().id(UUID.randomUUID()).submittedBy(UUID.randomUUID())
                .wineName("Reserva").wineryName("Bodega").status(WineSubmissionStatus.REJECTED)
                .reviewReason("La foto no corresponde a un vino")
                .reviewReasonCode(WineSubmissionReviewReasonCode.NOT_A_WINE).build();

        assertThat(WineSubmissionDetailsResponse.fromDomain(preset, false, null, code -> "Text of " + code).reviewReason())
                .isEqualTo("Text of NOT_A_WINE");
        assertThat(WineSubmissionDetailsResponse.fromDomain(other, false, null, code -> "Text of " + code).reviewReason())
                .isEqualTo("Es un vermut");
        assertThat(WineSubmissionDetailsResponse.fromDomain(otherWithoutNote, false, null, code -> "Text of " + code)
                .reviewReason()).isNull();
        assertThat(WineSubmissionDetailsResponse.fromDomain(legacy, false, null, code -> "Text of " + code).reviewReason())
                .as("text kept by V101 is shown as stored").isEqualTo("La foto no corresponde a un vino");
        assertThat(WineSubmissionDetailsResponse.fromDomain(preset, false, null, code -> "Text of " + code)
                .decisionReasonCode()).isEqualTo("NOT_A_WINE");
    }

    private static WineSubmission reviewed(WineSubmissionReviewReason reason) {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Catena Zapata", "RED", 2020,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);
        submission.requireReview("Manual review", 0.5, "quarantine://label.jpg");
        submission.rejectByAdmin(UUID.randomUUID(), reason);
        return submission;
    }
}
