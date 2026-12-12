package com.vinnot.event.infrastructure.web.validation;

import com.vinnot.event.domain.valueobject.EventCancellationReason;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Checks {@link EventCancellationReasonCode} with the same parsing the cancellation uses, and lists the accepted codes
 * in the error so a client can correct the value.
 */
public class EventCancellationReasonCodeValidator implements ConstraintValidator<EventCancellationReasonCode, String> {
    @Override
    public boolean isValid(String code, ConstraintValidatorContext context) {
        if (EventCancellationReason.isAccepted(code)) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("must be one of " + EventCancellationReason.CODES)
                .addConstraintViolation();
        return false;
    }
}
