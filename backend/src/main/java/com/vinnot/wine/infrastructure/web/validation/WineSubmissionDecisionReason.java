package com.vinnot.wine.infrastructure.web.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A wine submission decision carries a reason: {@code reasonCode}, one of {@code WineSubmissionReviewReasonCode} that
 * explains the decision (ignoring case and surrounding spaces), or the earlier free-text {@code reason}. A missing,
 * unknown or mismatched code fails validation on the {@code reasonCode} field, listing the accepted codes.
 */
@Documented
@Constraint(validatedBy = WineSubmissionDecisionReasonValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface WineSubmissionDecisionReason {
    /** Replaced by the validator with what is missing or the list of accepted codes. */
    String message() default "must be a known decision reason";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
