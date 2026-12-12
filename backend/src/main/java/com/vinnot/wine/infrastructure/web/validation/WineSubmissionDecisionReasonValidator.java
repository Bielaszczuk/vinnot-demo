package com.vinnot.wine.infrastructure.web.validation;

import com.vinnot.wine.domain.model.WineSubmissionDecision;
import com.vinnot.wine.domain.model.WineSubmissionReviewReasonCode;
import com.vinnot.wine.infrastructure.web.request.WineSubmissionDecisionRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Objects;

/** Checks {@link WineSubmissionDecisionReason} and reports every failure on the {@code reasonCode} field. */
public class WineSubmissionDecisionReasonValidator
        implements ConstraintValidator<WineSubmissionDecisionReason, WineSubmissionDecisionRequest> {
    private static final String FIELD = "reasonCode";

    @Override
    public boolean isValid(WineSubmissionDecisionRequest request, ConstraintValidatorContext context) {
        if (Objects.isNull(request)) {
            return true;
        }
        if (!hasText(request.getReasonCode())) {
            return hasText(request.getReason()) || reject(context, "must not be blank");
        }
        if (!WineSubmissionReviewReasonCode.isKnown(request.getReasonCode())) {
            return reject(context, "must be one of " + WineSubmissionReviewReasonCode.CODES);
        }
        WineSubmissionDecision decision = request.getDecision();
        return Objects.isNull(decision)
                || WineSubmissionReviewReasonCode.fromCode(request.getReasonCode()).explains(decision)
                || reject(context, "must be one of " + WineSubmissionReviewReasonCode.codesFor(decision));
    }

    private static boolean reject(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addPropertyNode(FIELD).addConstraintViolation();
        return false;
    }

    private static boolean hasText(String value) {
        return Objects.nonNull(value) && !value.isBlank();
    }
}
