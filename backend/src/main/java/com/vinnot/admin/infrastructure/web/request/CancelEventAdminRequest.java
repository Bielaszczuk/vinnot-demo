package com.vinnot.admin.infrastructure.web.request;

import com.vinnot.admin.infrastructure.web.validation.AdminCancellationReasonCode;
import com.vinnot.event.domain.valueobject.EventCancellation;
import jakarta.validation.constraints.Size;

import java.util.Objects;

/**
 * Optional body of an administrative cancellation, with the contract of every other cancellation: {@code reasonCode}
 * is the reason; {@code reason} is its earlier name and is still read when {@code reasonCode} is missing. A missing
 * body or reason uses the preselected default; an unknown code fails validation naming its field.
 */
public record CancelEventAdminRequest(
        @AdminCancellationReasonCode String reasonCode,
        @AdminCancellationReasonCode String reason,
        @Size(max = EventCancellation.MAXIMUM_NOTE_LENGTH) String note) {
    public static EventCancellation toCancellation(CancelEventAdminRequest request) {
        return Objects.isNull(request) ? EventCancellation.unspecified()
                : EventCancellation.fromCode(request.reasonCode(), request.reason(), request.note());
    }
}
