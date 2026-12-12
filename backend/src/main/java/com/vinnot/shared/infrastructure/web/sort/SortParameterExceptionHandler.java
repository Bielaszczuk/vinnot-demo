package com.vinnot.shared.infrastructure.web.sort;

import com.vinnot.shared.infrastructure.web.GlobalExceptionHandler.ErrorResponse;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Answers an unsupported {@code sortBy} or {@code sortDirection} with 400 and the validation code {@code E1001};
 * {@code details[0].field} names the parameter and {@code details[0].message} lists the accepted values.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SortParameterExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SortParameterExceptionHandler.class);
    static final String VALIDATION_CODE = "E1001";

    @ExceptionHandler(InvalidSortParameterException.class)
    public ResponseEntity<ErrorResponse> handleInvalidSort(InvalidSortParameterException ex,
                                                           HttpServletRequest request) {
        LOGGER.warn("Request rejected: method={} path={} status={} code={}",
                request.getMethod(), request.getRequestURI(), HttpStatus.BAD_REQUEST.value(), VALIDATION_CODE);
        List<Map<String, String>> details = List.of(Map.of(
                "field", ex.getParameter(),
                "message", "Must be one of: " + String.join(", ", ex.getAccepted())));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(Instant.now(),
                request.getRequestURI(), HttpStatus.BAD_REQUEST.value(), VALIDATION_CODE, "Validation failed",
                details));
    }
}
