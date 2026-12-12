package com.vinnot.winery.infrastructure.persistence;

import com.vinnot.shared.application.query.ListSort;
import com.vinnot.shared.domain.valueobject.PageQuery;
import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.shared.infrastructure.persistence.ExecutedPlanCapture;
import com.vinnot.shared.infrastructure.persistence.ExecutedPlanCapture.ExecutedPlan;
import com.vinnot.winery.application.port.out.WineryRepositoryPort;
import com.vinnot.winery.domain.model.Winery;
import com.vinnot.winery.infrastructure.persistence.adapter.WineryPersistenceAdapter;
import com.vinnot.winery.application.query.model.WinerySortField;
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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every paginated JPA query ends its order with the row ID since #556, so tied rows keep one order across offset
 * pages. The winery directory is the largest table paged that way besides wines (about 195,000 rows in the
 * catalog), and its name index stops before the ID. These guards check that PostgreSQL still reads a page through
 * the name index and only sorts the rows that share a name (an incremental sort), instead of reading and sorting
 * the whole directory, and that wineries with the same name are neither repeated nor skipped across pages.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(WineryPersistenceAdapter.class)
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class WineryDirectoryPagePlanPostgresIntegrationTest {

    private static final int DIRECTORY_SIZE = 120_000;
    private static final int TIED_WINERIES = 25;
    /** A page read through the name index touches a few hundred pages at most; the whole directory is thousands. */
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
    private WineryRepositoryPort wineryRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    /** One winery in four is in Argentina (seeded by V2); a group of wineries shares the first name in order. */
    @BeforeEach
    void seedADirectoryOnce() {
        if (seeded) {
            return;
        }
        UUID argentina = jdbcTemplate.queryForObject("SELECT id FROM countries WHERE code = 'ar'", UUID.class);
        jdbcTemplate.update("""
                INSERT INTO wineries (id, name, country_id, is_active, established_year)
                SELECT gen_random_uuid(), 'Bodega ' || substr(md5(g::text), 1, 12),
                       CASE WHEN g % 4 = 0 THEN ?::uuid END, true,
                       CASE WHEN g % 10 = 0 THEN 1850 + g % 170 END
                FROM generate_series(1, ?) AS g
                """, argentina, DIRECTORY_SIZE);
        jdbcTemplate.update("""
                INSERT INTO wineries (id, name, country_id, is_active)
                SELECT gen_random_uuid(), 'Bodega 0 Compartida', ?::uuid, true FROM generate_series(1, ?)
                """, argentina, TIED_WINERIES);
        jdbcTemplate.execute("VACUUM ANALYZE wineries");
        seeded = true;
    }

    @Test
    void directoryPageReadsTheActiveNameIndexInOrder() {
        assertIndexedPage(() -> wineryRepository.findAll(PageQuery.of(0, 20), false),
                "SELECT w.id FROM wineries w WHERE w.is_active ORDER BY w.name, w.id LIMIT 20");
    }

    @Test
    void countryPageReadsTheActiveNameIndexInOrder() {
        assertIndexedPage(() -> wineryRepository.search(null, "Argentina", null, PageQuery.of(0, 20)),
                "SELECT w.id FROM wineries w JOIN countries c ON c.id = w.country_id "
                        + "WHERE w.is_active AND c.code = 'ar' ORDER BY w.name, w.id LIMIT 20");
    }

    @Test
    void wineriesWithTheSameNameAreNeitherRepeatedNorSkippedAcrossPages() {
        List<UUID> paged = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            paged.addAll(wineryRepository.findAll(PageQuery.of(page, 10), false).content().stream()
                    .map(Winery::getId).toList());
        }

        assertThat(paged).doesNotHaveDuplicates().hasSize(30);
        assertThat(paged.subList(0, TIED_WINERIES)).containsExactlyElementsOf(jdbcTemplate.queryForList(
                "SELECT id FROM wineries WHERE name = 'Bodega 0 Compartida' ORDER BY id", UUID.class));
    }

    @Test
    void staffNameOrderDescendingReadsTheNameIndexBackwards() {
        assertIndexedPage(() -> wineryRepository.search(null, null, null,
                        new ListSort<>(WinerySortField.NAME, PageQuery.SortDirection.DESC).toPageQuery(0, 20)),
                "SELECT w.id FROM wineries w WHERE w.is_active ORDER BY w.name DESC, w.id LIMIT 20",
                "idx_wineries_active_name_order");
    }

    @Test
    void staffFoundingYearOrderReadsItsIndexInBothDirections() {
        assertIndexedPage(() -> wineryRepository.search(null, null, null,
                        new ListSort<>(WinerySortField.ESTABLISHED_YEAR, PageQuery.SortDirection.ASC)
                                .toPageQuery(0, 20)),
                "SELECT w.id FROM wineries w WHERE w.is_active "
                        + "ORDER BY w.established_year ASC NULLS LAST, w.id LIMIT 20",
                "idx_wineries_active_established_asc");
        assertIndexedPage(() -> wineryRepository.search(null, null, null,
                        new ListSort<>(WinerySortField.ESTABLISHED_YEAR, PageQuery.SortDirection.DESC)
                                .toPageQuery(0, 20)),
                "SELECT w.id FROM wineries w WHERE w.is_active "
                        + "ORDER BY w.established_year DESC NULLS LAST, w.id LIMIT 20",
                "idx_wineries_active_established_desc");
    }

    private void assertIndexedPage(Supplier<PageResult<Winery>> read, String expectedSql) {
        assertIndexedPage(read, expectedSql, "idx_wineries_active_name_order");
    }

    private void assertIndexedPage(Supplier<PageResult<Winery>> read, String expectedSql, String index) {
        AtomicReference<PageResult<Winery>> page = new AtomicReference<>();
        List<ExecutedPlan> plans = new ExecutedPlanCapture(jdbcTemplate, POSTGRES).capture(() -> page.set(read.get()));

        assertThat(page.get().content()).isNotEmpty();
        assertThat(page.get().content()).extracting(Winery::getId)
                .containsExactlyElementsOf(jdbcTemplate.queryForList(expectedSql, UUID.class));
        List<ExecutedPlan> pagePlans = plans.stream().filter(plan -> !plan.text().contains("count(")).toList();
        assertThat(pagePlans).isNotEmpty();
        assertThat(pagePlans).allSatisfy(plan -> {
            assertThat(plan.sharedBuffers()).as("pages read by %s", plan.text()).isLessThan(PAGE_BUDGET);
            assertThat(plan.text()).doesNotContain("Seq Scan on wineries");
            assertThat(plan.text()).contains(index);
        });
    }
}
