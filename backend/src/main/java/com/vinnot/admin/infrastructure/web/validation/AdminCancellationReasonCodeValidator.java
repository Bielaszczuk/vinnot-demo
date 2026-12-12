package com.vinnot.admin.infrastructure.web.validation;

import com.vinnot.event.domain.valueobject.EventCancellationReason;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Checks {@link AdminCancellationReasonCode} with the parsing the cancellation itself uses
 * ({@link EventCancellationReason#isAccepted}), and lists the accepted codes in the error so a client can correct the
 * value.
 */
public class AdminCancellationReasonCodeValidator
        implements ConstraintValidator<AdminCancellationReasonCode, String> {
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
