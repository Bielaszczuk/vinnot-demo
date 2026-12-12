package com.vinnot.wine.application.query.response;

import com.vinnot.wine.domain.model.WineSubmission;
import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import com.vinnot.wine.domain.model.WineSubmissionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Objects;
import java.util.function.Function;

public record WineSubmissionDetailsResponse(
        UUID id,
        UUID submittedBy,
        String submittedByUsername,
        String wineName,
        String wineryName,
        String wineType,
        Integer vintage,
        List<String> grapes,
        String country,
        String region,
        BigDecimal alcoholContent,
        String notes,
        String imageUrl,
        boolean imageAvailable,
        WineSubmissionStatus status,
        String reviewReason,
        Double reviewConfidence,
        UUID matchedWineId,
        UUID createdWineId,
        UUID reviewedBy,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt,
        UUID wineryId,
        UUID countryId,
        UUID regionId,
        List<String> proposedGrapes,
        /** The automatic review's reason as a stable code the apps translate; null for a moderator's own text. */
        String reasonCode,
        /**
         * A moderator's preset reason as a stable code the apps translate (OTHER shows {@code reviewReason} as
         * written); null for an automatic review or a decision recorded as free text before codes existed.
         */
        String decisionReasonCode
) {

    public static WineSubmissionDetailsResponse fromDomain(
            WineSubmission submission, boolean exposeQuarantinedImage) {
        return fromDomain(submission, exposeQuarantinedImage, null);
    }

    public static WineSubmissionDetailsResponse fromDomain(
            WineSubmission submission, boolean exposeQuarantinedImage, String submittedByUsername) {
        return fromDomain(submission, exposeQuarantinedImage, submittedByUsername, code -> null);
    }

    public static WineSubmissionDetailsResponse fromDomain(
            WineSubmission submission, boolean exposeQuarantinedImage, String submittedByUsername,
            Function<WineSubmissionReviewReasonCode, String> presetText) {
        String visibleImage = !submission.isImageQuarantined()
                || exposeQuarantinedImage ? submission.getImageUrl() : null;
        return new WineSubmissionDetailsResponse(
                submission.getId(), submission.getSubmittedBy(), submittedByUsername,
                submission.getWineName(), submission.getWineryName(),
                submission.getWineType(), submission.getVintage(),
                submission.getGrapes(), submission.getCountry(),
                submission.getRegion(), submission.getAlcoholContent(),
                submission.getNotes(), visibleImage,
                Objects.nonNull(submission.getImageUrl()), submission.getStatus(),
                readableReason(submission, presetText), submission.getReviewConfidence(),
                submission.getMatchedWineId(), submission.getCreatedWineId(),
                submission.getReviewedBy(), submission.getReviewedAt(),
                submission.getCreatedAt(), submission.getUpdatedAt(),
                submission.getCatalogReferences().wineryId(),
                submission.getCatalogReferences().countryId(),
                submission.getCatalogReferences().regionId(),
                submission.getCatalogReferences().proposedGrapes(),
                submission.systemReason().map(Enum::name).orElse(null),
                Objects.isNull(submission.getReviewReasonCode()) ? null : submission.getReviewReasonCode().name());
    }

    /**
     * The stored text, or for a preset stored without text, the preset's text in the reader's language, so apps that
     * only read {@code reviewReason} still show the reason. OTHER keeps its note (or nothing).
     */
    private static String readableReason(
            WineSubmission submission, Function<WineSubmissionReviewReasonCode, String> presetText) {
        String stored = submission.getReviewReason();
        WineSubmissionReviewReasonCode code = submission.getReviewReasonCode();
        if ((Objects.isNull(stored) || stored.isBlank()) && Objects.nonNull(code)
                && code != WineSubmissionReviewReasonCode.OTHER) {
            return presetText.apply(code);
        }
        return stored;
    }
}
