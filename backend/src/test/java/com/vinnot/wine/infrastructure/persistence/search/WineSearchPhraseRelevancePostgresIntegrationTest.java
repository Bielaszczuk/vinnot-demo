package com.vinnot.wine.infrastructure.persistence.search;

import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSearchRefinement;
import com.vinnot.wine.application.service.WineLabelImagePublicationService;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.infrastructure.persistence.adapter.WinePersistenceAdapter;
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
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A catalog text search scores the candidates its tier read; a candidate whose wine or winery text holds the whole
 * search as consecutive words scores above the ones holding only its words (#556). "val de flores" used to list
 * "Branco" (Quinta de Valflores) and "Campo de Flores" before the two Val de Flores wines, which sorted by name.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({WinePersistenceAdapter.class, WineSearchNativeRepository.class, WineLabelImagePublicationService.class})
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class WineSearchPhraseRelevancePostgresIntegrationTest {

    private static final int PAGE_SIZE = 20;

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withCommand("postgres", "-c", "fsync=off", "-c", "max_connections=30");

    private static boolean seeded;

    @Autowired
    private WineRepositoryPort wineRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    /** The "val de flores" case of the real catalog: partial matches whose names sort before the real ones. */
    @BeforeEach
    void seedTheCatalogOnce() {
        if (seeded) {
            return;
        }
        insertWine("Vino Tinto", "Val De Flores", "RED");
        insertWine("Val de Flores Single Vineyard Malbec", "Rolland", "RED");
        insertWine("Branco", "Quinta de Valflores", "WHITE");
        insertWine("Campo de Flores Blanco Seco", "Navalon", "WHITE");
        insertWine("Alto Valle de las Flores", "Bodega Andina", "RED");
        insertWine("Flores del Valle Silvestre", "Gouguenheim", "RED");
        jdbcTemplate.execute("VACUUM ANALYZE");
        seeded = true;
    }

    @Test
    void theWholePhraseRanksBeforeWinesHoldingOnlyItsWords() {
        List<Wine> page = search("val de flores", null, WineSearchRefinement.none());

        assertThat(names(page).subList(0, 2))
                .containsExactlyInAnyOrder("Vino Tinto", "Val de Flores Single Vineyard Malbec");
        assertThat(names(page)).hasSize(6);
    }

    @Test
    void aFilteredSearchRanksTheWholePhraseFirstToo() {
        List<Wine> page = search("val de flores", "RED", WineSearchRefinement.none());

        assertThat(names(page).subList(0, 2))
                .containsExactlyInAnyOrder("Vino Tinto", "Val de Flores Single Vineyard Malbec");
        assertThat(names(page)).hasSize(4);
    }

    @Test
    void anExplicitNameOrderKeepsTheNameOrder() {
        List<Wine> page = search("val de flores", null, new WineSearchRefinement(
                null, null, null, null, null, WineSearchRefinement.SortField.NAME, false));

        assertThat(names(page)).containsExactly("Alto Valle de las Flores", "Branco", "Campo de Flores Blanco Seco",
                "Flores del Valle Silvestre", "Val de Flores Single Vineyard Malbec", "Vino Tinto");
    }

    private void insertWine(String name, String winery, String type) {
        jdbcTemplate.update("""
                INSERT INTO wineries (id, name, is_active)
                SELECT gen_random_uuid(), ?, true WHERE NOT EXISTS (SELECT 1 FROM wineries WHERE name = ?)
                """, winery, winery);
        jdbcTemplate.update("""
                INSERT INTO wines (id, name, wine_type, is_active, winery_id)
                VALUES (gen_random_uuid(), ?, ?, true, (SELECT id FROM wineries WHERE name = ?))
                """, name, type, winery);
    }

    private List<Wine> search(String text, String type, WineSearchRefinement refinement) {
        return wineRepository.searchAdvanced(text, type, null, null, null, null, PageQuery.of(0, PAGE_SIZE), false,
                refinement).content();
    }

    private static List<String> names(List<Wine> wines) {
        return wines.stream().map(Wine::getName).toList();
    }
}
