package com.vinnot.cellar.infrastructure.persistence.adapter;

import com.vinnot.cellar.application.port.out.CellarStatsQueryPort;
import com.vinnot.cellar.application.port.out.CellarStatsQueryPort.CellarStats;
import com.vinnot.cellar.application.port.out.CellarWineRepositoryPort;
import com.vinnot.cellar.infrastructure.persistence.mapper.CellarWinePersistenceMapperImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

/**
 * The cellar figures and the cellar size are aggregated by PostgreSQL instead of loading every entry and wine
 * (#556), with the figures the previous in-memory computation produced.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({JdbcCellarStatsAdapter.class, CellarWinePersistenceAdapter.class, CellarWinePersistenceMapperImpl.class})
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class JdbcCellarStatsAdapterPostgresIntegrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private CellarStatsQueryPort cellarStats;
    @Autowired
    private CellarWineRepositoryPort cellarWines;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID owner;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @BeforeEach
    void createOwner() {
        owner = user();
    }

    @Test
    void summarizesRatingsTypesWineriesAndRegionsOfTheOwnersCellarOnly() {
        UUID mendoza = region("Stats Mendoza");
        UUID catena = winery("Catena Stats", mendoza);
        UUID norton = winery("Norton Stats", region("Stats Lujan"));
        UUID blank = winery("   ", null);
        cellar(owner, wine("Malbec One", "RED", catena), "4.5");
        cellar(owner, wine("Malbec Two", "RED", catena), "2.0");
        cellar(owner, wine("Torrontes", "WHITE", norton), null);
        cellar(owner, wine("No winery", "ROSE", null), null);
        cellar(owner, wine("Blank winery", "RED", blank), "3.0");
        cellar(user(), wine("Someone else's", "SPARKLING", winery("Other Stats", region("Other Region"))), "5.0");

        CellarStats stats = cellarStats.summarize(owner);

        assertThat(stats.totalWines()).isEqualTo(5);
        assertThat(stats.ratedWines()).isEqualTo(3);
        assertThat(stats.averageRating()).isEqualTo(3.1666666666666665, offset(1e-9));
        assertThat(stats.uniqueWineries()).isEqualTo(2);
        assertThat(stats.uniqueRegions()).isEqualTo(2);
        assertThat(stats.byType()).containsExactlyInAnyOrderEntriesOf(Map.of("RED", 3, "WHITE", 1, "ROSE", 1));
        assertThat(cellarWines.countByUserId(owner)).isEqualTo(5);
    }

    @Test
    void anEmptyCellarHasZeroFigures() {
        CellarStats stats = cellarStats.summarize(owner);

        assertThat(stats).isEqualTo(new CellarStats(0, 0, 0.0, 0, 0, Map.of()));
        assertThat(cellarWines.countByUserId(owner)).isZero();
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO users (id, username, email, password, first_name, last_name, "
                + "email_verified) VALUES (?, ?, ?, 'x', 'Cellar', 'Owner', true)", id, id.toString(), id + "@cellar.test");
        return id;
    }

    private UUID region(String name) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO regions (id, name, country_id) "
                + "VALUES (?, ?, (SELECT id FROM countries ORDER BY name LIMIT 1))", id, name);
        return id;
    }

    private UUID winery(String name, UUID regionId) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO wineries (id, name, is_active, region_id) VALUES (?, ?, true, ?)",
                id, name, regionId);
        return id;
    }

    private UUID wine(String name, String type, UUID wineryId) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO wines (id, name, wine_type, winery_id) VALUES (?, ?, ?, ?)",
                id, name, type, wineryId);
        return id;
    }

    private void cellar(UUID userId, UUID wineId, String rating) {
        jdbcTemplate.update("INSERT INTO cellar_wines (id, user_id, wine_id, rating_decimal) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), userId, wineId, rating == null ? null : new BigDecimal(rating));
    }
}
