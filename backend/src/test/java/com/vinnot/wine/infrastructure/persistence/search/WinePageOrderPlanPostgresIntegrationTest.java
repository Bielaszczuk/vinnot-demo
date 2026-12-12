package com.vinnot.wine.infrastructure.persistence.search;

import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.wine.application.port.out.WineRepositoryPort;
import com.vinnot.wine.application.port.out.WineSearchRefinement;
import com.vinnot.wine.application.service.WineLabelImagePublicationService;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.infrastructure.persistence.adapter.WinePersistenceAdapter;
import com.vinnot.shared.infrastructure.persistence.ExecutedPlanCapture;
import com.vinnot.shared.infrastructure.persistence.ExecutedPlanCapture.ExecutedPlan;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The ranking pages end their order with the wine ID, and the catalog search accepts price filters and price or
 * creation-date orders (#556). On the production catalog nearly every wine shares one creation time (the import)
 * and has no rating or price, so an index that stops before the ID, or no price index at all, makes PostgreSQL
 * read and sort the whole table. These guards seed that shape on a server with the production memory settings,
 * run the repository, and check the executed plans: each page must be read through an index within a page budget.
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
class WinePageOrderPlanPostgresIntegrationTest {

    private static final int CATALOG_SIZE = 120_000;
    /** A page read through an index touches a few hundred pages; the whole table is several thousand. */
    private static final long PAGE_BUDGET = 400;

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withCommand("postgres",
                    "-c", "shared_buffers=96MB",
                    "-c", "work_mem=2MB",
                    "-c", "effective_cache_size=768MB",
                    "-c", "shared_preload_libraries=auto_explain",
                    "-c", "auto_explain.log_analyze=on",
                    "-c", "auto_explain.log_buffers=on",
                    "-c", "auto_explain.log_timing=off");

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
     * One statement inserts the imported catalog, so every wine gets the same creation time; 40 later wines carry
     * their own times, ratings and featured flags, and one wine in 100 has a price.
     */
    @BeforeEach
    void seedAProductionShapedCatalogOnce() {
        if (seeded) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE wines DISABLE TRIGGER trg_insert_wine_filter_search");
        jdbcTemplate.update("""
                INSERT INTO wines (id, name, wine_type, is_active, price_min, price_max)
                SELECT gen_random_uuid(), 'Imported ' || substr(md5(g::text), 1, 10), 'RED', true,
                       CASE WHEN g % 100 = 0 THEN 10 + g % 90 END,
                       CASE WHEN g % 100 = 0 AND g % 300 <> 0 THEN 20 + g % 90 END
                FROM generate_series(1, ?) AS g
                """, CATALOG_SIZE);
        jdbcTemplate.update("""
                INSERT INTO wines (id, name, wine_type, is_active, created_at, rating_average, rating_count,
                                   is_featured)
                SELECT gen_random_uuid(), 'Recent ' || g, 'WHITE', true, now() + make_interval(mins => g),
                       1 + (g % 40) / 10.0, g % 7, g % 5 = 0
                FROM generate_series(1, 40) AS g
                """);
        jdbcTemplate.update("""
                INSERT INTO wines (id, name, wine_type, is_active, rating_average, rating_count)
                SELECT gen_random_uuid(), 'Retired ' || g, CASE WHEN g % 2 = 0 THEN 'ROSE' ELSE 'SPARKLING' END,
                       false, (g % 5) / 1.0, g % 3
                FROM generate_series(1, 30) AS g
                """);
        jdbcTemplate.execute("ALTER TABLE wines ENABLE TRIGGER trg_insert_wine_filter_search");
        jdbcTemplate.execute("VACUUM ANALYZE wines");
        seeded = true;
    }

    @Test
    void recentPageReadsTheCreationIndexInOrder() {
        assertIndexedPage(() -> wineRepository.findRecent(PageQuery.of(0, 20)),
                "ORDER BY w.created_at DESC, w.id ASC", "idx_wines_active_created_page");
    }

    @Test
    void topRatedPageReadsTheRatingIndexInOrder() {
        assertIndexedPage(() -> wineRepository.findTopRated(PageQuery.of(0, 20)),
                "ORDER BY w.rating_average DESC, w.id ASC", "idx_wines_active_rating_page");
    }

    @Test
    void popularPageReadsThePopularIndexInOrder() {
        assertIndexedPage(() -> wineRepository.findPopular(PageQuery.of(0, 20)),
                "ORDER BY w.rating_count DESC, w.rating_average DESC, w.id ASC", "idx_wines_active_popular_page");
    }

    @Test
    void recommendedPageReadsTheRecommendedIndexInOrder() {
        assertIndexedPage(() -> wineRepository.findRecommended(PageQuery.of(0, 20)),
                "ORDER BY w.is_featured DESC, w.rating_average DESC, w.rating_count DESC, w.id ASC",
                "idx_wines_active_recommended_page");
    }

    @Test
    void priceFilterWithoutTextReadsThePriceIndex() {
        WineSearchRefinement refinement = new WineSearchRefinement(
                null, new BigDecimal("50"), new BigDecimal("80"), null, null, null, false);
        assertIndexedPage(() -> search(refinement),
                "AND (w.price_max >= 50 OR (w.price_max IS NULL AND w.price_min >= 50)) "
                        + "AND (w.price_min <= 80 OR (w.price_min IS NULL AND w.price_max <= 80)) "
                        + "ORDER BY w.name, w.id",
                "idx_wines_active_price_range");
    }

    @Test
    void priceOrderWithoutTextReadsThePriceIndex() {
        WineSearchRefinement refinement = new WineSearchRefinement(
                null, null, null, null, null, WineSearchRefinement.SortField.PRICE_MIN, true);
        assertIndexedPage(() -> search(refinement),
                "AND w.price_min IS NOT NULL ORDER BY w.price_min DESC, w.name, w.id",
                "idx_wines_active_price_range");
    }

    @Test
    void newestFirstOrderWithoutTextReadsTheCreationIndexForwards() {
        WineSearchRefinement refinement = new WineSearchRefinement(
                null, null, null, null, null, WineSearchRefinement.SortField.CREATED_AT, true);
        assertIndexedPage(() -> search(refinement),
                "ORDER BY w.created_at DESC, w.id ASC", "idx_wines_active_created_page");
    }

    @Test
    void oldestFirstOrderWithoutTextReadsTheCreationIndexBackwards() {
        WineSearchRefinement refinement = new WineSearchRefinement(
                null, null, null, null, null, WineSearchRefinement.SortField.CREATED_AT, false);
        assertIndexedPage(() -> search(refinement),
                "ORDER BY w.created_at ASC, w.id DESC", "idx_wines_active_created_page");
    }

    @Test
    void staffNameOrderDescendingMergesThePartialNameIndexes() {
        assertStaffPage(WineSearchRefinement.SortField.NAME, true, "ORDER BY w.name DESC, w.id ASC",
                "idx_wines_active_name_page");
    }

    @Test
    void staffTypeOrderReadsTheTypeIndexInBothDirections() {
        assertStaffPage(WineSearchRefinement.SortField.TYPE, false,
                "ORDER BY w.wine_type ASC, w.name ASC, w.id ASC", "idx_wines_active_type_name_page");
        assertStaffPage(WineSearchRefinement.SortField.TYPE, true,
                "ORDER BY w.wine_type DESC, w.name DESC, w.id ASC", "idx_wines_active_type_name_page");
    }

    @Test
    void staffRatingOrderReadsTheRatingIndexInBothDirections() {
        assertStaffPage(WineSearchRefinement.SortField.RATING, true,
                "ORDER BY w.rating_average DESC, w.id ASC", "idx_wines_active_rating_page");
        assertStaffPage(WineSearchRefinement.SortField.RATING, false,
                "ORDER BY w.rating_average ASC, w.id DESC", "idx_wines_active_rating_page");
    }

    @Test
    void staffActiveOrderListsInactiveWinesFirstThenActiveWinesByName() {
        assertStaffPage(WineSearchRefinement.SortField.ACTIVE, false,
                "ORDER BY w.is_active ASC, w.name ASC, w.id ASC", "idx_wines_inactive_name_page");
        assertStaffPage(WineSearchRefinement.SortField.ACTIVE, true,
                "ORDER BY w.is_active DESC, w.name ASC, w.id ASC", "idx_wines_active_name_page");
    }

    /** The staff list (inactive wines included, no text or filter) in an explicit order, page by page. */
    private void assertStaffPage(WineSearchRefinement.SortField field, boolean descending, String expectedOrder,
                                 String index) {
        WineSearchRefinement refinement = new WineSearchRefinement(null, null, null, null, null, field, descending);
        for (int page = 0; page < 2; page++) {
            int number = page;
            AtomicReference<PageResult<Wine>> result = new AtomicReference<>();
            List<ExecutedPlan> plans = new ExecutedPlanCapture(jdbcTemplate, POSTGRES).capture(() -> result.set(
                    wineRepository.searchAdvanced(null, null, null, null, null, null, PageQuery.of(number, 20),
                            true, refinement)));

            assertThat(result.get().content()).extracting(Wine::getId).containsExactlyElementsOf(
                    jdbcTemplate.queryForList("SELECT w.id FROM wines w " + expectedOrder + " OFFSET ? LIMIT 20",
                            UUID.class, number * 20));
            List<ExecutedPlan> pagePlans = plans.stream().filter(plan -> !plan.text().contains("count(")
                    && !plan.text().contains("reltuples")).toList();
            assertThat(pagePlans).allSatisfy(plan -> {
                assertThat(plan.sharedBuffers()).as("pages read by %s", plan.text()).isLessThan(PAGE_BUDGET);
                assertThat(plan.text()).doesNotContain("Seq Scan on wines");
            });
            assertThat(pagePlans).anySatisfy(plan -> assertThat(plan.text()).contains(index));
        }
    }

    private PageResult<Wine> search(WineSearchRefinement refinement) {
        return wineRepository.searchAdvanced(null, null, null, null, null, null, PageQuery.of(0, 20), false,
                refinement);
    }

    private void assertIndexedPage(Supplier<PageResult<Wine>> read, String expectedOrder, String index) {
        AtomicReference<PageResult<Wine>> page = new AtomicReference<>();
        List<ExecutedPlan> plans = new ExecutedPlanCapture(jdbcTemplate, POSTGRES).capture(() -> page.set(read.get()));

        assertThat(page.get().content()).extracting(Wine::getId).containsExactlyElementsOf(jdbcTemplate.queryForList(
                "SELECT w.id FROM wines w WHERE w.is_active " + expectedOrder + " LIMIT 20", UUID.class));
        assertThat(page.get().content()).isNotEmpty();
        List<ExecutedPlan> pagePlans = plans.stream().filter(plan -> !plan.text().contains("count(")).toList();
        assertThat(pagePlans).isNotEmpty();
        assertThat(pagePlans).allSatisfy(plan -> {
            assertThat(plan.sharedBuffers()).as("pages read by %s", plan.text()).isLessThan(PAGE_BUDGET);
            assertThat(plan.text()).doesNotContain("Seq Scan on wines");
        });
        assertThat(pagePlans).anySatisfy(plan -> assertThat(plan.text()).contains(index));
    }
}
