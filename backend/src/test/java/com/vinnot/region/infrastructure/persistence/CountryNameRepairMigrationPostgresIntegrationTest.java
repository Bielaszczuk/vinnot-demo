package com.vinnot.region.infrastructure.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V95 names the country the catalog import stored as its ISO code (#556): Madagascar showed as "MG", sorted after
 * Mauricio. The migration runs again here over a row written after Flyway, the way the import left it.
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
class CountryNameRepairMigrationPostgresIntegrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void namesMadagascarAndLeavesEveryOtherCountryAsItWas() {
        jdbcTemplate.update("DELETE FROM countries WHERE code = 'mg'");
        jdbcTemplate.update("INSERT INTO countries (id, code, name) VALUES (gen_random_uuid(), 'mg', 'MG')");
        List<Map<String, Object>> others = otherCountries();

        runMigration();
        runMigration();

        assertThat(jdbcTemplate.queryForObject("SELECT name FROM countries WHERE code = 'mg'", String.class))
                .isEqualTo("Madagascar");
        assertThat(otherCountries()).isEqualTo(others);
    }

    private List<Map<String, Object>> otherCountries() {
        return jdbcTemplate.queryForList("SELECT id, code, name FROM countries WHERE code <> 'mg' ORDER BY code");
    }

    private void runMigration() {
        try (InputStream migration = new ClassPathResource(
                "db/migration/V95__name_countries_imported_by_code.sql").getInputStream()) {
            jdbcTemplate.execute(new String(migration.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }
}
