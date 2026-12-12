package com.vinnot.admin.infrastructure.web.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A cancellation reason code in an administrative request, one of {@code EventCancellationReason}, ignoring case and
 * surrounding spaces. A missing code is valid and means the preselected default. An unknown code fails validation, so
 * the error names the field.
 */
@Documented
@Constraint(validatedBy = AdminCancellationReasonCodeValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminCancellationReasonCode {
    /** Replaced by the validator with the list of accepted codes. */
    String message() default "must be a known cancellation reason";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
