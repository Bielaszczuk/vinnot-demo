package com.vinnot.event.application.port.out;

import java.util.Optional;
import java.util.UUID;

/** The provider outcome of a registration's latest payment attempt, so a declined card can be told apart from a wait. */
public interface RegistrationPaymentAttemptReader {
    /**
     * The provider status ({@code PENDING}, {@code APPROVED}, {@code REJECTED}, {@code CANCELLED}, {@code REFUNDED},
     * {@code CHARGED_BACK} or {@code IN_MEDIATION}) of the latest observed payment; empty when none was observed.
     */
    Optional<String> lastAttemptStatus(UUID registrationId);
}
