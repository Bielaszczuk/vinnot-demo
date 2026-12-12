package com.vinnot.shared.domain.exception;

import java.util.List;
import java.util.Map;

public class DomainException extends RuntimeException {

    private final String code;

    private final List<Map<String, String>> details;

    /**
     * Creates a new domain exception with a message.
     *
     * @param message the error message
     */
    public DomainException(String message) {
        super(message);
        this.code = "DOMAIN_ERROR";
        this.details = List.of();
    }

    /**
     * Creates a new domain exception with a code and message.
     *
     * @param code    the error code
     * @param message the error message
     */
    public DomainException(String code, String message) {
        this(code, message, List.of());
    }

    /**
     * Creates a new domain exception that also points at what broke the rule, answered in the error's {@code details}.
     *
     * @param code    the error code
     * @param message the error message
     * @param details entries such as {@code field}, {@code reason} and {@code message}
     */
    public DomainException(String code, String message, List<Map<String, String>> details) {
        super(message);
        this.code = code;
        this.details = List.copyOf(details);
    }

    /**
     * Creates a new domain exception with a message and cause.
     *
     * @param message the error message
     * @param cause   the underlying cause
     */
    public DomainException(String message, Throwable cause) {
        super(message, cause);
        this.code = "DOMAIN_ERROR";
        this.details = List.of();
    }

    /**
     * Gets the error code.
     *
     * @return the error code
     */
    public String getCode() {
        return code;
    }

    /**
     * What broke the rule, when the rule names it; empty otherwise.
     *
     * @return the error details
     */
    public List<Map<String, String>> getDetails() {
        return details;
    }
}
