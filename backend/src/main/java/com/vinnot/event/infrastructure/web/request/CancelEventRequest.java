package com.vinnot.event.infrastructure.web.request;

import com.vinnot.event.domain.valueobject.EventCancellation;
import com.vinnot.event.infrastructure.web.validation.EventCancellationReasonCode;
import jakarta.validation.constraints.Size;

import java.util.Objects;

/**
 * Optional body of a cancellation. {@code reasonCode} is the reason, as in every other reason input; {@code reason}
 * is its earlier name and is still read when {@code reasonCode} is missing. A missing body or reason uses the
 * preselected default; an unknown code fails validation naming its field.
 */
public record CancelEventRequest(
        @EventCancellationReasonCode String reasonCode,
        @EventCancellationReasonCode String reason,
        @Size(max = EventCancellation.MAXIMUM_NOTE_LENGTH) String note) {
    public static EventCancellation toCancellation(CancelEventRequest request) {
        return Objects.isNull(request) ? EventCancellation.unspecified()
                : EventCancellation.fromCode(request.reasonCode(), request.reason(), request.note());
    }
}
