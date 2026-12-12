package com.vinnot.region.infrastructure.persistence;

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

/** V106 adds the average vineyard altitude and seeds it only for real wine regions (#563 S5). */
@Testcontainers(disabledWithoutDocker = true)
class RegionAverageAltitudeMigrationPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Test
    void seedsKnownWineRegionsAndLeavesPseudoRegionsAndDispersedOnesUnknown() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        var jdbc = new JdbcTemplate(dataSource);
        flyway(dataSource, "105").migrate();
        UUID argentina = jdbc.queryForObject("SELECT id FROM countries WHERE lower(code) = 'ar'", UUID.class);
        jdbc.update("INSERT INTO regions(id,name,country_id,created_at) VALUES (?,'Wine of Argentina',?,now())",
                UUID.randomUUID(), argentina);

        flyway(dataSource, "latest").migrate();

        assertThat(altitude(jdbc, "Mendoza", "ar")).isEqualTo(900);
        assertThat(altitude(jdbc, "Valle de Uco", "ar")).isEqualTo(1150);
        assertThat(altitude(jdbc, "Valle de Cafayate", "ar")).isEqualTo(1700);
        assertThat(altitude(jdbc, "Valle de Casablanca", "cl")).isEqualTo(300);
        assertThat(altitude(jdbc, "Wine of Argentina", "ar")).as("a pseudo-region has no vineyards").isNull();
        assertThat(altitude(jdbc, "Córdoba", "ar")).as("a dispersed region keeps no average").isNull();
        assertThatThrownBy(() -> jdbc.update("UPDATE regions SET average_altitude_m = -5 WHERE name = 'Mendoza'"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Integer altitude(JdbcTemplate jdbc, String region, String countryCode) {
        return jdbc.queryForObject("""
                SELECT r.average_altitude_m FROM regions r JOIN countries c ON c.id = r.country_id
                WHERE r.name = ? AND lower(c.code) = ?
                """, Integer.class, region, countryCode);
    }

    private static Flyway flyway(DriverManagerDataSource dataSource, String target) {
        return Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target(target).load();
    }
}
