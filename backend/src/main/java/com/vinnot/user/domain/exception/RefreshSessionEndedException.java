package com.vinnot.user.domain.exception;

import com.vinnot.shared.domain.exception.BusinessRuleViolationException;

/**
 * The presented refresh token can never refresh again: it is unknown, expired, ended by sign-out, a password change
 * or a ban, belongs to an older session version, or its account can no longer refresh. Unlike a rotated token that is
 * still live, which may be a parallel refresh that just lost the race, the browser can safely drop its cookie (#556).
 * The code and HTTP status stay those of a plain {@link BusinessRuleViolationException}.
 */
public class RefreshSessionEndedException extends BusinessRuleViolationException {

    public RefreshSessionEndedException(String code, String message) {
        super(code, message);
    }
}
