package com.vinnot.wine.infrastructure.persistence;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * V108-V110 (#568, #567): the unverified pending suggestions of the knowledge-only lookups are dropped while reviewed
 * ones stay, and the new altitude and composition columns refuse impossible values.
 */
@Testcontainers(disabledWithoutDocker = true)
class VerifiedCatalogSuggestionsMigrationPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Test
    void dropsUnverifiedPendingSuggestionsKeepsReviewedOnesAndGuardsTheNewColumns() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        var jdbc = new JdbcTemplate(dataSource);
        flyway(dataSource, "107").migrate();
        UUID wine = UUID.randomUUID();
        jdbc.update("INSERT INTO wines(id,name,wine_type,is_active) VALUES (?,'Piedra Parada','RED',true)", wine);
        UUID pending = suggestion(jdbc, wine, "GRAPES", "Pinot Noir", "PENDING");
        UUID approved = suggestion(jdbc, wine, "REGION", "Chubut", "APPROVED");
        UUID rejected = suggestion(jdbc, wine, "COUNTRY", "Argentina", "REJECTED");

        flyway(dataSource, "110").migrate();

        assertThat(count(jdbc, pending)).as("the unverified pending suggestion is dropped").isZero();
        assertThat(count(jdbc, approved)).isOne();
        assertThat(count(jdbc, rejected)).isOne();
        assertThat(jdbc.queryForObject("SELECT sources::text FROM wine_catalog_suggestions WHERE id=?", String.class,
                approved)).isEqualTo("[]");
        jdbc.update("INSERT INTO wine_catalog_suggestions(id,wine_id,field,proposed_value,proposed_altitude_min_m,"
                + "proposed_altitude_max_m,sources) VALUES (?,?,'ALTITUDE','300-400 m',300,400,"
                + "'[{\"url\":\"https://a.example.com\"}]')", UUID.randomUUID(), wine);
        jdbc.update("UPDATE wines SET grape_composition='[{\"grape\":\"Merlot\",\"percent\":70}]',"
                + "vineyard_altitude_min_m=300, vineyard_altitude_max_m=300 WHERE id=?", wine);
        assertThatThrownBy(() -> jdbc.update("UPDATE wines SET vineyard_altitude_min_m=500, vineyard_altitude_max_m=400 "
                + "WHERE id=?", wine)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE wines SET vineyard_altitude_max_m=NULL WHERE id=?", wine))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE wines SET grape_composition='{}' WHERE id=?", wine))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE regions SET altitude_min_m=900, altitude_max_m=1700, "
                + "altitude_typical_m=2000 WHERE id=(SELECT id FROM regions LIMIT 1)"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.update("UPDATE regions SET altitude_min_m=900, altitude_max_m=1700, altitude_typical_m=1100, "
                + "altitude_sources='[]' WHERE id=(SELECT id FROM regions LIMIT 1)")).isOne();
    }

    private static Flyway flyway(DriverManagerDataSource dataSource, String target) {
        return Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target(target).load();
    }

    private static UUID suggestion(JdbcTemplate jdbc, UUID wine, String field, String value, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO wine_catalog_suggestions(id,wine_id,field,proposed_value,confidence,status) "
                + "VALUES (?,?,?,?,'HIGH',?)", id, wine, field, value, status);
        return id;
    }

    private static int count(JdbcTemplate jdbc, UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM wine_catalog_suggestions WHERE id=?", Integer.class, id);
    }
}
