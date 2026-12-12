package com.vinnot.event.application.query.handler;

import com.vinnot.event.application.port.in.GetMyEventRegistrationUseCase;
import com.vinnot.event.application.port.out.EventRegistrationRepositoryPort;
import com.vinnot.event.application.port.out.EventRepositoryPort;
import com.vinnot.event.application.port.out.RegistrationPaymentAttemptReader;
import com.vinnot.event.application.query.model.GetMyEventRegistrationQuery;
import com.vinnot.event.application.query.response.EventRegistrationResponse;
import com.vinnot.event.application.service.EventContactActionUrl;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetMyEventRegistrationQueryHandler
        implements GetMyEventRegistrationUseCase {

    private final EventRegistrationRepositoryPort registrationRepository;
    private final EventRepositoryPort eventRepository;
    private final RegistrationPaymentAttemptReader paymentAttempts;

    @Override
    @Transactional(readOnly = true)
    public EventRegistrationResponse execute(GetMyEventRegistrationQuery query) {
        return registrationRepository
                .findByEventIdAndUserId(query.eventId(), query.userId())
                .map(registration -> EventRegistrationResponse.fromDomain(registration, eventRepository
                        .findById(registration.getEventId())
                        .map(event -> EventContactActionUrl.of(event, registration))
                        .orElse(null))
                        .withLastPaymentAttemptStatus(paymentAttempts.lastAttemptStatus(registration.getId())
                                .orElse(null)))
                .orElseThrow(() -> new EntityNotFoundException(
                        "EventRegistration", query.eventId()));
    }
}
