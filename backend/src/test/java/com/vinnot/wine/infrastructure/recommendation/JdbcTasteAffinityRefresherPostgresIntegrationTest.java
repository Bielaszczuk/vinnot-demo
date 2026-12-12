package com.vinnot.wine.infrastructure.recommendation;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

/** #556: one member's taste affinities refreshed on demand against the real schema. */
@Testcontainers(disabledWithoutDocker = true)
class JdbcTasteAffinityRefresherPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");
    private static final Instant NIGHT = Instant.parse("2026-11-10T03:40:00Z");
    private static final MovableClock CLOCK = new MovableClock();
    private static JdbcTemplate jdbc;
    private static DriverManagerDataSource source;
    private static JdbcTasteAffinityStore store;
    private static JdbcTasteAffinityRefresher refresher;
    private static TransactionTemplate transaction;

    @BeforeAll
    static void migrate() {
        source = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(source).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(source);
        DataSourceTransactionManager transactions = new DataSourceTransactionManager(source);
        store = new JdbcTasteAffinityStore(jdbc);
        refresher = new JdbcTasteAffinityRefresher(jdbc, transactions, CLOCK);
        transaction = new TransactionTemplate(transactions);
    }

    @BeforeEach
    void noRatings() {
        jdbc.update("DELETE FROM reviews");
        jdbc.update("DELETE FROM cellar_wines");
        jdbc.update("DELETE FROM user_taste_affinities");
        CLOCK.now = NIGHT.plusSeconds(3_600);
    }

    @Test
    void aNewMemberGetsTheRowsTheNightlyRecomputeWouldStoreAndNobodyElseIsTouched() {
        UUID newcomer = user(), other = user();
        UUID malbec = wine("RED", "[\"Malbec\"]"), blend = wine("RED", "[\"Malbec\", \"Syrah\"]");
        UUID torrontes = wine("WHITE", "[\"Torrontés\"]");
        review(newcomer, malbec, "4.5", "APPROVED", NIGHT.plusSeconds(60));
        review(newcomer, blend, "3.5", "PENDING", NIGHT.plusSeconds(60));
        cellar(newcomer, torrontes, "5.0", NIGHT.plusSeconds(60));
        review(other, malbec, "2.0", "APPROVED", NIGHT.plusSeconds(60));

        refresher.refreshIfStale(newcomer);

        List<Map<String, Object>> refreshed = affinities(newcomer);
        assertThat(refreshed).containsExactlyInAnyOrder(
                row("GRAPE", "malbec", "Malbec", "4.00", 2),
                row("GRAPE", "syrah", "Syrah", "3.50", 1),
                row("GRAPE", "torrontés", "Torrontés", "5.00", 1),
                row("TYPE", "RED", "RED", "4.00", 2),
                row("TYPE", "WHITE", "WHITE", "5.00", 1));
        assertThat(computedAt(newcomer)).isEqualTo(CLOCK.now);
        assertThat(affinities(other)).isEmpty();

        transaction.executeWithoutResult(status -> store.recompute(NIGHT.plusSeconds(7_200)));
        assertThat(affinities(newcomer)).as("the nightly definition").containsExactlyInAnyOrderElementsOf(refreshed);
    }

    @Test
    void unchangedRatingsWriteNothingAndANewOrEditedRatingRefreshesTheMember() {
        UUID member = user();
        UUID malbec = wine("RED", "[\"Malbec\"]"), torrontes = wine("WHITE", "[\"Torrontés\"]");
        review(member, malbec, "4.0", "APPROVED", NIGHT.minusSeconds(60));
        transaction.executeWithoutResult(status -> store.recompute(NIGHT));

        refresher.refreshIfStale(member);
        assertThat(computedAt(member)).as("fresh rows are left as they were").isEqualTo(NIGHT);

        cellar(member, torrontes, "5.0", NIGHT.plusSeconds(60));
        refresher.refreshIfStale(member);
        assertThat(affinities(member)).contains(row("TYPE", "WHITE", "WHITE", "5.00", 1));
        assertThat(computedAt(member)).isEqualTo(CLOCK.now);

        CLOCK.now = CLOCK.now.plusSeconds(600);
        jdbc.update("UPDATE reviews SET rating=2.0, updated_at=? WHERE user_id=?",
                Timestamp.from(CLOCK.now.minusSeconds(1)), member);
        refresher.refreshIfStale(member);
        assertThat(affinities(member)).contains(row("TYPE", "RED", "RED", "2.00", 1));
    }

    @Test
    void aMemberWhoseEntriesCarryNoRatingIsNeverRewrittenOnRead() {
        UUID member = user();
        cellar(member, wine("RED", "[\"Malbec\"]"), null, NIGHT.plusSeconds(60));
        review(member, wine("WHITE", "[\"Torrontés\"]"), "4.0", "REJECTED", NIGHT.plusSeconds(60));
        JdbcTemplate counting = spy(new JdbcTemplate(source));
        JdbcTasteAffinityRefresher observed =
                new JdbcTasteAffinityRefresher(counting, new DataSourceTransactionManager(source), CLOCK);

        observed.refreshIfStale(member);
        observed.refreshIfStale(member);

        assertThat(affinities(member)).isEmpty();
        verify(counting, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void theRefreshSkipsWhileTheNightlyRecomputeOrAnotherRefreshOfTheMemberHoldsItsLock() throws SQLException {
        UUID member = user();
        review(member, wine("ROSE", "[\"Pinot Noir\"]"), "3.0", "APPROVED", NIGHT.plusSeconds(60));

        refreshWhileHolding(member, "SELECT pg_advisory_xact_lock(?, ?)", JdbcTasteAffinityStore.LOCK_NAMESPACE,
                JdbcTasteAffinityStore.WRITE_LOCK_KEY);
        assertThat(affinities(member)).as("the nightly recompute is replacing the table").isEmpty();

        refreshWhileHolding(member, "SELECT pg_advisory_xact_lock(?, hashtext(?))",
                JdbcTasteAffinityRefresher.MEMBER_LOCK_NAMESPACE, member.toString());
        assertThat(affinities(member)).as("another refresh of the member is running").isEmpty();

        refresher.refreshIfStale(member);
        assertThat(affinities(member)).containsExactlyInAnyOrder(row("GRAPE", "pinot noir", "Pinot Noir", "3.00", 1),
                row("TYPE", "ROSE", "ROSE", "3.00", 1));
    }

    @Test
    void refreshesOfDifferentMembersDoNotBlockEachOther() throws SQLException {
        UUID member = user();
        review(member, wine("RED", "[]"), "4.0", "APPROVED", NIGHT.plusSeconds(60));
        try (Connection other = source.getConnection()) {
            other.setAutoCommit(false);
            try (var lock = other.prepareStatement("SELECT pg_advisory_xact_lock_shared(?, ?)")) {
                lock.setInt(1, JdbcTasteAffinityStore.LOCK_NAMESPACE);
                lock.setInt(2, JdbcTasteAffinityStore.WRITE_LOCK_KEY);
                lock.execute();
            }
            refresher.refreshIfStale(member);
            assertThat(affinities(member)).containsExactly(row("TYPE", "RED", "RED", "4.00", 1));
            other.rollback();
        }
    }

    private static void refreshWhileHolding(UUID member, String sql, int namespace, Object key) throws SQLException {
        try (Connection other = source.getConnection()) {
            other.setAutoCommit(false);
            try (var lock = other.prepareStatement(sql)) {
                lock.setInt(1, namespace);
                lock.setObject(2, key);
                lock.execute();
            }
            refresher.refreshIfStale(member);
            other.rollback();
        }
    }

    private static Map<String, Object> row(String kind, String value, String label, String score, int ratedWines) {
        return Map.of("kind", kind, "value", value, "label", label, "score", new BigDecimal(score), "rated_wines", ratedWines);
    }

    private static List<Map<String, Object>> affinities(UUID user) {
        return jdbc.queryForList("SELECT kind, value, label, score, rated_wines FROM user_taste_affinities WHERE user_id=?", user);
    }

    private static Instant computedAt(UUID user) {
        return jdbc.queryForObject("SELECT max(computed_at) FROM user_taste_affinities WHERE user_id=?", Timestamp.class, user)
                .toInstant();
    }

    private static UUID wine(String type, String grapes) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO wines(id,name,wine_type,grapes) VALUES (?,?,?,?::jsonb)", id, "Wine " + id, type, grapes);
        return id;
    }

    private static void review(UUID user, UUID wine, String rating, String status, Instant at) {
        jdbc.update("INSERT INTO reviews(id,wine_id,user_id,rating,publication_status,created_at,updated_at)"
                + " VALUES (?,?,?,?,?,?,?)", UUID.randomUUID(), wine, user, new BigDecimal(rating), status,
                Timestamp.from(at), Timestamp.from(at));
    }

    private static void cellar(UUID user, UUID wine, String rating, Instant at) {
        jdbc.update("INSERT INTO cellar_wines(id,user_id,wine_id,rating_decimal,created_at,updated_at) VALUES (?,?,?,?,?,?)",
                UUID.randomUUID(), user, wine, rating == null ? null : new BigDecimal(rating), Timestamp.from(at), Timestamp.from(at));
    }

    private static UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,username,email,password,first_name,last_name) VALUES (?,?,?,'fixture','Test','Member')",
                id, "user-" + id, id + "@example.invalid");
        return id;
    }

    private static final class MovableClock extends Clock {
        private Instant now = NIGHT;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
