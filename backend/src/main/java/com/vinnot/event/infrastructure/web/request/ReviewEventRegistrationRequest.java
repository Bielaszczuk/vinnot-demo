package com.vinnot.event.infrastructure.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code organizerNoteCode} is a preset reason for REJECT or WAITLIST (see {@code EventRegistrationNoteCode});
 * {@code organizerNote} is optional free text, shown as written.
 */
public record ReviewEventRegistrationRequest(
        @NotBlank String action,
        String paymentMethod,
        @Size(max = 1000) String organizerNote,
        @Size(max = 40) String organizerNoteCode
) {
}
