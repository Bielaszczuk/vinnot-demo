package com.vinnot.marketing.domain.exception;

import com.vinnot.marketing.domain.model.RejectReason;
import com.vinnot.shared.domain.exception.DomainException;

/** The reason of a rejection breaks the rules of {@link RejectReason}; answered as 400. */
public class InvalidRejectReasonException extends DomainException {
    public static final String CODE = "INVALID_REJECT_REASON";

    public InvalidRejectReasonException(String message) {
        super(CODE, message);
    }
}
