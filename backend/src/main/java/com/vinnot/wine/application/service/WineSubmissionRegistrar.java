package com.vinnot.wine.application.service;

import com.vinnot.wine.application.command.model.WineSubmissionCatalogData;
import com.vinnot.wine.application.port.out.WineContributionPointsPort;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSubmissionLockPort;
import com.vinnot.wine.application.port.out.WineSubmissionNotificationPort;
import com.vinnot.wine.application.port.out.WineSubmissionRepositoryPort;
import com.vinnot.wine.application.query.response.WineSubmissionResponse;
import com.vinnot.wine.application.query.response.WineSummaryResponse;
import com.vinnot.wine.domain.model.ExtractedWineLabel;
import com.vinnot.wine.domain.model.RankedWineLabelCandidate;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.model.WineSubmission;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

/**
 * Persists the outcome of a wine submission in short transactions.
 *
 * <p>Callers run the slow label checks (AI recognition, moderation) and every
 * label upload before calling in, so the catalog advisory lock is held only
 * for the match, the publication and the submission save. When the decision
 * needs a public label that was not uploaded yet, the registration writes
 * nothing and answers {@link ImageRequired}; the caller uploads and registers
 * again, and the second attempt matches again under the lock.
 */
@Service
@RequiredArgsConstructor
public class WineSubmissionRegistrar {

    static final String APPROVED_MESSAGE = "El vino fue validado y agregado al catálogo";
    static final String DUPLICATE_MESSAGE = "El vino ya existía en el catálogo";
    static final String REVIEW_MESSAGE = "Recibimos el vino y quedó pendiente de revisión";

    private final WineLabelCatalogMatcher catalogMatcher;
    private final WineSubmissionLockPort submissionLockPort;
    private final WineSubmissionRepositoryPort submissionRepository;
    private final WineRepositoryPort wineRepository;
    private final WineSubmissionCatalogPublisher catalogPublisher;
    private final WineSubmissionNotificationPort notificationPort;
    private final WineContributionPointsPort points;

    /**
     * Links a submission without a label photo to the exact catalog wine, or
     * holds it for manual review with the supplied reason.
     */
    @Transactional
    public WineSubmissionResponse registerWithoutPhoto(
            WineSubmission submission, ExtractedWineLabel extracted, String reviewReason) {
        WineLabelCatalogMatcher.MatchResult match = lockAndMatch(submission, extracted);
        if (match.exact()) {
            return linkDuplicate(submission, match, null);
        }
        return holdForReview(submission, reviewReason, 0.0, null);
    }

    /**
     * Links an automatically validated submission to the exact catalog wine or
     * publishes it as a new wine.
     *
     * @param publicImageUrl the already uploaded public label, or {@code null}
     *                       when nothing was uploaded yet
     */
    @Transactional
    public Outcome publishOrLink(
            WineSubmission submission, ExtractedWineLabel extracted,
            double confidence, String publicImageUrl) {
        WineLabelCatalogMatcher.MatchResult match = lockAndMatch(submission, extracted);
        if (match.exact()) {
            boolean needsImage = !hasText(exactWine(match).getImageUrl());
            if (needsImage && !hasText(publicImageUrl)) {
                return new ImageRequired();
            }
            return new Completed(
                    linkDuplicate(submission, match, needsImage ? publicImageUrl : null),
                    needsImage);
        }
        if (!hasText(publicImageUrl)) {
            return new ImageRequired();
        }
        Optional<WineSubmissionCatalogPublisher.PublicationResult> publication =
                catalogPublisher.publish(
                        WineSubmissionCatalogData.from(submission),
                        submission.getSubmittedBy(), publicImageUrl);
        if (publication.isEmpty()) {
            return new PublicationRejected();
        }
        Wine wine = publication.get().wine();
        submission.approve(wine.getId(), publicImageUrl, confidence);
        WineSubmission saved = submissionRepository.save(submission);
        notificationPort.notifyStatusChanged(saved);
        points.submissionApproved(saved.getSubmittedBy(), saved.getId(), wine.getId());
        return new Completed(
                response(saved, APPROVED_MESSAGE, publication.get().summary()), true);
    }

    /**
     * Holds a submission for manual review. A review hold publishes nothing,
     * so it does not take the catalog lock.
     */
    @Transactional
    public WineSubmissionResponse holdForReview(
            WineSubmission submission, String reason, double confidence,
            String quarantinedImageUrl) {
        submission.requireReview(reason, confidence, quarantinedImageUrl);
        WineSubmission saved = submissionRepository.save(submission);
        notificationPort.notifyStatusChanged(saved);
        return response(saved, REVIEW_MESSAGE, null);
    }

    private WineLabelCatalogMatcher.MatchResult lockAndMatch(
            WineSubmission submission, ExtractedWineLabel extracted) {
        submissionLockPort.lock(
                submission.getWineName(),
                submission.getWineryName(),
                submission.getVintage());
        return catalogMatcher.match(toMatchingLabel(submission, extracted));
    }

    private WineSubmissionResponse linkDuplicate(
            WineSubmission submission,
            WineLabelCatalogMatcher.MatchResult match,
            String imageUrl) {
        RankedWineLabelCandidate exact = match.ranked().getFirst();
        Wine wine = exact.candidate().wine();
        if (hasText(imageUrl)) {
            wine.updateImageUrl(imageUrl);
            wineRepository.save(wine);
        }
        submission.markDuplicate(exact.candidate().id(), exact.score(), imageUrl);
        WineSubmission saved = submissionRepository.save(submission);
        notificationPort.notifyStatusChanged(saved);
        var winery = Objects.nonNull(wine.getWineryId())
                ? match.wineries().get(wine.getWineryId()) : null;
        WineSummaryResponse summary = WineSummaryResponse.fromDomain(
                wine,
                Objects.nonNull(winery) ? winery.name() : null,
                Objects.nonNull(winery) ? winery.regionName() : null,
                Objects.nonNull(winery) ? winery.countryName() : null);
        return response(saved, DUPLICATE_MESSAGE, summary);
    }

    private static Wine exactWine(WineLabelCatalogMatcher.MatchResult match) {
        return match.ranked().getFirst().candidate().wine();
    }

    private static ExtractedWineLabel toMatchingLabel(
            WineSubmission submission, ExtractedWineLabel extracted) {
        return new ExtractedWineLabel(
                submission.getWineryName(),
                submission.getWineName(),
                submission.getGrapes().isEmpty()
                        ? null : submission.getGrapes().getFirst(),
                submission.getVintage(),
                submission.getWineType(),
                submission.getRegion(),
                submission.getCountry(),
                submission.getAlcoholContent(),
                extracted.extractionConfidence(),
                extracted.searchKeywords(),
                extracted.visualDescription(),
                extracted.wineLabel(),
                extracted.observedText());
    }

    private static boolean hasText(String value) {
        return Objects.nonNull(value) && !value.isBlank();
    }

    private static WineSubmissionResponse response(
            WineSubmission submission, String message, WineSummaryResponse wine) {
        return new WineSubmissionResponse(
                submission.getId(), submission.getStatus(), message, wine);
    }

    /** Result of {@link #publishOrLink}. */
    public sealed interface Outcome permits Completed, ImageRequired, PublicationRejected {
    }

    /**
     * The submission was saved.
     *
     * @param imageUsed whether the supplied public label is now referenced
     */
    public record Completed(WineSubmissionResponse response, boolean imageUsed) implements Outcome {
    }

    /** Nothing was written: upload the public label and register again. */
    public record ImageRequired() implements Outcome {
    }

    /** Nothing was saved for the submission: the catalog references could not be resolved. */
    public record PublicationRejected() implements Outcome {
    }
}
