package com.vinnot.event.infrastructure.persistence;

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
 * V98 turns the organizer notes that were stored as display text into reason codes where the text can only have
 * come from a preset, and leaves every other note as it was, without notifying anyone.
 */
@Testcontainers(disabledWithoutDocker = true)
class OrganizerNoteCodeMigrationPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Test
    void presetTextsBecomeCodesAndOtherNotesStayAsTheyWere() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        var jdbc = new JdbcTemplate(dataSource);
        flyway(dataSource, "93").migrate();
        UUID event = event(jdbc, user(jdbc));

        UUID automatic = registration(jdbc, event, "WAITLISTED", "The requested group exceeds currently available capacity");
        UUID automaticThenCancelled = registration(jdbc, event, "CANCELLED", "The requested group exceeds currently available capacity");
        UUID rejectedFullEs = registration(jdbc, event, "REJECTED", "No quedan lugares disponibles");
        UUID rejectedFullEn = registration(jdbc, event, "REJECTED", "No spots are left");
        UUID rejectedRequirements = registration(jdbc, event, "REJECTED", "La inscripción no cumple los requisitos del evento");
        UUID rejectedDuplicate = registration(jdbc, event, "REJECTED", "Another registration with these details already exists");
        UUID waitlistedFull = registration(jdbc, event, "WAITLISTED", "El cupo está completo por ahora");
        UUID waitlistedConfirming = registration(jdbc, event, "WAITLISTED", "We are confirming availability");
        UUID rejectedFreeText = registration(jdbc, event, "REJECTED", "Sin lugar para menores");
        UUID waitlistTextOnRejected = registration(jdbc, event, "REJECTED", "The event is full for now");
        UUID presetThenCancelled = registration(jdbc, event, "CANCELLED", "No spots are left");
        UUID approvedNote = registration(jdbc, event, "CONFIRMED", "Te esperamos a las 19");
        UUID withoutNote = registration(jdbc, event, "CONFIRMED", null);
        int effectsBefore = effects(jdbc);
        Map<String, Object> versionsBefore = versions(jdbc);

        flyway(dataSource, "98").migrate();

        assertThat(note(jdbc, automatic)).isEqualTo("GROUP_EXCEEDS_CAPACITY|");
        assertThat(note(jdbc, automaticThenCancelled)).as("written only by the server").isEqualTo("GROUP_EXCEEDS_CAPACITY|");
        assertThat(note(jdbc, rejectedFullEs)).isEqualTo("EVENT_FULL|");
        assertThat(note(jdbc, rejectedFullEn)).isEqualTo("EVENT_FULL|");
        assertThat(note(jdbc, rejectedRequirements)).isEqualTo("REQUIREMENTS_NOT_MET|");
        assertThat(note(jdbc, rejectedDuplicate)).isEqualTo("DUPLICATE_REGISTRATION|");
        assertThat(note(jdbc, waitlistedFull)).isEqualTo("EVENT_FULL|");
        assertThat(note(jdbc, waitlistedConfirming)).isEqualTo("CONFIRMING_AVAILABILITY|");
        assertThat(note(jdbc, rejectedFreeText)).as("free text stays").isEqualTo("|Sin lugar para menores");
        assertThat(note(jdbc, waitlistTextOnRejected)).as("a waitlist preset on a rejected row is ambiguous")
                .isEqualTo("|The event is full for now");
        assertThat(note(jdbc, presetThenCancelled)).as("the status no longer tells which preset it was")
                .isEqualTo("|No spots are left");
        assertThat(note(jdbc, approvedNote)).isEqualTo("|Te esperamos a las 19");
        assertThat(note(jdbc, withoutNote)).isEqualTo("|");
        assertThat(effects(jdbc)).as("no notice is queued").isEqualTo(effectsBefore);
        assertThat(versions(jdbc)).as("no notification version moves").isEqualTo(versionsBefore);
        assertThatThrownBy(() -> jdbc.update("UPDATE event_registrations SET organizer_note_code='STORM' WHERE id=?", withoutNote))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Flyway flyway(DriverManagerDataSource dataSource, String target) {
        return Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target(target).load();
    }

    private static String note(JdbcTemplate jdbc, UUID registration) {
        return jdbc.queryForObject("SELECT coalesce(organizer_note_code,'') || '|' || coalesce(organizer_note,'') "
                + "FROM event_registrations WHERE id=?", String.class, registration);
    }

    private static int effects(JdbcTemplate jdbc) {
        return jdbc.queryForObject("SELECT count(*) FROM external_effects", Integer.class);
    }

    private static Map<String, Object> versions(JdbcTemplate jdbc) {
        return jdbc.queryForMap("SELECT string_agg(id || ':' || notification_version, ',' ORDER BY id) AS versions "
                + "FROM event_registrations");
    }

    private static UUID user(JdbcTemplate jdbc) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,username,email,password,first_name,last_name) VALUES (?,?,?,'fixture','Test','Member')",
                id, "user-" + id, id + "@example.invalid");
        return id;
    }

    private static UUID event(JdbcTemplate jdbc, UUID organizer) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO events(id,title,event_type,start_date,end_date,organizer_id,status)
                VALUES (?,'Tasting','TASTING',now()+interval '2 days',now()+interval '3 days',?,'PUBLISHED')
                """, id, organizer);
        return id;
    }

    private static UUID registration(JdbcTemplate jdbc, UUID event, String status, String note) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO event_registrations(id,event_id,user_id,attendee_count,status,payment_status,currency,
                    organizer_note,created_at,updated_at) VALUES (?,?,?,1,?,'NOT_REQUIRED','ARS',?,now(),now())
                """, id, event, user(jdbc), status, note);
        return id;
    }
}
