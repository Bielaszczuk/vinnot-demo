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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Offset pages of the catalog search must be stable when many wines share a name (#556): two identical requests
 * return the same page, and paging never repeats or skips a wine. A text search ranks a bounded set of candidates;
 * on a catalog larger than a quarter of {@code shared_buffers}, PostgreSQL lets a sequential scan start where the
 * previous one stopped (synchronized scans), so an unpinned candidate scan picked different wines on every request.
 * Parallel workers return the first matches of a bounded scan in arrival order, which also varies. The server here
 * runs with a tiny {@code shared_buffers}, so the seeded catalog is large enough for synchronized scans, and with
 * free parallelism, so the planner reads the candidates with parallel workers whenever it can.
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
class WineSearchStablePagesPostgresIntegrationTest {

    /** Wines named exactly "Malbec": far more than the 500 candidates a text search ranks. */
    private static final int SAME_NAME_WINES = 3_000;
    private static final int PUBLIC_WINDOW_PAGES = 25;
    private static final int PAGE_SIZE = 20;

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withCommand("postgres", "-c", "fsync=off", "-c", "shared_buffers=1MB", "-c", "max_connections=30",
                    "-c", "parallel_setup_cost=0", "-c", "parallel_tuple_cost=0",
                    "-c", "min_parallel_table_scan_size=0", "-c", "min_parallel_index_scan_size=0");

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

    /**
     * Six wineries; thousands of wines named "Malbec" spread over them (random IDs, so insertion order is not ID
     * order), "Malbec Reserva" wines, 300 "Torrontés Dulce" wines, and a few inactive "Malbec" wines for the staff
     * list. Vintages repeat, so a vintage order ties too.
     */
    @BeforeEach
    void seedACatalogOfSameNameWinesOnce() {
        if (seeded) {
            return;
        }
        jdbcTemplate.update("""
                INSERT INTO wineries (id, name, is_active)
                SELECT gen_random_uuid(), 'Bodega Pareja ' || g, true FROM generate_series(1, 6) AS g
                """);
        insertWines("'Malbec'", SAME_NAME_WINES, true);
        insertWines("'Malbec Reserva'", 1_200, true);
        insertWines("'Torrontés Dulce'", 300, true);
        insertWines("'Malbec'", 40, false);
        jdbcTemplate.execute("VACUUM ANALYZE");
        seeded = true;
    }

    private void insertWines(String nameExpression, int count, boolean active) {
        jdbcTemplate.update("""
                INSERT INTO wines (id, name, wine_type, is_active, winery_id, vintage)
                SELECT gen_random_uuid(), %s, CASE WHEN g %% 3 = 0 THEN 'WHITE' ELSE 'RED' END, ?,
                       (SELECT wy.id FROM wineries wy ORDER BY wy.name OFFSET g %% 6 LIMIT 1),
                       CASE WHEN g %% 4 = 0 THEN NULL ELSE 2018 + g %% 2 END
                FROM generate_series(1, ?) AS g
                """.formatted(nameExpression), active, count);
    }

    @Test
    void identicalTextSearchesReturnTheSamePagesAndNeverRepeatAWine() {
        assertStableWindow("malbec", WineSearchRefinement.none());
    }

    @Test
    void identicalRefinedTextSearchesInVintageOrderReturnTheSamePagesAndNeverRepeatAWine() {
        assertStableWindow("malbec", new WineSearchRefinement(
                null, null, null, null, null, WineSearchRefinement.SortField.VINTAGE, true));
    }

    @Test
    void textSearchPagesCoverEveryMatchExactlyOnceWhenTheMatchesFitTheCandidates() {
        List<UUID> first = readPages("torrontes", WineSearchRefinement.none(), 7, 300 / 7 + 1);
        List<UUID> second = readPages("torrontes", WineSearchRefinement.none(), 7, 300 / 7 + 1);

        assertThat(first).containsExactlyElementsOf(second).doesNotHaveDuplicates();
        assertThat(first).containsExactlyInAnyOrderElementsOf(jdbcTemplate.queryForList(
                "SELECT id FROM wines WHERE is_active AND name = 'Torrontés Dulce'", UUID.class));
    }

    @Test
    void searchWithoutTextOrdersWinesOfTheSameNameById() {
        for (int page = 0; page < 3; page++) {
            assertThat(ids(wineRepository.searchAdvanced(null, null, null, null, null, null,
                    PageQuery.of(page, PAGE_SIZE), false).content()))
                    .containsExactlyElementsOf(jdbcTemplate.queryForList(
                            "SELECT id FROM wines WHERE is_active ORDER BY name, id OFFSET ? LIMIT ?",
                            UUID.class, page * PAGE_SIZE, PAGE_SIZE));
        }
    }

    @Test
    void filteredSearchWithoutTextOrdersWinesOfTheSameNameById() {
        for (int page = 0; page < 3; page++) {
            assertThat(ids(wineRepository.searchAdvanced(null, "RED", null, null, null, null,
                    PageQuery.of(page, PAGE_SIZE), false).content()))
                    .containsExactlyElementsOf(jdbcTemplate.queryForList(
                            "SELECT id FROM wines WHERE is_active AND wine_type = 'RED' ORDER BY name, id "
                                    + "OFFSET ? LIMIT ?", UUID.class, page * PAGE_SIZE, PAGE_SIZE));
        }
    }

    @Test
    void staffListWithoutTextOrdersWinesOfTheSameNameById() {
        for (int page = 0; page < 3; page++) {
            assertThat(ids(wineRepository.searchAdvanced(null, null, null, null, null, null,
                    PageQuery.of(page, PAGE_SIZE), true).content()))
                    .containsExactlyElementsOf(jdbcTemplate.queryForList(
                            "SELECT id FROM wines ORDER BY name, id OFFSET ? LIMIT ?",
                            UUID.class, page * PAGE_SIZE, PAGE_SIZE));
        }
    }

    /** Every page of the public window, read twice: the same wines in the same order, each wine once. */
    private void assertStableWindow(String text, WineSearchRefinement refinement) {
        for (int page = 0; page < 3; page++) {
            assertThat(ids(search(text, refinement, page, PAGE_SIZE)))
                    .as("page %d read twice", page)
                    .containsExactlyElementsOf(ids(search(text, refinement, page, PAGE_SIZE)));
        }
        List<UUID> first = readPages(text, refinement, PAGE_SIZE, PUBLIC_WINDOW_PAGES);
        List<UUID> second = readPages(text, refinement, PAGE_SIZE, PUBLIC_WINDOW_PAGES);

        assertThat(first).hasSize(PUBLIC_WINDOW_PAGES * PAGE_SIZE).doesNotHaveDuplicates();
        assertThat(first).containsExactlyElementsOf(second);
        assertThat(jdbcTemplate.queryForList("SELECT name FROM wines WHERE is_active", String.class))
                .contains("Malbec", "Malbec Reserva");
        assertThat(new HashSet<>(jdbcTemplate.queryForList(
                "SELECT id FROM wines WHERE is_active AND name LIKE 'Malbec%'", UUID.class)))
                .containsAll(first);
    }

    private List<UUID> readPages(String text, WineSearchRefinement refinement, int size, int pages) {
        List<UUID> all = new ArrayList<>();
        for (int page = 0; page < pages; page++) {
            List<Wine> content = search(text, refinement, page, size);
            all.addAll(ids(content));
            if (content.size() < size) {
                break;
            }
        }
        return all;
    }

    private List<Wine> search(String text, WineSearchRefinement refinement, int page, int size) {
        return wineRepository.searchAdvanced(text, null, null, null, null, null, PageQuery.of(page, size), false,
                refinement).content();
    }

    private static List<UUID> ids(List<Wine> wines) {
        return wines.stream().map(Wine::getId).toList();
    }
}
