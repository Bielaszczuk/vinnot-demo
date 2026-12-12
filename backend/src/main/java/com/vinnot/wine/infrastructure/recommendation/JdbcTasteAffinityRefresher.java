package com.vinnot.wine.infrastructure.recommendation;

import com.vinnot.community.application.port.out.TasteAffinityRefreshPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;

/**
 * Refreshes one member's affinities on demand (#556). When a review or cellar entry of the member changed after their
 * rows were computed, it recomputes only that member's rows, from their own ratings, with the definition the nightly
 * recompute uses; otherwise a read costs one indexed per-member check and no write. A deleted rating moves no
 * timestamp, and a review committed with an {@code updated_at} before this refresh's {@code computed_at} but after its
 * snapshot keeps the rows stale; the nightly recompute reflects both. It runs in its own short transaction and skips the refresh, leaving
 * the stored rows, while the nightly recompute holds the write lock or another refresh of the same member is running.
 */
@Component
public class JdbcTasteAffinityRefresher implements TasteAffinityRefreshPort {
    private static final Logger LOGGER = LoggerFactory.getLogger(JdbcTasteAffinityRefresher.class);
    /** Namespace of the per-member refresh lock, distinct from every other advisory lock of the application. */
    static final int MEMBER_LOCK_NAMESPACE = 405_307;
    /**
     * Whether a review or a cellar entry of the member changed after their affinities were computed, or the member
     * has no affinities yet and an entry that yields one (a review that is not rejected, a rated cellar entry), the
     * same rule {@link JdbcTasteAffinityStore#affinities} applies. Entries that yield no rows never make a member
     * without rows stale, so their reads write nothing. Domain changes, moderation included, move {@code updated_at}
     * forward; each branch is one probe of the {@code (user_id, updated_at)} indexes (V97).
     */
    private static final String STALE = """
            SELECT CASE WHEN s.computed_at IS NULL THEN
                    EXISTS (SELECT 1 FROM reviews r WHERE r.user_id = m.id AND r.publication_status <> 'REJECTED')
                    OR EXISTS (SELECT 1 FROM cellar_wines c WHERE c.user_id = m.id AND c.rating_decimal IS NOT NULL)
                ELSE
                    EXISTS (SELECT 1 FROM reviews r WHERE r.user_id = m.id AND r.updated_at > s.computed_at)
                    OR EXISTS (SELECT 1 FROM cellar_wines c WHERE c.user_id = m.id AND c.updated_at > s.computed_at)
                END
            FROM (VALUES (?::uuid)) m(id)
            CROSS JOIN LATERAL (SELECT max(computed_at) AS computed_at
                                FROM user_taste_affinities WHERE user_id = m.id) s
            """;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final Clock clock;

    @Autowired
    public JdbcTasteAffinityRefresher(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
        this(jdbc, transactions, Clock.systemUTC());
    }

    JdbcTasteAffinityRefresher(JdbcTemplate jdbc, PlatformTransactionManager transactions, Clock clock) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactions);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    @Override
    public void refreshIfStale(UUID userId) {
        try {
            transaction.executeWithoutResult(status -> refresh(userId));
        } catch (RuntimeException failure) {
            // Any failure, a pool timeout that keeps the transaction from starting included, leaves the stored rows:
            // the read that asked for the refresh never fails because of it.
            LOGGER.warn("Could not refresh the taste affinities of {}; the stored ones stay", userId, failure);
        }
    }

    private void refresh(UUID userId) {
        if (!tryLock("SELECT pg_try_advisory_xact_lock_shared(?, ?)", JdbcTasteAffinityStore.LOCK_NAMESPACE,
                JdbcTasteAffinityStore.WRITE_LOCK_KEY)
                || !tryLock("SELECT pg_try_advisory_xact_lock(?, hashtext(?))", MEMBER_LOCK_NAMESPACE,
                        userId.toString())) {
            return;
        }
        Boolean stale = jdbc.queryForObject(STALE, Boolean.class, userId);
        if (!Boolean.TRUE.equals(stale)) {
            return;
        }
        jdbc.update("DELETE FROM user_taste_affinities WHERE user_id = ?", userId);
        jdbc.update(JdbcTasteAffinityStore.affinities(true) + JdbcTasteAffinityStore.INSERT, userId, userId,
                Timestamp.from(clock.instant()));
    }

    private boolean tryLock(String sql, Object... keys) {
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, keys));
    }
}
