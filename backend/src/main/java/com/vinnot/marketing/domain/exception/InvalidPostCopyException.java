package com.vinnot.marketing.domain.exception;

import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.shared.domain.exception.DomainException;

import java.util.List;
import java.util.Map;

/**
 * The copy breaks a limit of {@link PostCopy}; answered as 400. A rule that names its place also answers it in
 * {@code details}: the {@code field} (for example {@code slides[2]}), a stable {@code reason} clients match, and the
 * {@code message}.
 */
public class InvalidPostCopyException extends DomainException {
    public static final String CODE = "INVALID_POST_COPY";
    /** A {@code VERSUS} slide written without both {@code spot} and {@code versusSpot}. */
    public static final String SLIDE_VERSUS_SPOTS = "SLIDE_VERSUS_SPOTS";

    public InvalidPostCopyException(String message) {
        super(CODE, message);
    }

    public InvalidPostCopyException(String field, String reason, String message) {
        super(CODE, field + ": " + message, List.of(Map.of("field", field, "reason", reason, "message", message)));
    }
}
