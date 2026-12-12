package com.vinnot.marketing.infrastructure.persistence;

import com.vinnot.marketing.domain.model.PostReview;
import com.vinnot.marketing.domain.model.SocialPost;
import com.vinnot.marketing.domain.model.SocialPostStatus;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #556 QW5-16, V99: a rejection stores its preset reason code and the optional detail of OTHER; a row rejected before
 * V99 keeps the text the reviewer typed, with no detail, and nothing is rewritten.
 */
@Testcontainers(disabledWithoutDocker = true)
class SocialRejectReasonPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");
    private static final Instant NOW = Instant.parse("2026-11-02T12:00:00Z").truncatedTo(ChronoUnit.SECONDS);
    private static final Instant SLOT = Instant.parse("2026-11-07T22:00:00Z");
    private static final String COPY = """
            {"es": {"hook": "Hola", "slides": [{"title": "Uno", "body": "a"}, {"title": "Dos", "body": "b"}, {"title": "Tres", "body": "c"}],
             "caption": "Texto", "hashtags": ["#vinnot", "#a", "#b", "#c", "#d"], "altText": "Alt", "cta": "¿Y tú?"}}
            """;
    private static JdbcTemplate jdbc;
    private static JdbcSocialPostRepository posts;
    private int slots;

    @BeforeAll
    static void migrate() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(dataSource);
        posts = new JdbcSocialPostRepository(jdbc, new ObjectMapper());
    }

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM social_posts");
        jdbc.update("DELETE FROM user_roles");
        jdbc.update("DELETE FROM users");
    }

    @Test
    void aRejectionStoresItsCodeAndTheDetailOfOtherAndAPresetCodeHasNoDetail() {
        UUID reviewer = user();
        SocialPost other = posts.findById(insert(null, null)).orElseThrow();
        other.reject(reviewer, "OTHER", "Habla de pizza.", NOW);
        posts.saveIfStatus(other, SocialPostStatus.PENDING_APPROVAL);
        SocialPost tone = posts.findById(insert(null, null)).orElseThrow();
        tone.reject(reviewer, "off_tone", null, NOW);
        posts.save(tone);

        assertThat(posts.findById(other.id()).orElseThrow().review()).isEqualTo(new PostReview(reviewer, NOW, "OTHER", null, "Habla de pizza."));
        assertThat(column(other.id())).isEqualTo("OTHER|Habla de pizza.");
        assertThat(posts.findById(tone.id()).orElseThrow().review()).isEqualTo(new PostReview(reviewer, NOW, "OFF_TONE", null, null));
        assertThat(column(tone.id())).isEqualTo("OFF_TONE|null");
    }

    @Test
    void aRowRejectedBeforeV99KeepsItsTextWithoutADetailAndSavesBackUnchanged() {
        UUID reviewer = user();
        UUID id = insert(reviewer, "El texto es muy largo y habla de empanadas");

        SocialPost stored = posts.findById(id).orElseThrow();
        assertThat(stored.status()).isEqualTo(SocialPostStatus.REJECTED);
        assertThat(stored.review()).isEqualTo(new PostReview(reviewer, NOW, "El texto es muy largo y habla de empanadas", null, null));

        posts.save(stored);
        assertThat(column(id)).isEqualTo("El texto es muy largo y habla de empanadas|null");
    }

    private static String column(UUID id) {
        return jdbc.queryForObject("SELECT review_reason || '|' || COALESCE(review_reason_detail, 'null') FROM social_posts WHERE id = ?",
                String.class, id);
    }

    /** A pending post, or a rejected one with the reason as V78 to V98 stored it when {@code reviewer} is given. */
    private UUID insert(UUID reviewer, String reason) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO social_posts (id, status, scheduled_for, pillar_code, copy, generation, reviewed_by, reviewed_at, review_reason,
                    created_at, updated_at)
                VALUES (?, ?, ?, 'CURIOUS_FACT', CAST(? AS jsonb), CAST('{"attempts": 1}' AS jsonb), ?, ?, ?, ?, ?)
                """, id, Objects.isNull(reviewer) ? "PENDING_APPROVAL" : "REJECTED", Timestamp.from(SLOT.plus(++slots, ChronoUnit.DAYS)),
                COPY, reviewer, Objects.isNull(reviewer) ? null : Timestamp.from(NOW), reason, Timestamp.from(NOW), Timestamp.from(NOW));
        return id;
    }

    private static UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, username, password, first_name, last_name, preferred_language, email_verified)
                VALUES (?, ?, ?, 'hash', 'A', 'B', 'es', true)
                """, id, "reviewer-" + id + "@vinnot.test", "reviewer-" + id);
        return id;
    }
}
