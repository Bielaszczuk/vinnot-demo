package com.vinnot.review.infrastructure.persistence.migration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V96 realigns wine rating aggregates with their approved reviews (#556): a wine showed rating_count 2 with three
 * approved reviews. V103 recomputes the drifted rows V96 did not select: wines without reviews whose rating_count is
 * not zero while rating_average already is. The migrations run again here over drifted rows written after Flyway,
 * and must fix exactly the drifted wines without rewriting consistent ones.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class WineRatingAggregateRecomputeMigrationPostgresIntegrationTest {

    private static final String V96 = "db/migration/V96__recompute_wine_rating_aggregates.sql";
    private static final String V103 = "db/migration/V103__recompute_missed_wine_ratings.sql";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void recomputesDriftedAggregatesFromApprovedReviewsOnly() {
        UUID undercounted = wine("Undercounted", 2, "4.75");
        review(undercounted, "5.0", "APPROVED");
        review(undercounted, "4.5", "APPROVED");
        review(undercounted, "4.0", "APPROVED");
        UUID withRejected = wine("With rejected", 2, "3.00");
        review(withRejected, "4.0", "APPROVED");
        review(withRejected, "2.0", "REJECTED");
        review(withRejected, "1.0", "PENDING");
        UUID staleWithoutReviews = wine("Stale without reviews", 1, "4.00");
        UUID roundedAverage = wine("Rounded average", 0, "0.00");
        review(roundedAverage, "4.0", "APPROVED");
        review(roundedAverage, "4.5", "APPROVED");
        review(roundedAverage, "4.5", "APPROVED");
        UUID consistent = wine("Consistent", 1, "3.50");
        review(consistent, "3.5", "APPROVED");
        UUID untouched = wine("Without reviews", 0, "0.00");
        String consistentVersion = rowVersion(consistent);
        String untouchedVersion = rowVersion(untouched);

        runMigration(V96);

        assertAggregate(undercounted, 3, "4.50");
        assertAggregate(withRejected, 1, "4.00");
        assertAggregate(staleWithoutReviews, 0, "0.00");
        assertAggregate(roundedAverage, 3, "4.33");
        assertAggregate(consistent, 1, "3.50");
        assertAggregate(untouched, 0, "0.00");
        assertThat(rowVersion(consistent)).as("a consistent wine is not rewritten").isEqualTo(consistentVersion);
        assertThat(rowVersion(untouched)).as("a wine without reviews is not rewritten").isEqualTo(untouchedVersion);
    }

    @Test
    void v103RecomputesTheDriftedCountsV96DidNotSelect() {
        UUID staleCountZeroAverage = wine("Stale count, zero average", 3, "0.00");
        UUID staleCountOnlyRejected = wine("Stale count, only rejected", 2, "0.00");
        review(staleCountOnlyRejected, "2.0", "REJECTED");
        UUID consistent = wine("Consistent after V103", 2, "4.25");
        review(consistent, "4.0", "APPROVED");
        review(consistent, "4.5", "APPROVED");
        UUID untouched = wine("Without reviews after V103", 0, "0.00");
        String consistentVersion = rowVersion(consistent);
        String untouchedVersion = rowVersion(untouched);

        runMigration(V96);
        assertAggregate(staleCountZeroAverage, 3, "0.00");
        String afterV96 = rowVersion(staleCountZeroAverage);

        runMigration(V103);

        assertAggregate(staleCountZeroAverage, 0, "0.00");
        assertAggregate(staleCountOnlyRejected, 0, "0.00");
        assertAggregate(consistent, 2, "4.25");
        assertAggregate(untouched, 0, "0.00");
        assertThat(rowVersion(staleCountZeroAverage)).isNotEqualTo(afterV96);
        assertThat(rowVersion(consistent)).as("a consistent wine is not rewritten").isEqualTo(consistentVersion);
        assertThat(rowVersion(untouched)).as("a wine without reviews is not rewritten").isEqualTo(untouchedVersion);

        String fixedVersion = rowVersion(staleCountZeroAverage);
        runMigration(V103);
        assertThat(rowVersion(staleCountZeroAverage)).as("a second run changes nothing").isEqualTo(fixedVersion);
    }

    private UUID wine(String name, int ratingCount, String ratingAverage) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO wines (id, name, wine_type, rating_count, rating_average) "
                + "VALUES (?, ?, 'RED', ?, ?)", id, name, ratingCount, new BigDecimal(ratingAverage));
        return id;
    }

    private void review(UUID wineId, String rating, String status) {
        UUID userId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO users (id, username, email, password, first_name, last_name, "
                + "email_verified) VALUES (?, ?, ?, 'x', 'Rating', 'Reviewer', true)",
                userId, userId.toString(), userId + "@reviewer.test");
        jdbcTemplate.update("INSERT INTO reviews (id, wine_id, user_id, rating, publication_status) "
                + "VALUES (?, ?, ?, ?, ?)", UUID.randomUUID(), wineId, userId, new BigDecimal(rating), status);
    }

    private void assertAggregate(UUID wineId, int ratingCount, String ratingAverage) {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT rating_count, rating_average FROM wines WHERE id = ?", wineId);
        assertThat(row.get("rating_count")).isEqualTo(ratingCount);
        assertThat((BigDecimal) row.get("rating_average")).isEqualByComparingTo(ratingAverage);
    }

    private String rowVersion(UUID wineId) {
        return jdbcTemplate.queryForObject("SELECT xmin::text FROM wines WHERE id = ?", String.class, wineId);
    }

    private void runMigration(String location) {
        String script;
        try (InputStream migration = new ClassPathResource(location).getInputStream()) {
            script = new String(migration.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> jdbcTemplate.execute(script));
    }
}
