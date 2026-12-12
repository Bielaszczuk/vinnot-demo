package com.vinnot.activity.application.command.handler;

import com.vinnot.activity.application.command.model.RecordContentViewCommand;
import com.vinnot.activity.application.port.out.ContentViewRepositoryPort;
import com.vinnot.activity.application.port.out.ViewedContentPort;
import com.vinnot.activity.domain.model.ContentKind;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecordContentViewCommandHandlerTest {
    private static final Instant NOW = Instant.parse("2026-10-20T18:30:00Z");
    private final ContentViewRepositoryPort views = mock(ContentViewRepositoryPort.class);
    private final ViewedContentPort content = mock(ViewedContentPort.class);
    private final RecordContentViewCommandHandler handler =
            new RecordContentViewCommandHandler(views, content, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void recordsOneViewOfTheContentAtTheCurrentTime() {
        UUID user = UUID.randomUUID();
        UUID wine = UUID.randomUUID();
        when(content.exists(ContentKind.WINE, wine)).thenReturn(true);

        handler.execute(new RecordContentViewCommand(user, ContentKind.WINE, wine));

        verify(views).record(user, ContentKind.WINE, wine, NOW);
    }

    /** A view of a wine (or any content) that does not exist answers not found and stores nothing (#556). */
    @Test
    void aViewOfMissingContentIsNotFoundAndNotStored() {
        UUID user = UUID.randomUUID();
        UUID missingWine = UUID.randomUUID();
        UUID missingRoute = UUID.randomUUID();

        assertThatThrownBy(() -> handler.execute(new RecordContentViewCommand(user, ContentKind.WINE, missingWine)))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining(missingWine.toString());
        assertThatThrownBy(() -> handler.execute(new RecordContentViewCommand(user, ContentKind.ROUTE, missingRoute)))
                .isInstanceOf(EntityNotFoundException.class);
        verifyNoInteractions(views);
    }

    /** A missing event or winery is not found under its own entity name and nothing is stored (#556). */
    @Test
    void aViewOfAMissingEventOrWineryNamesTheEntityAndIsNotStored() {
        UUID user = UUID.randomUUID();
        UUID missingEvent = UUID.randomUUID();
        UUID missingWinery = UUID.randomUUID();

        assertThatThrownBy(() -> handler.execute(new RecordContentViewCommand(user, ContentKind.EVENT, missingEvent)))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Event not found with id: " + missingEvent);
        assertThatThrownBy(() -> handler.execute(new RecordContentViewCommand(user, ContentKind.WINERY, missingWinery)))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Winery not found with id: " + missingWinery);
        verify(content).exists(ContentKind.EVENT, missingEvent);
        verify(content).exists(ContentKind.WINERY, missingWinery);
        verifyNoInteractions(views);
    }

    @Test
    void aViewNeedsItsUserKindAndContent() {
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> new RecordContentViewCommand(null, ContentKind.ROUTE, id))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new RecordContentViewCommand(id, null, id))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new RecordContentViewCommand(id, ContentKind.EVENT, null))
                .isInstanceOf(NullPointerException.class);
    }
}
