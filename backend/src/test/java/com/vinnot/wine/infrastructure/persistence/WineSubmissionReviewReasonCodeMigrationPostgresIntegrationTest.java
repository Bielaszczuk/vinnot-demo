package com.vinnot.wine.infrastructure.persistence;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V101 turns a moderator's decision reason stored as a preset's es or en label into its code, only where the status
 * shows which decision wrote it, and leaves free text, automatic reasons and ambiguous rows as they were.
 */
@Testcontainers(disabledWithoutDocker = true)
class WineSubmissionReviewReasonCodeMigrationPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Test
    void presetLabelsBecomeCodesAndEveryOtherReasonStaysAsItWas() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        var jdbc = new JdbcTemplate(dataSource);
        flyway(dataSource, "100").migrate();
        UUID submitter = user(jdbc);
        UUID moderator = user(jdbc);

        UUID approvedEs = submission(jdbc, submitter, moderator, "APPROVED", "Datos verificados con la etiqueta");
        UUID approvedEn = submission(jdbc, submitter, moderator, "APPROVED", "New wine for the catalog");
        UUID mergedEs = submission(jdbc, submitter, moderator, "DUPLICATE", "Es el mismo vino con otro nombre");
        UUID mergedEn = submission(jdbc, submitter, moderator, "DUPLICATE", "This wine is already in the catalog");
        UUID rejectedEs = submission(jdbc, submitter, moderator, "REJECTED", "La foto no corresponde a un vino");
        UUID rejectedEn = submission(jdbc, submitter, moderator, "REJECTED", "Inappropriate content");
        UUID rejectedDuplicate = submission(jdbc, submitter, moderator, "REJECTED", "Esta propuesta ya fue enviada");
        UUID correctionsEs = submission(jdbc, submitter, moderator, "CHANGES_REQUESTED", "Faltan datos del vino");
        UUID correctionsEn = submission(jdbc, submitter, moderator, "CHANGES_REQUESTED", "The label photo is hard to read");
        UUID correctionsWrong = submission(jdbc, submitter, moderator, "CHANGES_REQUESTED",
                "Algunos datos no coinciden con la etiqueta");
        UUID freeText = submission(jdbc, submitter, moderator, "REJECTED", "Es un vermut, no un vino");
        UUID presetOnOtherStatus = submission(jdbc, submitter, moderator, "REJECTED", "Faltan datos del vino");
        UUID automatic = submission(jdbc, submitter, null, "REJECTED", "La foto no corresponde a un vino");
        UUID automaticApproved = submission(jdbc, submitter, null, "APPROVED", "Automatically approved");
        UUID withoutReason = submission(jdbc, submitter, moderator, "REJECTED", null);
        UUID spacedUpperCase = submission(jdbc, submitter, moderator, "REJECTED", "  THE PHOTO IS NOT OF A WINE ");
        Map<String, Object> updatedBefore = updatedAt(jdbc);
        int effectsBefore = effects(jdbc);

        flyway(dataSource, "101").migrate();

        // The text stays, so apps that only read reviewReason keep showing it.
        assertThat(reason(jdbc, approvedEs)).isEqualTo("VERIFIED_LABEL|Datos verificados con la etiqueta");
        assertThat(reason(jdbc, approvedEn)).isEqualTo("NEW_TO_CATALOG|New wine for the catalog");
        assertThat(reason(jdbc, mergedEs)).isEqualTo("SAME_WINE_OTHER_NAME|Es el mismo vino con otro nombre");
        assertThat(reason(jdbc, mergedEn)).isEqualTo("ALREADY_IN_CATALOG|This wine is already in the catalog");
        assertThat(reason(jdbc, rejectedEs)).isEqualTo("NOT_A_WINE|La foto no corresponde a un vino");
        assertThat(reason(jdbc, rejectedEn)).isEqualTo("INAPPROPRIATE|Inappropriate content");
        assertThat(reason(jdbc, rejectedDuplicate)).isEqualTo("DUPLICATE_SUBMISSION|Esta propuesta ya fue enviada");
        assertThat(reason(jdbc, correctionsEs)).isEqualTo("MISSING_DETAILS|Faltan datos del vino");
        assertThat(reason(jdbc, correctionsEn)).isEqualTo("LABEL_UNREADABLE|The label photo is hard to read");
        assertThat(reason(jdbc, correctionsWrong)).isEqualTo("WRONG_DETAILS|Algunos datos no coinciden con la etiqueta");
        assertThat(reason(jdbc, spacedUpperCase)).as("matched ignoring case and surrounding spaces")
                .isEqualTo("NOT_A_WINE|  THE PHOTO IS NOT OF A WINE ");
        assertThat(reason(jdbc, freeText)).as("free text stays").isEqualTo("|Es un vermut, no un vino");
        assertThat(reason(jdbc, presetOnOtherStatus)).as("a corrections preset on a rejection is ambiguous")
                .isEqualTo("|Faltan datos del vino");
        assertThat(reason(jdbc, automatic)).as("only a moderator's decision converts")
                .isEqualTo("|La foto no corresponde a un vino");
        assertThat(reason(jdbc, automaticApproved)).isEqualTo("|Automatically approved");
        assertThat(reason(jdbc, withoutReason)).isEqualTo("|");
        assertThat(updatedAt(jdbc)).as("no row looks changed").isEqualTo(updatedBefore);
        assertThat(effects(jdbc)).as("no notice is queued").isEqualTo(effectsBefore);
        assertThatThrownBy(() -> jdbc.update("UPDATE wine_submissions SET review_reason_code='STORM' WHERE id=?", freeText))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Flyway flyway(DriverManagerDataSource dataSource, String target) {
        return Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target(target).load();
    }

    private static String reason(JdbcTemplate jdbc, UUID submission) {
        return jdbc.queryForObject("SELECT coalesce(review_reason_code,'') || '|' || coalesce(review_reason,'') "
                + "FROM wine_submissions WHERE id=?", String.class, submission);
    }

    private static int effects(JdbcTemplate jdbc) {
        return jdbc.queryForObject("SELECT count(*) FROM external_effects", Integer.class);
    }

    private static Map<String, Object> updatedAt(JdbcTemplate jdbc) {
        return jdbc.queryForMap("SELECT string_agg(id || ':' || updated_at, ',' ORDER BY id) AS updated FROM wine_submissions");
    }

    private static UUID user(JdbcTemplate jdbc) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,username,email,password,first_name,last_name) VALUES (?,?,?,'fixture','Test','Member')",
                id, "user-" + id, id + "@example.invalid");
        return id;
    }

    private static UUID submission(JdbcTemplate jdbc, UUID submitter, UUID reviewer, String status, String reason) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO wine_submissions(id,submitted_by,wine_name,winery_name,status,review_reason,reviewed_by,
                    created_at,updated_at) VALUES (?,?,'Reserva','Bodega',?,?,?,now()-interval '2 days',now()-interval '1 day')
                """, id, submitter, status, reason, reviewer);
        return id;
    }
}
