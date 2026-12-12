package com.vinnot.event.application.query.handler;

import com.vinnot.event.application.port.out.EventRepositoryPort;
import com.vinnot.event.application.query.model.GetEventByIdQuery;
import com.vinnot.event.domain.model.Event;
import com.vinnot.event.domain.valueobject.EventDateRange;
import com.vinnot.event.domain.valueobject.EventType;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import com.vinnot.shared.domain.valueobject.ResourceReader;
import com.vinnot.user.application.port.out.UserRepositoryPort;
import com.vinnot.user.domain.model.User;
import com.vinnot.user.domain.valueobject.Email;
import com.vinnot.user.domain.valueobject.Password;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class GetEventByIdQueryHandlerTest {
    @Test
    void draftIsPrivateWhilePublishedHistoricalDetailsRemainAccessible() {
        var repository = mock(EventRepositoryPort.class);
        var event = Event.create("Tasting", EventType.TASTING,
                EventDateRange.of(Instant.now().plusSeconds(1000), Instant.now().plusSeconds(2000)), UUID.randomUUID());
        when(repository.findById(event.getId())).thenReturn(Optional.of(event));
        var handler = new GetEventByIdQueryHandler(repository, mock(UserRepositoryPort.class));
        var publicQuery = new GetEventByIdQuery(event.getId());
        assertThatThrownBy(() -> handler.execute(publicQuery)).isInstanceOf(EntityNotFoundException.class);
        assertThatThrownBy(() -> handler.execute(new GetEventByIdQuery(event.getId(), new ResourceReader(UUID.randomUUID(), false))))
                .isInstanceOf(EntityNotFoundException.class);
        assertThat(handler.execute(new GetEventByIdQuery(event.getId(), ResourceReader.staff())).id()).isEqualTo(event.getId());
        assertThat(handler.execute(new GetEventByIdQuery(event.getId(), new ResourceReader(event.getOrganizerId(), false))).id()).isEqualTo(event.getId());
        event.publish();
        assertThat(handler.execute(publicQuery).id()).isEqualTo(event.getId());
        event.cancel();
        assertThat(handler.execute(publicQuery).id()).isEqualTo(event.getId());
    }

    @Test
    void detailsSayWhetherTheEventHasAPublicPageSoClientsOnlyOfferShareThen() {
        var repository = mock(EventRepositoryPort.class);
        var handler = new GetEventByIdQueryHandler(repository, mock(UserRepositoryPort.class));
        var neverPublished = event(repository);
        var organizer = new ResourceReader(neverPublished.getOrganizerId(), false);
        assertThat(handler.execute(new GetEventByIdQuery(neverPublished.getId(), organizer)).publiclyVisible()).isFalse();
        neverPublished.cancel();
        assertThat(handler.execute(new GetEventByIdQuery(neverPublished.getId(), organizer)).publiclyVisible())
                .as("cancelled straight from draft").isFalse();
        var published = event(repository);
        published.publish();
        assertThat(handler.execute(new GetEventByIdQuery(published.getId())).publiclyVisible()).isTrue();
        published.cancel();
        assertThat(handler.execute(new GetEventByIdQuery(published.getId())).publiclyVisible()).isTrue();
    }

    @Test
    void detailsNameTheOrganizerAndKeepWebsiteAndHeldCapacity() {
        var repository = mock(EventRepositoryPort.class);
        var users = mock(UserRepositoryPort.class);
        var handler = new GetEventByIdQueryHandler(repository, users);
        var named = User.create("cellar-club", Email.of("club@vinnot.com"), Password.fromHash("hash"), "Ana", "Paz");
        var unnamed = User.create("bodega-sur", Email.of("sur@vinnot.com"), Password.fromHash("hash"), "", "");
        var event = Event.create("Tasting", EventType.TASTING,
                EventDateRange.of(Instant.now().plusSeconds(1000), Instant.now().plusSeconds(2000)), named.getId());
        event.updateContactInfo("club@vinnot.com", null, "https://club.example");
        event.updateCapacity(4);
        event.publish();
        event.holdAttendees(4);
        when(repository.findById(event.getId())).thenReturn(Optional.of(event));
        when(users.findById(named.getId())).thenReturn(Optional.of(named));
        var details = handler.execute(new GetEventByIdQuery(event.getId()));
        assertThat(details.organizerName()).isEqualTo("Ana Paz");
        assertThat(details.websiteUrl()).isEqualTo("https://club.example");
        assertThat(details.heldAttendees()).isEqualTo(4);
        assertThat(details.currentAttendees()).isZero();
        assertThat(details.availableSpots()).isZero();
        assertThat(details.isAvailable()).isFalse();
        when(users.findById(named.getId())).thenReturn(Optional.of(unnamed));
        assertThat(handler.execute(new GetEventByIdQuery(event.getId())).organizerName()).isEqualTo("bodega-sur");
        when(users.findById(named.getId())).thenReturn(Optional.empty());
        assertThat(handler.execute(new GetEventByIdQuery(event.getId())).organizerName()).isNull();
    }

    private static Event event(EventRepositoryPort repository) {
        var event = Event.create("Tasting", EventType.TASTING,
                EventDateRange.of(Instant.now().plusSeconds(1000), Instant.now().plusSeconds(2000)), UUID.randomUUID());
        when(repository.findById(event.getId())).thenReturn(Optional.of(event));
        return event;
    }
}
