package com.vinnot.wine.application.query.handler;

import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.port.out.WineSubmissionAuthorQueryPort;
import com.vinnot.wine.application.port.out.WineSubmissionReasonCopyPort;
import com.vinnot.wine.application.port.out.WineSubmissionRepositoryPort;
import com.vinnot.wine.application.query.model.GetMyWineSubmissionsQuery;
import com.vinnot.wine.application.query.model.GetWineSubmissionQuery;
import com.vinnot.wine.application.query.model.SearchWineSubmissionsQuery;
import com.vinnot.wine.domain.model.WineSubmission;
import com.vinnot.wine.domain.model.WineSubmissionReviewReason;
import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Apps that only read reviewReason still show a moderator's preset, in the reader's language. */
class WineSubmissionReasonTextQueryHandlersTest {
    private final WineSubmissionRepositoryPort repository = mock(WineSubmissionRepositoryPort.class);
    private final WineSubmissionReasonCopyPort reasonCopy = mock(WineSubmissionReasonCopyPort.class);
    private final WineSubmissionAuthorQueryPort authors = mock(WineSubmissionAuthorQueryPort.class);
    private final WineSubmission rejected = rejected();

    @Test
    void theSubmitterListShowsThePresetTextInTheReaderLanguage() {
        when(repository.findBySubmittedBy(any(), any())).thenReturn(PageResult.of(List.of(rejected), 0, 10, 1));
        when(reasonCopy.presetText(WineSubmissionReviewReasonCode.NOT_A_WINE, "en"))
                .thenReturn(Optional.of("The photo is not of a wine."));

        var page = new GetMyWineSubmissionsQueryHandler(repository, reasonCopy)
                .execute(new GetMyWineSubmissionsQuery(rejected.getSubmittedBy(), 0, 10, "en"));

        assertThat(page.content().getFirst().reviewReason()).isEqualTo("The photo is not of a wine.");
        assertThat(page.content().getFirst().decisionReasonCode()).isEqualTo("NOT_A_WINE");
    }

    @Test
    void theDetailAndTheModerationQueueShowItToo() {
        when(repository.findById(rejected.getId())).thenReturn(Optional.of(rejected));
        when(repository.search(any(), any(), any())).thenReturn(PageResult.of(List.of(rejected), 0, 10, 1));
        when(reasonCopy.presetText(WineSubmissionReviewReasonCode.NOT_A_WINE, "es"))
                .thenReturn(Optional.of("La foto no corresponde a un vino."));

        var detail = new GetWineSubmissionQueryHandler(repository, reasonCopy, authors)
                .execute(new GetWineSubmissionQuery(rejected.getId(), rejected.getSubmittedBy(), false, "es"));
        var queue = new SearchWineSubmissionsQueryHandler(repository, reasonCopy, authors)
                .execute(new SearchWineSubmissionsQuery(null, null, 0, 10, null, "es"));

        assertThat(detail.reviewReason()).isEqualTo("La foto no corresponde a un vino.");
        assertThat(queue.content().getFirst().reviewReason()).isEqualTo("La foto no corresponde a un vino.");
    }

    private static WineSubmission rejected() {
        WineSubmission submission = WineSubmission.create(
                UUID.randomUUID(), "Reserva", "Bodega", "RED", 2020, List.of("Malbec"), "Argentina", null, null, null);
        submission.requireReview("Manual review", 0.5, "quarantine://label.jpg");
        submission.rejectByAdmin(UUID.randomUUID(),
                new WineSubmissionReviewReason(WineSubmissionReviewReasonCode.NOT_A_WINE, null));
        return submission;
    }
}
