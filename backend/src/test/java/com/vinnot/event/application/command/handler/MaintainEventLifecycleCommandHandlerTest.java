package com.vinnot.event.application.command.handler;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.vinnot.event.application.port.out.EventRegistrationRepositoryPort;
import com.vinnot.event.application.port.out.EventRepositoryPort;
import com.vinnot.event.domain.model.Event;
import com.vinnot.event.domain.model.EventRegistration;
import com.vinnot.event.domain.valueobject.EventDateRange;
import com.vinnot.event.domain.valueobject.EventRegistrationStatus;
import com.vinnot.event.domain.valueobject.EventType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import com.vinnot.shared.domain.exception.DomainException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import com.vinnot.event.application.service.EventHoldExpirationService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintainEventLifecycleCommandHandlerTest {

    @Mock
    private EventRepositoryPort eventRepository;
    @Mock
    private EventRegistrationRepositoryPort registrationRepository;

    @Test
    void completesPastEventsAndReleasesExpiredRegistrationHolds() {
        Instant now = Instant.now();
        Event event = publishedEvent();
        EventRegistration registration = paidRegistration(event.getId());
        event.holdAttendees(registration.getAttendeeCount());
        registration.approvePaid(now.minus(1, ChronoUnit.MINUTES));
        when(registrationRepository.findExpiredHolds(now, 200))
                .thenReturn(List.of(registration));
        when(registrationRepository.findByIdForUpdate(registration.getId()))
                .thenReturn(Optional.of(registration));
        when(eventRepository.findByIdForUpdate(event.getId()))
                .thenReturn(Optional.of(event));

        handler().execute(now);

        assertThat(registration.getStatus()).isEqualTo(EventRegistrationStatus.EXPIRED);
        assertThat(event.getCapacity().getHeldAttendees()).isZero();
        assertThat(event.getCapacity().getAvailableSpots()).isEqualTo(10);
        verify(eventRepository).completeExpiredEvents(now);
        verify(eventRepository).save(event);
        verify(registrationRepository).save(registration);
    }

    @Test
    void ignoresStaleCandidatesAndExpiresOrphanedRegistrationHolds() {
        Instant now = Instant.now();
        Event event = publishedEvent();
        EventRegistration missing = paidRegistration(event.getId());
        EventRegistration noLongerExpired = paidRegistration(event.getId());
        EventRegistration orphaned = paidRegistration(event.getId());
        noLongerExpired.approvePaid(now.plus(1, ChronoUnit.HOURS));
        orphaned.approvePaid(now.minus(1, ChronoUnit.MINUTES));
        when(registrationRepository.findExpiredHolds(now, 200))
                .thenReturn(List.of(missing, noLongerExpired, orphaned));
        when(registrationRepository.findByIdForUpdate(missing.getId()))
                .thenReturn(Optional.empty());
        when(registrationRepository.findByIdForUpdate(noLongerExpired.getId()))
                .thenReturn(Optional.of(noLongerExpired));
        when(registrationRepository.findByIdForUpdate(orphaned.getId()))
                .thenReturn(Optional.of(orphaned));
        when(eventRepository.findByIdForUpdate(orphaned.getEventId()))
                .thenReturn(Optional.empty());

        handler().execute(now);

        assertThat(orphaned.getStatus()).isEqualTo(EventRegistrationStatus.EXPIRED);
        assertThat(noLongerExpired.getStatus())
                .isEqualTo(EventRegistrationStatus.AWAITING_PAYMENT);
        verify(registrationRepository).save(orphaned);
    }

    @Test
    void oneFailingHoldIsLoggedAndTheRestOfTheBatchStillExpires() {
        Instant now = Instant.now();
        UUID eventId = UUID.randomUUID();
        EventRegistration broken = paidRegistration(eventId);
        EventRegistration unexpected = paidRegistration(eventId);
        EventRegistration healthy = paidRegistration(eventId);
        var expirations = mock(EventHoldExpirationService.class);
        when(registrationRepository.findExpiredHolds(now, 200)).thenReturn(List.of(broken, unexpected, healthy));
        doThrow(new DomainException("INVALID_CAPACITY_RELEASE", "Held capacity is lower than requested release"))
                .when(expirations).expire(broken, now);
        doThrow(new IllegalStateException("database unavailable")).when(expirations).expire(unexpected, now);
        Logger logger = (Logger) LoggerFactory.getLogger(MaintainEventLifecycleCommandHandler.class);
        var logs = new ListAppender<ILoggingEvent>();
        logs.start();
        logger.addAppender(logs);
        try {
            new MaintainEventLifecycleCommandHandler(eventRepository, registrationRepository, expirations).execute(now);
        } finally {
            logger.detachAppender(logs);
        }

        verify(eventRepository).completeExpiredEvents(now);
        verify(expirations).expire(healthy, now);
        assertThat(logs.list).extracting(ILoggingEvent::getLevel).containsOnly(Level.WARN);
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage).containsExactly(
                "Could not expire the hold of registration " + broken.getId() + " (INVALID_CAPACITY_RELEASE); continuing",
                "Could not expire the hold of registration " + unexpected.getId() + " (IllegalStateException); continuing");
    }

    @Test
    void fiveConsecutiveInfrastructureFailuresStopTheRunWithOneErrorAndLeaveTheRestForTheNextRun() {
        Instant now = Instant.now();
        UUID eventId = UUID.randomUUID();
        List<EventRegistration> holds = IntStream.range(0, 8).mapToObj(index -> paidRegistration(eventId)).toList();
        var expirations = mock(EventHoldExpirationService.class);
        when(registrationRepository.findExpiredHolds(now, 200)).thenReturn(holds);
        // The first row works; then the database goes away.
        doAnswer(invocation -> {
            if (invocation.getArgument(0) != holds.getFirst()) {
                throw new IllegalStateException("connection pool exhausted");
            }
            return null;
        }).when(expirations).expire(any(), eq(now));
        Logger logger = (Logger) LoggerFactory.getLogger(MaintainEventLifecycleCommandHandler.class);
        var logs = new ListAppender<ILoggingEvent>();
        logs.start();
        logger.addAppender(logs);
        try {
            new MaintainEventLifecycleCommandHandler(eventRepository, registrationRepository, expirations).execute(now);
        } finally {
            logger.detachAppender(logs);
        }

        verify(expirations, times(6)).expire(any(), eq(now));
        verify(expirations, never()).expire(holds.get(6), now);
        verify(expirations, never()).expire(holds.get(7), now);
        assertThat(logs.list).filteredOn(event -> event.getLevel() == Level.ERROR)
                .extracting(ILoggingEvent::getFormattedMessage).containsExactly(
                        "Stopped expiring holds after 5 consecutive failures (IllegalStateException); "
                                + "2 holds are left for the next run");
        assertThat(logs.list).filteredOn(event -> event.getLevel() == Level.WARN).hasSize(4);
    }

    @Test
    void holdsThatBreakABusinessRuleDoNotStopTheRun() {
        Instant now = Instant.now();
        UUID eventId = UUID.randomUUID();
        List<EventRegistration> broken = IntStream.range(0, 6).mapToObj(index -> paidRegistration(eventId)).toList();
        EventRegistration healthy = paidRegistration(eventId);
        var expirations = mock(EventHoldExpirationService.class);
        when(registrationRepository.findExpiredHolds(now, 200))
                .thenReturn(Stream.concat(broken.stream(), Stream.of(healthy)).toList());
        doAnswer(invocation -> {
            if (broken.contains(invocation.<EventRegistration>getArgument(0))) {
                throw new DomainException("INVALID_CAPACITY_RELEASE", "Held capacity is lower than requested release");
            }
            return null;
        }).when(expirations).expire(any(), eq(now));
        Logger logger = (Logger) LoggerFactory.getLogger(MaintainEventLifecycleCommandHandler.class);
        var logs = new ListAppender<ILoggingEvent>();
        logs.start();
        logger.addAppender(logs);
        try {
            new MaintainEventLifecycleCommandHandler(eventRepository, registrationRepository, expirations).execute(now);
        } finally {
            logger.detachAppender(logs);
        }

        verify(expirations).expire(healthy, now);
        assertThat(logs.list).extracting(ILoggingEvent::getLevel).containsOnly(Level.WARN).hasSize(6);
    }

    private MaintainEventLifecycleCommandHandler handler() {
        return new MaintainEventLifecycleCommandHandler(
                eventRepository,
                registrationRepository,
                new EventHoldExpirationService(eventRepository, registrationRepository));
    }

    private Event publishedEvent() {
        Instant start = Instant.now().plus(3, ChronoUnit.DAYS);
        Event event = Event.create(
                "Lifecycle tasting",
                EventType.TASTING,
                EventDateRange.of(start, start.plus(2, ChronoUnit.HOURS)),
                UUID.randomUUID());
        event.updateCapacity(10);
        event.publish();
        return event;
    }

    private EventRegistration paidRegistration(UUID eventId) {
        return EventRegistration.request(
                eventId,
                UUID.randomUUID(),
                3,
                "Wine Guest",
                "guest@vinnot.com",
                null,
                null,
                List.of(),
                "ARS",
                new BigDecimal("30000"));
    }
}
