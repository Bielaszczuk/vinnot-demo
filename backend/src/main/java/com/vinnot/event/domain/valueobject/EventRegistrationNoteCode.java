package com.vinnot.event.domain.valueobject;

import com.vinnot.shared.domain.exception.DomainException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Why an organizer rejected or waitlisted a registration, stored as a code that clients translate for whoever reads
 * it. {@link #EVENT_FULL} explains both actions, with the wording of the action the registration's status shows.
 * {@link #GROUP_EXCEEDS_CAPACITY} is the reason the system gives when a request does not fit the free spots.
 */
public enum EventRegistrationNoteCode {
    EVENT_FULL(true, true),
    REQUIREMENTS_NOT_MET(true, false),
    DUPLICATE_REGISTRATION(true, false),
    CONFIRMING_AVAILABILITY(false, true),
    GROUP_EXCEEDS_CAPACITY(false, true);

    /** Every code, comma separated, for messages that list the accepted values. */
    public static final String CODES = Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));

    private final boolean explainsRejection;
    private final boolean explainsWaitlist;

    EventRegistrationNoteCode(boolean explainsRejection, boolean explainsWaitlist) {
        this.explainsRejection = explainsRejection;
        this.explainsWaitlist = explainsWaitlist;
    }

    public boolean explainsRejection() {
        return explainsRejection;
    }

    public boolean explainsWaitlist() {
        return explainsWaitlist;
    }

    /** The code a client sent, ignoring case and surrounding spaces; {@code null} when it sent none. */
    public static EventRegistrationNoteCode fromCode(String code) {
        if (Objects.isNull(code) || code.isBlank()) {
            return null;
        }
        String normalized = code.strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(value -> value.name().equals(normalized)).findFirst()
                .orElseThrow(() -> new DomainException("INVALID_ORGANIZER_NOTE_CODE",
                        "Unknown organizer reason; use one of " + CODES));
    }
}
