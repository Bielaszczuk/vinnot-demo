package com.vinnot.event.domain.valueobject;

import com.vinnot.shared.domain.exception.DomainException;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/** Why an organizer cancelled an event. Chosen from a list; {@link #UNFORESEEN_CIRCUMSTANCES} is preselected. */
public enum EventCancellationReason {
    UNFORESEEN_CIRCUMSTANCES,
    SCHEDULING_CONFLICT,
    VENUE_UNAVAILABLE,
    INSUFFICIENT_ATTENDANCE,
    WEATHER,
    HEALTH_AND_SAFETY,
    OTHER;

    /** Every code, comma separated, for messages that list the accepted values. */
    public static final String CODES = Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));

    /** Whether the code names a reason, ignoring case and surrounding spaces; a missing code is no choice and valid. */
    public static boolean isAccepted(String code) {
        return Objects.isNull(code) || code.isBlank()
                || Arrays.stream(values()).anyMatch(reason -> reason.name().equals(normalize(code)));
    }

    /**
     * The reason a code names, ignoring case and surrounding spaces, or {@code null} for a missing code so the
     * preselected default applies.
     */
    public static EventCancellationReason fromCode(String code) {
        if (Objects.isNull(code) || code.isBlank()) {
            return null;
        }
        if (!isAccepted(code)) {
            throw new DomainException("INVALID_CANCELLATION_REASON", "Unknown cancellation reason; use one of " + CODES);
        }
        return valueOf(normalize(code));
    }

    private static String normalize(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }
}
