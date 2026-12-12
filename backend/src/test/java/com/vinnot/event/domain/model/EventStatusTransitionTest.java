package com.vinnot.event.domain.model;

import com.vinnot.event.domain.valueobject.EventDateRange;
import com.vinnot.event.domain.valueobject.EventStatus;
import com.vinnot.event.domain.valueobject.EventType;
import com.vinnot.shared.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventStatusTransitionTest {

    @Test
    void publishesDraftEventThroughManagedTransition() {
        Event event = futureEvent();

        event.transitionTo(EventStatus.PUBLISHED);

        assertThat(event.getStatus()).isEqualTo(EventStatus.PUBLISHED);
    }

    @Test
    void completedEventIsFinalForEveryManagedTransition() {
        for (EventStatus target : new EventStatus[] {
                EventStatus.DRAFT, EventStatus.PUBLISHED, EventStatus.POSTPONED, EventStatus.CANCELLED}) {
            Event event = futureEvent();
            event.publish();
            event.complete();

            assertThatThrownBy(() -> event.transitionTo(target))
                    .as("transition to %s", target)
                    .isInstanceOf(DomainException.class)
                    .extracting("code")
                    .isEqualTo(switch (target) {
                        case DRAFT -> "CANNOT_DRAFT";
                        case PUBLISHED -> "CANNOT_PUBLISH";
                        case POSTPONED -> "CANNOT_POSTPONE";
                        default -> "CANNOT_CANCEL";
                    });
            assertThat(event.getStatus()).isEqualTo(EventStatus.COMPLETED);
        }
    }

    @Test
    void postponedAndDraftEventsCanStillBePublished() {
        Event postponed = futureEvent();
        postponed.publish();
        postponed.transitionTo(EventStatus.POSTPONED);
        Event draft = futureEvent();

        postponed.transitionTo(EventStatus.PUBLISHED);
        draft.transitionTo(EventStatus.PUBLISHED);

        assertThat(postponed.getStatus()).isEqualTo(EventStatus.PUBLISHED);
        assertThat(draft.getStatus()).isEqualTo(EventStatus.PUBLISHED);
    }

    @Test
    void completesPublishedEvent() {
        Event event = futureEvent();
        event.publish();

        event.transitionTo(EventStatus.COMPLETED);

        assertThat(event.getStatus()).isEqualTo(EventStatus.COMPLETED);
    }

    @Test
    void onlyAPublishedSoldOutOrPostponedEventCanBeCompleted() {
        Event published = futureEvent();
        published.publish();
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS);
        Event soldOut = Event.builder().id(UUID.randomUUID()).organizerId(UUID.randomUUID()).title("Sold out")
                .eventType(EventType.TASTING).status(EventStatus.SOLD_OUT)
                .dateRange(EventDateRange.of(start, start.plus(2, ChronoUnit.HOURS))).build();
        Event postponed = futureEvent();
        postponed.publish();
        postponed.transitionTo(EventStatus.POSTPONED);

        for (Event event : new Event[] {published, soldOut, postponed}) {
            event.transitionTo(EventStatus.COMPLETED);
            assertThat(event.getStatus()).isEqualTo(EventStatus.COMPLETED);
        }
    }

    @Test
    void aDraftOrAlreadyCompletedEventCannotBeCompleted() {
        Event draft = futureEvent();
        Event completed = futureEvent();
        completed.publish();
        completed.complete();

        assertThatThrownBy(draft::complete)
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("CANNOT_COMPLETE");
        assertThat(draft.getStatus()).isEqualTo(EventStatus.DRAFT);
        assertThatThrownBy(completed::complete)
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("CANNOT_COMPLETE");
        assertThat(completed.getStatus()).isEqualTo(EventStatus.COMPLETED);
    }

    @Test
    void cancelledEventCannotBeCompletedAndThereforeNotRepublished() {
        Event event = futureEvent();
        event.publish();
        event.cancel();

        assertThatThrownBy(() -> event.transitionTo(EventStatus.COMPLETED))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("CANNOT_COMPLETE");
        assertThatThrownBy(() -> event.transitionTo(EventStatus.PUBLISHED))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("CANNOT_PUBLISH");
        assertThat(event.getStatus()).isEqualTo(EventStatus.CANCELLED);
    }

    @Test
    void cancelledEventStaysCancelledForEveryManagedTransition() {
        for (EventStatus target : new EventStatus[] {
                EventStatus.DRAFT, EventStatus.PUBLISHED, EventStatus.POSTPONED, EventStatus.COMPLETED}) {
            Event event = futureEvent();
            event.cancel();

            assertThatThrownBy(() -> event.transitionTo(target))
                    .as("transition to %s", target)
                    .isInstanceOf(DomainException.class);
            assertThat(event.getStatus()).isEqualTo(EventStatus.CANCELLED);
        }
    }

    @Test
    void rejectsManuallySettingCapacityDerivedSoldOutStatus() {
        Event event = futureEvent();

        assertThatThrownBy(() -> event.transitionTo(EventStatus.SOLD_OUT))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("INVALID_EVENT_STATUS");
    }

    private Event futureEvent() {
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        return Event.create(
                "Future tasting",
                EventType.TASTING,
                EventDateRange.of(start, start.plus(2, ChronoUnit.HOURS)),
                UUID.randomUUID());
    }
}
