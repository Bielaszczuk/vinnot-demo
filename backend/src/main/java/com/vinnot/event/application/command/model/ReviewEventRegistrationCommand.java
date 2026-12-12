package com.vinnot.event.application.command.model;

import com.vinnot.event.domain.valueobject.EventPaymentMethod;
import com.vinnot.event.domain.valueobject.EventRegistrationAction;
import com.vinnot.event.domain.valueobject.EventRegistrationNoteCode;

import java.util.UUID;

/**
 * @param organizerNoteCode the organizer's preset reason for a rejection or a waitlist, or {@code null}
 * @param organizerNote     optional free text, shown as written
 */
public record ReviewEventRegistrationCommand(
        UUID eventId,
        UUID registrationId,
        UUID requestingUserId,
        boolean isAdmin,
        EventRegistrationAction action,
        EventPaymentMethod paymentMethod,
        EventRegistrationNoteCode organizerNoteCode,
        String organizerNote
) {
    /** A review without a preset reason. */
    public ReviewEventRegistrationCommand(
            UUID eventId,
            UUID registrationId,
            UUID requestingUserId,
            boolean isAdmin,
            EventRegistrationAction action,
            EventPaymentMethod paymentMethod,
            String organizerNote) {
        this(eventId, registrationId, requestingUserId, isAdmin, action, paymentMethod, null, organizerNote);
    }
}
