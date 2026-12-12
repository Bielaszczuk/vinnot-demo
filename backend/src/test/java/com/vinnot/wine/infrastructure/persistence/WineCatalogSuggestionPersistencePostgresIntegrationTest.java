package com.vinnot.wine.infrastructure.persistence;

import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.wine.domain.model.WineCatalogSuggestion;
import com.vinnot.wine.domain.model.WineCatalogSuggestionConfidence;
import com.vinnot.wine.domain.model.WineCatalogSuggestionField;
import com.vinnot.wine.domain.model.WineCatalogSuggestionSource;
import com.vinnot.wine.domain.model.WineCatalogSuggestionStatus;
import com.vinnot.wine.domain.valueobject.GrapeComposition;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import com.vinnot.wine.domain.valueobject.VineyardAltitude;
import com.vinnot.wine.infrastructure.persistence.adapter.WineCatalogSuggestionPersistenceAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** One pending suggestion per wine and field, and the reviewer read model with wine and winery names (#563). */
@DataJpaTest(properties = {"spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(WineCatalogSuggestionPersistenceAdapter.class)
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class WineCatalogSuggestionPersistencePostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @Autowired WineCatalogSuggestionPersistenceAdapter adapter;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void keepsOnePendingSuggestionPerFieldAndListsItWithTheWineAndWineryCountry() {
        UUID argentina = jdbc.queryForObject("SELECT id FROM countries WHERE lower(code) = 'ar'", UUID.class);
        UUID winery = UUID.randomUUID();
        jdbc.update("INSERT INTO wineries(id,name,country_id) VALUES (?,'Famiglia Furfaro',?)", winery, argentina);
        UUID wine = UUID.randomUUID();
        jdbc.update("INSERT INTO wines(id,name,wine_type,winery_id,is_active) VALUES (?,'Gran Reserva','RED',?,true)",
                wine, winery);
        UUID reviewer = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,username,email,password,first_name,last_name) VALUES (?,?,?,'fixture','Test','Reviewer')",
                reviewer, "reviewer-" + reviewer, reviewer + "@example.invalid");

        WineCatalogSuggestion grapes = proposal(wine, WineCatalogSuggestionField.GRAPES, "Malbec");
        assertThat(adapter.savePendingIfAbsent(grapes)).isTrue();
        assertThat(adapter.savePendingIfAbsent(proposal(wine, WineCatalogSuggestionField.GRAPES, "Syrah")))
                .as("a second pending suggestion for the same field is ignored").isFalse();
        assertThat(adapter.savePendingIfAbsent(proposal(wine, WineCatalogSuggestionField.REGION, "Mendoza"))).isTrue();
        assertThat(adapter.findPendingOrRejectedFields(wine))
                .containsExactlyInAnyOrder(WineCatalogSuggestionField.GRAPES, WineCatalogSuggestionField.REGION);

        var page = adapter.findPending(PageQuery.of(0, 10));
        assertThat(page.totalElements()).isEqualTo(2);
        var first = page.content().getFirst();
        assertThat(first.id()).isEqualTo(grapes.getId());
        assertThat(first.wineName()).isEqualTo("Gran Reserva");
        assertThat(first.wineryName()).isEqualTo("Famiglia Furfaro");
        assertThat(first.countryId()).as("the winery's country when the wine has none").isEqualTo(argentina);
        assertThat(first.proposedValue()).isEqualTo("Malbec");
        assertThat(first.confidence()).isEqualTo(WineCatalogSuggestionConfidence.MEDIUM);

        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            WineCatalogSuggestion locked = adapter.findByIdForUpdate(grapes.getId()).orElseThrow();
            locked.reject(reviewer, Instant.now());
            adapter.save(locked);
        });

        assertThat(adapter.findPending(PageQuery.of(0, 10)).content()).extracting(view -> view.field())
                .containsExactly(WineCatalogSuggestionField.REGION);
        assertThat(adapter.findById(grapes.getId()).orElseThrow().status()).isEqualTo(WineCatalogSuggestionStatus.REJECTED);
        assertThat(adapter.findPendingOrRejectedFields(wine))
                .as("a rejected field is not asked again")
                .containsExactlyInAnyOrder(WineCatalogSuggestionField.GRAPES, WineCatalogSuggestionField.REGION);
    }

    /** #568: shares, the altitude range and the verified sources survive the round trip. */
    @Test
    void storesTheSharesTheAltitudeAndTheVerifiedSources() {
        UUID wine = UUID.randomUUID();
        jdbc.update("INSERT INTO wines(id,name,wine_type,is_active) VALUES (?,'Piedra Parada Red Blend','RED',true)",
                wine);
        List<WineCatalogSuggestionSource> sources = List.of(
                new WineCatalogSuggestionSource("https://www.patagonianwines.com.ar/piedra", "Piedra Parada"),
                new WineCatalogSuggestionSource("https://tienda.example.com/piedra", null));
        WineCatalogSuggestion grapes = WineCatalogSuggestion.proposeGrapes(wine, "Piedra Parada Red Blend", false,
                GrapeComposition.of(List.of(new Share("Merlot", 70), new Share("Pinot Noir", 30))), sources,
                Instant.now());
        WineCatalogSuggestion altitude = WineCatalogSuggestion.proposeAltitude(wine, VineyardAltitude.of(300, 400),
                sources.subList(0, 1), Instant.now());

        assertThat(adapter.savePendingIfAbsent(grapes)).isTrue();
        assertThat(adapter.savePendingIfAbsent(altitude)).isTrue();

        var storedGrapes = adapter.findById(grapes.getId()).orElseThrow();
        assertThat(storedGrapes.composition().shares()).containsExactly(new Share("Merlot", 70),
                new Share("Pinot Noir", 30));
        assertThat(storedGrapes.sources()).isEqualTo(sources);
        assertThat(storedGrapes.altitude()).isNull();
        assertThat(storedGrapes.confidence()).isEqualTo(WineCatalogSuggestionConfidence.HIGH);
        var storedAltitude = adapter.findById(altitude.getId()).orElseThrow();
        assertThat(storedAltitude.field()).isEqualTo(WineCatalogSuggestionField.ALTITUDE);
        assertThat(storedAltitude.altitude()).isEqualTo(VineyardAltitude.of(300, 400));
        assertThat(storedAltitude.composition()).isNull();
        assertThat(storedAltitude.confidence()).isEqualTo(WineCatalogSuggestionConfidence.MEDIUM);

        UUID reviewer = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,username,email,password,first_name,last_name) VALUES (?,?,?,'fixture','Test','Reviewer')",
                reviewer, "reviewer-" + reviewer, reviewer + "@example.invalid");
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            WineCatalogSuggestion locked = adapter.findByIdForUpdate(altitude.getId()).orElseThrow();
            assertThat(locked.getAltitude()).isEqualTo(VineyardAltitude.of(300, 400));
            assertThat(locked.getSources()).isEqualTo(sources.subList(0, 1));
            locked.approve(reviewer, Instant.now());
            adapter.save(locked);
        });
        var approved = adapter.findById(altitude.getId()).orElseThrow();
        assertThat(approved.status()).isEqualTo(WineCatalogSuggestionStatus.APPROVED);
        assertThat(approved.altitude()).isEqualTo(VineyardAltitude.of(300, 400));
        assertThat(approved.sources()).isEqualTo(sources.subList(0, 1));
        jdbc.update("DELETE FROM wine_catalog_suggestions WHERE wine_id = ?", wine);
    }

    private static WineCatalogSuggestion proposal(UUID wine, WineCatalogSuggestionField field, String value) {
        List<WineCatalogSuggestionSource> sources =
                List.of(new WineCatalogSuggestionSource("https://www.furfaro.com.ar/vinos", null));
        return field == WineCatalogSuggestionField.GRAPES
                ? WineCatalogSuggestion.proposeGrapes(wine, "Gran Reserva", false,
                        GrapeComposition.ofNames(List.of(value)), sources, Instant.now())
                : WineCatalogSuggestion.proposeName(wine, field, value, sources, Instant.now());
    }
}
