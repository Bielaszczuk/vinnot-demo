package com.vinnot.event.application.query.handler;

import com.vinnot.event.application.port.in.GetEventByIdUseCase;
import com.vinnot.event.application.port.out.EventRepositoryPort;
import com.vinnot.event.application.query.model.GetEventByIdQuery;
import com.vinnot.event.application.query.response.EventDetailsResponse;
import com.vinnot.event.domain.model.Event;
import com.vinnot.shared.domain.exception.EntityNotFoundException;
import com.vinnot.user.application.port.out.UserRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetEventByIdQueryHandler implements GetEventByIdUseCase {

    private final EventRepositoryPort eventRepository;
    private final UserRepositoryPort userRepository;

    @Override
    @Transactional(readOnly = true)
    public EventDetailsResponse execute(GetEventByIdQuery query) {
        Event event = eventRepository.findById(query.eventId())
                .filter(value -> query.reader().mayRead(value.isPubliclyVisible(), value.getOrganizerId()))
                .orElseThrow(() -> new EntityNotFoundException("Event", query.eventId()));

        String organizerName = userRepository.findById(event.getOrganizerId())
                .map(organizer -> organizer.getFullName().isBlank() ? organizer.getUsername() : organizer.getFullName())
                .orElse(null);
        return EventDetailsResponse.fromDomain(event, organizerName);
    }
}
