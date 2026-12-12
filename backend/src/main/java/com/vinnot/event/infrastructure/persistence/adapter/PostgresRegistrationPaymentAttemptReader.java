package com.vinnot.event.infrastructure.persistence.adapter;

import com.vinnot.event.application.port.out.RegistrationPaymentAttemptReader;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads the payment module's checkout attempts and observations directly, like the ticket reader joins them: the
 * outcome is a read-only projection for the attendee, never a payment decision.
 */
@Component
@RequiredArgsConstructor
public class PostgresRegistrationPaymentAttemptReader implements RegistrationPaymentAttemptReader {
    /**
     * Joined per registration row {@code r}: the credited payment first (a later declined duplicate never hides the one
     * that paid), then the newest provider update.
     */
    static final String LAST_ATTEMPT_JOIN = """
            LEFT JOIN LATERAL (SELECT o.status FROM payment_checkout_attempts a
                JOIN payment_observations o ON o.attempt_id=a.id WHERE a.registration_id=r.id
                ORDER BY o.credited DESC,o.provider_updated_at DESC,o.payment_id DESC LIMIT 1) last_attempt ON true
            """;

    private final JdbcTemplate jdbc;

    @Override
    public Optional<String> lastAttemptStatus(UUID registrationId) {
        return jdbc.query("SELECT last_attempt.status FROM event_registrations r " + LAST_ATTEMPT_JOIN + " WHERE r.id=?",
                (row, index) -> row.getString("status"), registrationId).stream().filter(Objects::nonNull).findFirst();
    }
}
