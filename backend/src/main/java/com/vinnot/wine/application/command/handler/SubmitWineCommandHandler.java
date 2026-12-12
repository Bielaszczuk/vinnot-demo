package com.vinnot.wine.application.command.handler;

import com.vinnot.shared.application.exception.ExternalServiceUnavailableException;
import com.vinnot.shared.application.port.FileStoragePort;
import com.vinnot.wine.application.command.model.SubmitWineCommand;
import com.vinnot.wine.application.port.in.SubmitWineUseCase;
import com.vinnot.wine.application.port.out.WineLabelRecognitionPort;
import com.vinnot.wine.application.port.out.WineSubmissionModerationPort;
import com.vinnot.wine.application.port.out.WineLabelMetricsPort;
import com.vinnot.wine.application.query.response.WineSubmissionResponse;
import com.vinnot.wine.application.service.WineSubmissionCatalogResolver;
import com.vinnot.wine.application.service.WineSubmissionRegistrar;
import com.vinnot.wine.domain.model.ExtractedWineLabel;
import com.vinnot.wine.domain.model.WineContentSafetyReview;
import com.vinnot.wine.domain.model.WineSubmission;
import com.vinnot.wine.domain.model.WineSubmissionReview;
import com.vinnot.wine.domain.model.WineSubmissionSystemReason;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Objects;
import java.time.Duration;

@Service
@RequiredArgsConstructor
public class SubmitWineCommandHandler implements SubmitWineUseCase {

    private final WineLabelRecognitionPort recognitionPort;
    private final WineSubmissionModerationPort moderationPort;
    private final FileStoragePort fileStoragePort;
    private final WineLabelMetricsPort metricsPort;
    private final WineSubmissionCatalogResolver catalogResolver;
    private final WineSubmissionRegistrar registrar;

    /**
     * Runs the AI label checks and every label upload before any transaction,
     * then lets {@link WineSubmissionRegistrar} hold the catalog lock only for
     * the match, the publication and the save.
     */
    @Override
    public WineSubmissionResponse execute(SubmitWineCommand command) {
        long startedAt = System.nanoTime();
        RecognitionResult recognition = command.hasLabelPhoto()
                ? safelyRecognize(command)
                : new RecognitionResult(false, ExtractedWineLabel.empty());
        ExtractedWineLabel extracted = recognition.label();
        WineSubmissionCatalogResolver.Resolution catalog = catalogResolver.resolve(
                new WineSubmissionCatalogResolver.Input(
                        command.wineryId(), command.wineryName(),
                        command.countryId(), firstText(command.country(), extracted.country()),
                        command.regionId(), firstText(command.region(), extracted.region()),
                        firstGrapes(command.grapes(), extracted.grapeVariety())));
        WineSubmission submission = WineSubmission.create(
                command.submittedBy(),
                command.wineName(),
                catalog.wineryName(),
                firstText(command.wineType(), extracted.wineType()),
                firstValue(command.vintage(), extracted.vintage()),
                catalog.grapes(),
                catalog.country(),
                catalog.region(),
                firstValue(command.alcoholContent(), extracted.alcoholContent()),
                command.notes(),
                catalog.references());
        if (!command.hasLabelPhoto()) {
            return record(registrar.registerWithoutPhoto(submission, extracted,
                    WineSubmissionSystemReason.LABEL_PHOTO_MISSING.storedText()), startedAt);
        }
        WineContentSafetyReview safetyReview = safelyModerate(submission, command);
        WineSubmissionReview review = combineReviews(
                safetyReview, recognition, submission);
        if (!review.permitsAutomaticPublication()) {
            return record(holdForReview(submission, command, review), startedAt);
        }
        return record(publishOrLink(submission, command, extracted, review), startedAt);
    }

    private WineSubmissionResponse publishOrLink(
            WineSubmission submission, SubmitWineCommand command,
            ExtractedWineLabel extracted, WineSubmissionReview review) {
        WineSubmissionRegistrar.Outcome outcome = registrar.publishOrLink(
                submission, extracted, review.confidence(), null);
        String imageUrl = null;
        if (outcome instanceof WineSubmissionRegistrar.ImageRequired) {
            imageUrl = storeImage(submission, command);
            outcome = registrar.publishOrLink(
                    submission, extracted, review.confidence(), imageUrl);
        }
        if (outcome instanceof WineSubmissionRegistrar.Completed completed) {
            if (Objects.nonNull(imageUrl) && !completed.imageUsed()) {
                fileStoragePort.deletePublicWineLabel(submission.getId());
            }
            return completed.response();
        }
        if (Objects.nonNull(imageUrl)) {
            // Only the public copy exists here. No transaction is open, so deleting every label of the submission
            // would commit a quarantine cleanup that could remove the label holdForReview uploads next.
            fileStoragePort.deletePublicWineLabel(submission.getId());
        }
        return holdForReview(submission, command, review);
    }

    private WineSubmissionResponse holdForReview(
            WineSubmission submission,
            SubmitWineCommand command,
            WineSubmissionReview review) {
        String reason = hasText(review.reason())
                ? review.reason()
                : !review.completed()
                        ? WineSubmissionSystemReason.VALIDATION_UNAVAILABLE.storedText()
                        : WineSubmissionSystemReason.LOW_CONFIDENCE.storedText();
        return registrar.holdForReview(submission, reason, review.confidence(),
                storeQuarantinedImage(submission, command));
    }

    private String storeImage(WineSubmission submission, SubmitWineCommand command) {
        return fileStoragePort.storeWineLabel(
                new ByteArrayInputStream(command.imageBytes()),
                command.originalFilename(),
                command.imageContentType(),
                command.imageBytes().length,
                submission.getId());
    }

    private String storeQuarantinedImage(
            WineSubmission submission, SubmitWineCommand command) {
        return fileStoragePort.storeQuarantinedWineLabel(
                new ByteArrayInputStream(command.imageBytes()),
                command.originalFilename(), command.imageContentType(),
                command.imageBytes().length, submission.getId());
    }

    private RecognitionResult safelyRecognize(SubmitWineCommand command) {
        try {
            return new RecognitionResult(
                    true,
                    recognitionPort.recognize(
                            command.imageBytes(), command.imageContentType()));
        } catch (ExternalServiceUnavailableException exception) {
            return new RecognitionResult(false, ExtractedWineLabel.empty());
        }
    }

    private WineContentSafetyReview safelyModerate(
            WineSubmission submission, SubmitWineCommand command) {
        try {
            return moderationPort.reviewSafety(
                    submission, command.imageBytes(), command.imageContentType());
        } catch (ExternalServiceUnavailableException exception) {
            return new WineContentSafetyReview(
                    false, false, WineSubmissionSystemReason.MODERATION_UNAVAILABLE.storedText());
        }
    }

    private WineSubmissionReview combineReviews(
            WineContentSafetyReview safety,
            RecognitionResult recognition,
            WineSubmission submission) {
        boolean completed = safety.completed()
                && (!safety.safe() || recognition.available());
        double confidence = completed
                ? recognition.label().extractionConfidence() : 0.0;
        String reason = !safety.completed() || !safety.safe()
                ? safety.reason()
                : !recognition.available()
                        ? WineSubmissionSystemReason.RECOGNITION_UNAVAILABLE.storedText()
                        : recognition.label().wineLabel()
                                ? WineSubmissionSystemReason.CHECKS_PASSED.storedText()
                                : WineSubmissionSystemReason.NOT_A_WINE_LABEL.storedText();
        return new WineSubmissionReview(
                completed,
                safety.safe(),
                recognition.label().wineLabel(),
                confidence,
                reason,
                firstText(submission.getWineType(), recognition.label().wineType()));
    }

    private static String firstText(String preferred, String fallback) {
        return hasText(preferred) ? preferred.trim()
                : hasText(fallback) ? fallback.trim() : null;
    }

    private static <T> T firstValue(T preferred, T fallback) {
        return Objects.nonNull(preferred) ? preferred : fallback;
    }

    private static List<String> firstGrapes(
            List<String> preferred, String fallback) {
        if (Objects.nonNull(preferred) && !preferred.isEmpty()) {
            return preferred.stream().filter(SubmitWineCommandHandler::hasText).toList();
        }
        return hasText(fallback) ? List.of(fallback.trim()) : List.of();
    }

    private static boolean hasText(String value) {
        return Objects.nonNull(value) && !value.isBlank();
    }

    private WineSubmissionResponse record(
            WineSubmissionResponse response, long startedAt) {
        metricsPort.recordSubmission(response.status(),
                Duration.ofNanos(System.nanoTime() - startedAt));
        return response;
    }

    private record RecognitionResult(
            boolean available,
            ExtractedWineLabel label
    ) {
    }
}
