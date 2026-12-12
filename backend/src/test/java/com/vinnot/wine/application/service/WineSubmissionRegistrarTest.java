package com.vinnot.wine.application.service;

import com.vinnot.wine.application.port.out.WineCatalogReferencePort;
import com.vinnot.wine.application.port.out.WineContributionPointsPort;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSubmissionLockPort;
import com.vinnot.wine.application.port.out.WineSubmissionNotificationPort;
import com.vinnot.wine.application.port.out.WineSubmissionRepositoryPort;
import com.vinnot.wine.domain.model.ExtractedWineLabel;
import com.vinnot.wine.domain.model.RankedWineLabelCandidate;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.model.WineLabelCandidate;
import com.vinnot.wine.domain.model.WineSubmission;
import com.vinnot.wine.domain.model.WineSubmissionStatus;
import com.vinnot.wine.domain.valueobject.WineType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WineSubmissionRegistrarTest {

    @Mock
    private WineLabelCatalogMatcher catalogMatcher;
    @Mock
    private WineSubmissionLockPort lockPort;
    @Mock
    private WineSubmissionRepositoryPort submissionRepository;
    @Mock
    private WineRepositoryPort wineRepository;
    @Mock
    private WineCatalogReferencePort catalogReferencePort;
    @Mock
    private WineSubmissionNotificationPort notificationPort;
    @Mock
    private WineContributionPointsPort points;

    private WineSubmissionRegistrar registrar;

    @BeforeEach
    void setUp() {
        registrar = new WineSubmissionRegistrar(
                catalogMatcher, lockPort, submissionRepository, wineRepository,
                new WineSubmissionCatalogPublisher(
                        catalogReferencePort, wineRepository, mock(RecommendWineService.class)),
                notificationPort, points);
    }

    @Test
    void asksForTheUploadBeforeWritingWhenANewWineNeedsAPublicLabel() {
        when(catalogMatcher.match(any())).thenReturn(noMatch());

        var outcome = registrar.publishOrLink(submission(), ExtractedWineLabel.empty(), 0.9, null);

        assertThat(outcome).isInstanceOf(WineSubmissionRegistrar.ImageRequired.class);
        verify(lockPort).lock("Malbec Reserva", "Bodega Norte", 2022);
        verifyNoInteractions(submissionRepository, wineRepository, catalogReferencePort, notificationPort);
    }

    @Test
    void asksForTheUploadWhenTheExactWineHasNoImage() {
        Wine existing = wine(null);
        when(catalogMatcher.match(any())).thenReturn(exact(existing));

        var outcome = registrar.publishOrLink(submission(), ExtractedWineLabel.empty(), 0.9, null);

        assertThat(outcome).isInstanceOf(WineSubmissionRegistrar.ImageRequired.class);
        verifyNoInteractions(submissionRepository, wineRepository, notificationPort);
    }

    @Test
    void linksTheExactWineWithoutUsingTheUploadWhenItAlreadyHasAnImage() {
        Wine existing = wine("/existing.jpg");
        when(catalogMatcher.match(any())).thenReturn(exact(existing));
        when(submissionRepository.save(any(WineSubmission.class))).thenAnswer(call -> call.getArgument(0));

        var outcome = registrar.publishOrLink(
                submission(), ExtractedWineLabel.empty(), 0.9, "/api/uploads/wine-labels/new.jpg");

        var completed = (WineSubmissionRegistrar.Completed) outcome;
        assertThat(completed.imageUsed()).isFalse();
        assertThat(completed.response().status()).isEqualTo(WineSubmissionStatus.DUPLICATE);
        assertThat(existing.getImageUrl()).isEqualTo("/existing.jpg");
        verify(wineRepository, never()).save(any(Wine.class));
    }

    @Test
    void savesNothingForTheSubmissionWhenPublicationIsRejected() {
        when(catalogMatcher.match(any())).thenReturn(noMatch());
        when(catalogReferencePort.resolveOrCreate(any(WineCatalogReferencePort.CatalogSelection.class)))
                .thenReturn(Optional.empty());

        var outcome = registrar.publishOrLink(
                submission(), ExtractedWineLabel.empty(), 0.9, "/api/uploads/wine-labels/new.jpg");

        assertThat(outcome).isInstanceOf(WineSubmissionRegistrar.PublicationRejected.class);
        verifyNoInteractions(submissionRepository, notificationPort, points);
    }

    @Test
    void holdsASubmissionWithoutPhotoForReviewWhenNothingMatchesExactly() {
        when(catalogMatcher.match(any())).thenReturn(noMatch());
        when(submissionRepository.save(any(WineSubmission.class))).thenAnswer(call -> call.getArgument(0));

        var response = registrar.registerWithoutPhoto(
                submission(), ExtractedWineLabel.empty(), "No label photo was attached");

        assertThat(response.status()).isEqualTo(WineSubmissionStatus.NEEDS_REVIEW);
        assertThat(response.message()).isEqualTo(WineSubmissionRegistrar.REVIEW_MESSAGE);
        verify(lockPort).lock("Malbec Reserva", "Bodega Norte", 2022);
        verify(notificationPort).notifyStatusChanged(any(WineSubmission.class));
    }

    @Test
    void holdsForReviewWithoutTakingTheCatalogLock() {
        when(submissionRepository.save(any(WineSubmission.class))).thenAnswer(call -> call.getArgument(0));

        var response = registrar.holdForReview(submission(), "Flagged content", 0.4, "quarantine://label.jpg");

        assertThat(response.status()).isEqualTo(WineSubmissionStatus.NEEDS_REVIEW);
        verifyNoInteractions(lockPort, catalogMatcher);
    }

    private static WineSubmission submission() {
        return WineSubmission.create(
                UUID.randomUUID(), "Malbec Reserva", "Bodega Norte", "RED", 2022,
                List.of("Malbec"), "Argentina", "Mendoza", null, null);
    }

    private static Wine wine(String imageUrl) {
        Wine wine = Wine.create("Malbec Reserva", UUID.randomUUID(), WineType.RED, UUID.randomUUID());
        if (Objects.nonNull(imageUrl)) {
            wine.updateImageUrl(imageUrl);
        }
        return wine;
    }

    private static WineLabelCatalogMatcher.MatchResult noMatch() {
        return new WineLabelCatalogMatcher.MatchResult(List.of(), Map.of(), false);
    }

    private static WineLabelCatalogMatcher.MatchResult exact(Wine wine) {
        return new WineLabelCatalogMatcher.MatchResult(List.of(new RankedWineLabelCandidate(
                new WineLabelCandidate(wine, "Bodega Norte"), 0.97)), Map.of(), true);
    }
}
