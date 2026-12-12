package com.vinnot.wine.infrastructure.persistence.search;

import com.vinnot.shared.domain.valueobject.PageResult;
import com.vinnot.shared.infrastructure.persistence.PageMapper;
import com.vinnot.wine.application.port.out.WineSearchRefinement;
import com.vinnot.wine.domain.model.Wine;
import com.vinnot.wine.domain.service.WineLabelLanguageVocabulary;
import com.vinnot.wine.infrastructure.persistence.entity.WineJpaEntity;
import com.vinnot.wine.infrastructure.persistence.mapper.WinePersistenceMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import jakarta.persistence.Query;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Executes complex native SQL searches for wines.
 * Encapsulates CTE-based multi-word search, trigram fuzzy matching, and dynamic filter composition.
 * Extracted from WinePersistenceAdapter to honour the Single Responsibility Principle.
 */
@Repository
public class WineSearchNativeRepository {

    private static final int LABEL_PREFILTER_MULTIPLIER = 5;
    private static final int MIN_LABEL_PREFILTER_SIZE = 200;
    private static final int LABEL_QUERY_TIMEOUT_MS = 1_500;
    private static final int LABEL_INDEXED_QUERY_TIMEOUT_MS = 750;
    /** Matches ranked per label term; a specific term has fewer, so its ranking is unchanged. */
    private static final int LABEL_FULL_TEXT_MATCH_LIMIT = 2_000;
    /** Most similar producers whose wines a label search expands; a generic phrase resembles thousands of names. */
    private static final int LABEL_WINERY_MATCH_LIMIT = 50;
    private static final int CATALOG_PREFIX_QUERY_TIMEOUT_MS = 2_000;
    private static final int CATALOG_FALLBACK_QUERY_TIMEOUT_MS = 3_000;
    private static final int MIN_CATALOG_CANDIDATE_LIMIT = 500;
    private static final int MAX_SUBSTRING_COMPATIBILITY_LENGTH = 3;
    /**
     * The read models store unaccented text (V90). Rows written before V90 keep their accents until
     * CatalogSearchAccentNormalizer rewrites them, so queries match both the unaccented and the typed form.
     */
    private static final int PRODUCER_HIT_LIMIT = 500;
    private static final int PRODUCER_LIMIT = 5;
    /** Ranks producers by their distinctive words, as the domain does: "Bodega Norton" ranks as "norton". */
    private static final String PRODUCER_DESIGNATOR_PATTERN = "\\m("
            + WineLabelLanguageVocabulary.allProducerDesignators().stream().sorted()
                    .collect(Collectors.joining("|"))
            + ")\\M";
    private static final String UNACCENT_FUNCTION = "public.catalog_search_unaccent";
    private static final String PREFIX_QUERY = accentTolerantQuery("to_tsquery", "CAST(:searchTsQuery AS TEXT)");
    /**
     * Relevance bonus of a candidate whose wine or winery text holds the whole search as consecutive words: "val de
     * flores" lists the Val De Flores wines before "Campo de Flores" or "Quinta de Valflores" (#556), in the prefix
     * tier and in the substring tier, which a search with a word of two letters ("de") tries first. The bonus is
     * larger than any text rank of a wine name, so the phrase in the winery name (weighted B) still outranks the
     * separate words in the wine name (weighted A). It only scores the candidates the tier already read, so the
     * search reads no further rows.
     */
    private static final String PHRASE_BONUS = "CASE WHEN catalog.search_vector @@ "
            + accentTolerantQuery("phraseto_tsquery", "CAST(:searchText AS TEXT)") + " THEN 10.0 ELSE 0.0 END";
    /** Read model with the catalog search text and the filter attributes, intersected in one GIN index (V86). */
    private static final String FILTERED_CATALOG = "wine_catalog_filter_search";
    /** Entries walked per grape key before a sparse filter combination falls back to the exact filtered set. */
    private static final int GRAPE_WALK_LIMIT = 4_000;
    /** Default order of a search without text, and the tie-breaker of every refined order. */
    private static final String NAME_ORDER = "w.name ASC, w.id ASC";
    /**
     * The prefix and containment tiers take the first {@code candidateLimit} matches in table order, then rank them.
     * By default PostgreSQL lets a sequential scan of a table larger than a quarter of {@code shared_buffers} start
     * where the previous scan stopped (synchronized scans), and parallel workers deliver matches in arrival order,
     * so that set changed between identical requests and offset pages repeated or skipped wines (#556). For the
     * rest of the read transaction, scans start at the first table page and run in one process.
     */
    private static final String PIN_CANDIDATE_SCAN = "SELECT set_config('synchronize_seqscans', 'off', true), "
            + "set_config('max_parallel_workers_per_gather', '0', true)";
    /**
     * The typo-tolerant tier ranks every similar name before its limit, so parallel workers cannot change its
     * candidates; it gets the configured parallelism back, which its trigram scans of long phrases need.
     */
    private static final String RESTORE_PARALLEL_SCANS = "SELECT set_config(s.name, s.reset_val, true) "
            + "FROM pg_settings s WHERE s.name = 'max_parallel_workers_per_gather'";
    private static final String COUNTRY_IDS_BY_NAME =
            "SELECT c.id FROM countries c WHERE LOWER(c.name) = LOWER(CAST(:name AS VARCHAR))";
    private static final String REGION_IDS_BY_NAME =
            "SELECT r.id FROM regions r WHERE LOWER(r.name) = LOWER(CAST(:name AS VARCHAR))";

    private enum CatalogSearchTier {
        PREFIX,
        CONTAINMENT,
        FUZZY
    }

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Advanced search matching each word independently across wine name and winery name.
     * Wine and winery identity text use the synchronized catalog-search read model;
     * typo-tolerant branches use trigram matching.
     * Falls back to a simple paginated query when no filters are supplied.
     * Inactive wines (and wines of inactive wineries) are only returned when
     * {@code includeInactive} is set, which is reserved for staff listings.
     */
    public PageResult<Wine> searchAdvanced(String searchTerm, String wineType, UUID wineryId,
                                           String country, String region,
                                           String grapeVariety, Pageable pageable,
                                           boolean includeInactive) {

        String[] words = parseSearchWords(searchTerm);
        boolean hasTextSearch = Objects.nonNull(words);
        boolean hasFilters = hasTextSearch
                || (Objects.nonNull(wineType) && !wineType.isBlank())
                || Objects.nonNull(wineryId)
                || (Objects.nonNull(country) && !country.isBlank())
                || (Objects.nonNull(region) && !region.isBlank())
                || (Objects.nonNull(grapeVariety) && !grapeVariety.isBlank());

        if (!hasFilters) {
            return searchAll(pageable, includeInactive);
        }

        if (!hasTextSearch) {
            return searchWithFiltersOnly(wineType, wineryId, country, region, grapeVariety,
                    pageable, includeInactive);
        }

        return searchWithTextAndFilters(
                words, wineType, wineryId, country, region, grapeVariety, pageable,
                includeInactive, WineSearchRefinement.none());
    }

    /**
     * The same search with vintage, price, rating and featured filters and an explicit order. Without refinement it
     * is exactly {@link #searchAdvanced(String, String, UUID, String, String, String, Pageable, boolean)}.
     * A text search applies the refinement to its bounded candidates; a search without text reads the wines
     * through the vintage, rating, featured and name indexes (see {@link #searchRefinedWithoutText}).
     */
    public PageResult<Wine> searchAdvanced(String searchTerm, String wineType, UUID wineryId,
                                           String country, String region,
                                           String grapeVariety, Pageable pageable,
                                           boolean includeInactive, WineSearchRefinement refinement) {
        if (Objects.isNull(refinement) || refinement.isEmpty()) {
            return searchAdvanced(searchTerm, wineType, wineryId, country, region, grapeVariety, pageable,
                    includeInactive);
        }
        String[] words = parseSearchWords(searchTerm);
        if (Objects.isNull(words)) {
            SortKey staffKey = SortKey.of(refinement.sortBy());
            if (includeInactive && isOrderOnly(refinement) && STAFF_ORDERS.contains(staffKey)
                    && !hasWineFilters(wineType, wineryId, country, region, grapeVariety)) {
                return searchStaffInOrder(pageable, staffKey, refinement.descending());
            }
            return searchRefinedWithoutText(wineType, wineryId, country, region, grapeVariety, pageable,
                    includeInactive, refinement);
        }
        return searchWithTextAndFilters(
                words, wineType, wineryId, country, region, grapeVariety, pageable,
                includeInactive, refinement);
    }

    /**
     * A refined search without text. Filters, including the refinement, are conditions on {@code wines}; the
     * vintage, rating and featured filters use their indexes. The order is the requested field, then name and ID.
     * Sorting the whole catalog by a sparse field would read every wine, so a vintage, price or rating order is
     * read in two index-friendly parts: wines that have the value, in that order, and wines without it, in name
     * order (wines without a vintage or price go last; unrated wines come first in ascending rating order). Each
     * part reads at most one page window.
     */
    private PageResult<Wine> searchRefinedWithoutText(String wineType, UUID wineryId, String country,
                                                      String region, String grapeVariety, Pageable pageable,
                                                      boolean includeInactive, WineSearchRefinement refinement) {
        Map<String, Object> params = new HashMap<>();
        String predicates = winePredicate(includeInactive)
                + buildWineFilterPredicates(wineType, wineryId, country, region, grapeVariety, params)
                + refinementPredicates("w", refinement, params);
        int offset = Math.toIntExact(pageable.getOffset());
        int wanted = pageable.getPageSize() + 1;
        SortKey key = SortKey.of(refinement.sortBy());
        if (Objects.isNull(key) || !key.sparse()) {
            String order = Objects.isNull(key) ? NAME_ORDER : key.pageOrder("w", refinement.descending());
            return toEstimatedPageResult(
                    hydrateInOrder(pageIds(predicates, order, params, offset, wanted)), pageable);
        }
        String withValue = predicates + " AND " + key.present("w");
        String withoutValue = predicates + " AND " + key.absent("w");
        String valueOrder = key.order("w", refinement.descending()) + NAME_ORDER;
        boolean valuesFirst = key.nullable() || refinement.descending();
        String firstWhere = valuesFirst ? withValue : withoutValue;
        String firstOrder = valuesFirst ? valueOrder : NAME_ORDER;
        List<UUID> page = new ArrayList<>(pageIds(firstWhere, firstOrder, params, offset, wanted));
        if (page.size() < wanted) {
            long firstCount = page.isEmpty() ? countUpTo(firstWhere, params, offset) : offset + page.size();
            int secondOffset = Math.toIntExact(Math.max(0, offset - firstCount));
            page.addAll(pageIds(valuesFirst ? withoutValue : withValue, valuesFirst ? NAME_ORDER : valueOrder,
                    params, secondOffset, wanted - page.size()));
        }
        return toEstimatedPageResult(hydrateInOrder(page), pageable);
    }

    @SuppressWarnings("unchecked")
    private List<UUID> pageIds(String predicates, String order, Map<String, Object> params, int offset,
                               int limit) {
        Query query = entityManager.createNativeQuery("SELECT w.id FROM wines w WHERE " + predicates
                + " ORDER BY " + order + " OFFSET :pageOffset LIMIT :pageLimit");
        params.forEach(query::setParameter);
        query.setParameter("pageOffset", offset);
        query.setParameter("pageLimit", limit);
        query.setHint("jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        return ((List<Object>) query.getResultList()).stream().map(UUID.class::cast).toList();
    }

    /** Matching wines, counted up to {@code limit}; zero without querying when the limit is zero. */
    private long countUpTo(String predicates, Map<String, Object> params, int limit) {
        if (limit == 0) {
            return 0;
        }
        Query query = entityManager.createNativeQuery("SELECT count(*) FROM (SELECT 1 FROM wines w WHERE "
                + predicates + " LIMIT :countLimit) bounded");
        params.forEach(query::setParameter);
        query.setParameter("countLimit", limit);
        query.setHint("jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        return ((Number) query.getSingleResult()).longValue();
    }

    /**
     * Refinement predicates over a wine alias. A price filter compares the wine's price range: the range must
     * reach {@code minPrice} and start at or below {@code maxPrice}; a wine without a price never matches. Each
     * price condition is written per column, so the planner reads the column statistics instead of guessing.
     */
    private static String refinementPredicates(String alias, WineSearchRefinement refinement,
                                               Map<String, Object> params) {
        StringBuilder predicates = new StringBuilder();
        if (Objects.nonNull(refinement.vintage())) {
            predicates.append(" AND ").append(alias).append(".vintage = :refineVintage");
            params.put("refineVintage", refinement.vintage());
        }
        if (Objects.nonNull(refinement.minPrice())) {
            predicates.append(" AND (").append(alias).append(".price_max >= :refineMinPrice OR (")
                    .append(alias).append(".price_max IS NULL AND ")
                    .append(alias).append(".price_min >= :refineMinPrice))");
            params.put("refineMinPrice", refinement.minPrice());
        }
        if (Objects.nonNull(refinement.maxPrice())) {
            predicates.append(" AND (").append(alias).append(".price_min <= :refineMaxPrice OR (")
                    .append(alias).append(".price_min IS NULL AND ")
                    .append(alias).append(".price_max <= :refineMaxPrice))");
            params.put("refineMaxPrice", refinement.maxPrice());
        }
        if (Objects.nonNull(refinement.minRating())) {
            predicates.append(" AND ").append(alias).append(".rating_average >= :refineMinRating");
            params.put("refineMinRating", refinement.minRating());
        }
        if (Objects.nonNull(refinement.featured())) {
            predicates.append(" AND ").append(alias).append(".is_featured = :refineFeatured");
            params.put("refineFeatured", refinement.featured());
        }
        return predicates.toString();
    }

    /** Orders the unfiltered staff list reads through partial indexes (see {@link #searchStaffInOrder}). */
    private static final Set<SortKey> STAFF_ORDERS =
            EnumSet.of(SortKey.NAME, SortKey.TYPE, SortKey.ACTIVE, SortKey.RATING);

    private static boolean isOrderOnly(WineSearchRefinement refinement) {
        return Objects.isNull(refinement.vintage()) && Objects.isNull(refinement.minPrice())
                && Objects.isNull(refinement.maxPrice()) && Objects.isNull(refinement.minRating())
                && Objects.isNull(refinement.featured());
    }

    /**
     * The unfiltered staff list (active and inactive wines, no text) in a requested order. No index covers every
     * wine, so, like the default name order (V61), the page merges the first {@code pageWindow} active wines and
     * the first {@code pageWindow} inactive wines in that order: each read follows a partial index and stops at the
     * window (name: {@code idx_wines_active_name_page} and {@code idx_wines_inactive_name_page}; type:
     * {@code idx_wines_active_type_name_page}; rating: {@code idx_wines_active_rating_page}, read backwards for an
     * ascending order), and inactive wines are few. Ties end with the ID, so offset pages are stable.
     */
    private PageResult<Wine> searchStaffInOrder(Pageable pageable, SortKey key, boolean descending) {
        long estimatedCount = estimateWinesCount(true);
        if (estimatedCount == 0) {
            return PageResult.empty();
        }
        int offset = Math.toIntExact(pageable.getOffset());
        String columns = "SELECT w.id, w.name, w.wine_type, w.is_active, w.rating_average FROM wines w WHERE ";
        // Each part holds one active state, so an active-state order reads each part in name order.
        SortKey partKey = key == SortKey.ACTIVE ? SortKey.NAME : key;
        boolean partDescending = key != SortKey.ACTIVE && descending;
        String part = " ORDER BY " + staffOrder("w", partKey, partDescending) + " LIMIT :pageWindow";
        Query query = entityManager.createNativeQuery("SELECT page_rows.id FROM (("
                + columns + "w.is_active = true" + part + ") UNION ALL ("
                + columns + "w.is_active = false" + part + ")) page_rows ORDER BY "
                + staffOrder("page_rows", key, descending) + " OFFSET :pageOffset LIMIT :pageLimit");
        query.setParameter("pageWindow", offset + pageable.getPageSize());
        query.setParameter("pageOffset", offset);
        query.setParameter("pageLimit", pageable.getPageSize());
        query.setHint("jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        @SuppressWarnings("unchecked")
        List<UUID> ids = ((List<Object>) query.getResultList()).stream().map(UUID.class::cast).toList();
        return PageMapper.toPageResult(new PageImpl<>(hydrateInOrder(ids), pageable, estimatedCount)
                .map(WinePersistenceMapper::toDomain));
    }

    /**
     * The staff order over an alias, written to match the partial indexes: type then name both follow the
     * direction; rating breaks ties by ID in the opposite direction, so an ascending page reads the descending
     * rating index backwards.
     */
    private static String staffOrder(String alias, SortKey key, boolean descending) {
        String direction = descending ? " DESC" : " ASC";
        return switch (key) {
            case TYPE -> alias + ".wine_type" + direction + ", " + alias + ".name" + direction + ", "
                    + alias + ".id ASC";
            case ACTIVE -> alias + ".is_active" + direction + ", " + alias + ".name ASC, " + alias + ".id ASC";
            case RATING -> alias + ".rating_average" + direction + ", " + alias + ".id"
                    + (descending ? " ASC" : " DESC");
            default -> alias + ".name" + direction + ", " + alias + ".id ASC";
        };
    }

    /** Requested order of a refined search, as SQL over a wine alias. */
    private enum SortKey {
        NAME("name", false, false),
        VINTAGE("vintage", true, true),
        PRICE_MIN("price_min", true, true),
        PRICE_MAX("price_max", true, true),
        RATING("rating_average", false, true),
        CREATED_AT("created_at", false, false),
        TYPE("wine_type", false, false),
        ACTIVE("is_active", false, false);

        private final String column;
        private final boolean nullable;
        private final boolean sparse;

        SortKey(String column, boolean nullable, boolean sparse) {
            this.column = column;
            this.nullable = nullable;
            this.sparse = sparse;
        }

        static SortKey of(WineSearchRefinement.SortField field) {
            return Objects.isNull(field) ? null : valueOf(field.name());
        }

        boolean nullable() {
            return nullable;
        }

        /** Whether most wines lack the value, so the order is read in two parts. */
        boolean sparse() {
            return sparse;
        }

        /**
         * The complete order of a page without text for a dense field. Nearly every wine shares one creation time
         * (the catalog import), so a creation-date order breaks ties by ID in the opposite direction of the date:
         * {@code idx_wines_active_created_page} (V100) then returns the page in order, read forwards for the newest
         * wines and backwards for the oldest, instead of sorting the catalog by name. Other fields break ties by
         * name and ID.
         */
        String pageOrder(String alias, boolean descending) {
            if (this == CREATED_AT) {
                return alias + ".created_at " + (descending ? "DESC" : "ASC") + ", "
                        + alias + ".id " + (descending ? "ASC" : "DESC");
            }
            return order(alias, descending) + NAME_ORDER;
        }

        /** The ordering term followed by a comma; wines without the value go last. */
        String order(String alias, boolean descending) {
            return alias + "." + column + (descending ? " DESC" : " ASC") + (nullable ? " NULLS LAST" : "")
                    + ", ";
        }

        String present(String alias) {
            return nullable ? alias + "." + column + " IS NOT NULL" : alias + "." + column + " > 0";
        }

        String absent(String alias) {
            return nullable ? alias + "." + column + " IS NULL" : alias + "." + column + " <= 0";
        }
    }

    /**
     * Fuzzy match search using field-agnostic pg_trgm similarity scoring.
     * A label term can describe either the public brand/winery or the product
     * designation, so every term is compared with both catalog fields.
     * Falls back to visual-cue filtering when no identity terms are available.
     */
    @SuppressWarnings("unchecked")
    public List<Wine> findByFuzzyMatch(List<String> identityTerms, Integer vintage,
                                       String grapeVariety, String wineType, int limit) {
        List<String> terms = Objects.requireNonNullElse(identityTerms, List.<String>of())
                .stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(term -> !term.isBlank())
                .distinct()
                .toList();
        if (terms.isEmpty()) {
            return findByVisualCues(grapeVariety, wineType, vintage, limit);
        }

        Map<String, Object> params = new HashMap<>();
        List<String> wineSimilarities = new ArrayList<>();
        List<String> winerySimilarities = new ArrayList<>();
        List<String> candidateBranches = new ArrayList<>();
        for (int index = 0; index < terms.size(); index++) {
            String parameter = "identityTerm" + index;
            String castParameter = "CAST(:" + parameter + " AS TEXT)";
            String wineSimilarity =
                    "COALESCE(similarity(w.name, " + castParameter + "), 0)";
            String winerySimilarity =
                    "COALESCE(similarity(wy.name, " + castParameter + "), 0)";
            wineSimilarities.add(wineSimilarity);
            winerySimilarities.add(winerySimilarity);
            // A trigram similarity scan over every wine name reads most of the table; a common word matches
            // thousands of names. Only a bounded set of names containing the term is ranked.
            candidateBranches.add(
                    "(SELECT bounded.id AS wine_id, COALESCE(similarity(bounded.name, " + castParameter
                            + "), 0) AS identity_score FROM (SELECT w.id, w.name FROM wines w "
                            + "WHERE w.is_active = true AND w.name ILIKE CONCAT('%', "
                            + castParameter + ", '%') LIMIT :fuzzyMatchLimit) bounded "
                            + "ORDER BY identity_score DESC, bounded.id ASC "
                            + "LIMIT :branchLimit)");
            // A generic label phrase resembles thousands of producer names; joining every one of their wines reads
            // most of the wines table. Only the most similar producers are expanded into their wines.
            candidateBranches.add(
                    "(SELECT w.id AS wine_id, top.identity_score FROM (SELECT wy.id, " + winerySimilarity
                            + " AS identity_score FROM wineries wy WHERE wy.is_active = true "
                            + "AND (wy.name % " + castParameter
                            + " OR wy.name ILIKE CONCAT('%', "
                            + castParameter + ", '%')) "
                            + "ORDER BY identity_score DESC, wy.id ASC LIMIT :wineryMatchLimit) top "
                            + "JOIN wines w ON w.winery_id = top.id WHERE w.is_active = true "
                            + "ORDER BY top.identity_score DESC, w.id ASC LIMIT :branchLimit)");
            params.put(parameter, terms.get(index));
        }

        StringBuilder scoreParts = new StringBuilder()
                .append("GREATEST(")
                .append(String.join(", ", wineSimilarities))
                .append(") * 0.55 + GREATEST(")
                .append(String.join(", ", winerySimilarities))
                .append(") * 0.35");
        if (Objects.nonNull(vintage)) {
            scoreParts.append(
                    " + CASE WHEN w.vintage = :vintage THEN 0.05 ELSE 0.0 END");
            params.put("vintage", vintage);
        }
        if (Objects.nonNull(grapeVariety) && !grapeVariety.isBlank()) {
            scoreParts.append(" + CASE WHEN CAST(w.grapes AS TEXT) ILIKE CONCAT('%', "
                    + "CAST(:grapeVariety AS VARCHAR), '%') THEN 0.05 ELSE 0.0 END");
            params.put("grapeVariety", grapeVariety);
        }
        if (Objects.nonNull(wineType) && !wineType.isBlank()) {
            scoreParts.append(
                    " + CASE WHEN w.wine_type = CAST(:wineType AS VARCHAR) "
                            + "THEN 0.03 ELSE 0.0 END");
            params.put("wineType", wineType.toUpperCase(Locale.ROOT));
        }

        String sql = "WITH candidate_scores AS ("
                + String.join(" UNION ALL ", candidateBranches)
                + "), candidate_ids AS ("
                + "SELECT wine_id, SUM(identity_score) AS preliminary_score "
                + "FROM candidate_scores GROUP BY wine_id "
                + "ORDER BY preliminary_score DESC, wine_id ASC LIMIT :prefilterLimit"
                + ") SELECT w.*, (" + scoreParts + ") AS match_score "
                + "FROM candidate_ids candidates "
                + "JOIN wines w ON w.id = candidates.wine_id "
                + "LEFT JOIN wineries wy ON w.winery_id = wy.id "
                + "WHERE w.is_active = true "
                + "ORDER BY match_score DESC, w.id ASC "
                + "LIMIT :resultLimit";
        params.put("prefilterLimit", Math.max(
                limit * LABEL_PREFILTER_MULTIPLIER,
                MIN_LABEL_PREFILTER_SIZE));
        params.put("branchLimit", limit);
        params.put("resultLimit", limit);
        params.put("fuzzyMatchLimit", LABEL_FULL_TEXT_MATCH_LIMIT);
        params.put("wineryMatchLimit", LABEL_WINERY_MATCH_LIMIT);

        Query query = entityManager.createNativeQuery(sql, WineJpaEntity.class);
        params.forEach(query::setParameter);
        query.setHint("jakarta.persistence.query.timeout", LABEL_QUERY_TIMEOUT_MS);
        List<WineJpaEntity> results = query.getResultList();
        return results.stream().map(WinePersistenceMapper::toDomain).toList();
    }

    /**
     * Executes the low-latency fallback using only indexed predicates. Domain
     * scoring is intentionally left to the application matcher.
     */
    @SuppressWarnings("unchecked")
    public List<Wine> findByIndexedIdentity(List<String> identityTerms, int limit) {
        List<String> terms = Objects.requireNonNullElse(identityTerms, List.<String>of())
                .stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(term -> !term.isBlank())
                .distinct()
                .toList();
        if (terms.isEmpty()) {
            return List.of();
        }

        Map<String, Object> params = new HashMap<>();
        List<String> candidateBranches = new ArrayList<>();
        for (int index = 0; index < terms.size(); index++) {
            String parameter = "indexedIdentity" + index;
            String castParameter = "CAST(:" + parameter + " AS TEXT)";
            String fullTextParameter = "CAST(:" + parameter + "Tokens AS TEXT)";
            // Rank before truncating so heap order cannot discard a concise
            // identity among many product variants. Final confidence is domain-owned.
            // A common word matches a large share of the catalog; ranking every match reads it from disk. Only a
            // bounded set of matches is ranked, and the wines table is joined only for the best of them. The search
            // table also holds the few inactive wines, so twice the branch limit is ranked before they are dropped.
            String fullTextQuery = accentTolerantQuery("plainto_tsquery", fullTextParameter);
            candidateBranches.add(
                    "(SELECT w.id AS wine_id, ranked.identity_score FROM ("
                            + "SELECT catalog.wine_id, 1.0 + ts_rank_cd(catalog.search_vector, "
                            + fullTextQuery + ", 2) AS identity_score "
                            + "FROM (SELECT matched.wine_id, matched.search_vector FROM wine_catalog_search matched "
                            + "WHERE matched.search_vector @@ " + fullTextQuery + " "
                            + "LIMIT :indexedMatchLimit) catalog "
                            + "ORDER BY identity_score DESC, catalog.wine_id ASC "
                            + "LIMIT :indexedRankLimit) ranked "
                            + "JOIN wines w ON w.id = ranked.wine_id WHERE w.is_active = true)");
            // As in the fuzzy search, only the most similar producers are expanded into their wines.
            candidateBranches.add(
                    "(SELECT w.id AS wine_id, 0.8 AS identity_score FROM (SELECT wy.id, similarity(wy.name, "
                            + castParameter + ") AS winery_score FROM wineries wy WHERE wy.is_active = true "
                            + "AND wy.name % " + castParameter + " "
                            + "ORDER BY winery_score DESC, wy.id ASC LIMIT :wineryMatchLimit) top "
                            + "JOIN wines w ON w.winery_id = top.id WHERE w.is_active = true "
                            + "ORDER BY top.winery_score DESC, w.id ASC LIMIT :indexedBranchLimit)");
            params.put(parameter, terms.get(index));
            // OCR can join product words with punctuation. PostgreSQL treats a
            // hyphenated word/host name as an extra required lexeme; catalog text
            // may use spaces instead. Scripts and every identity token are preserved;
            // accents are removed in SQL, like the stored catalog text.
            params.put(parameter + "Tokens", terms.get(index)
                    .replaceAll("(?<=[\\p{L}\\p{N}])[.\\p{Pd}](?=[\\p{L}\\p{N}])", " "));
        }

        String sql = "WITH candidate_scores AS ("
                + String.join(" UNION ALL ", candidateBranches)
                + "), candidate_ids AS ("
                + "SELECT wine_id, MAX(identity_score) AS identity_score "
                + "FROM candidate_scores GROUP BY wine_id "
                + "ORDER BY identity_score DESC, wine_id ASC "
                + "LIMIT :indexedResultLimit"
                + ") SELECT w.* FROM candidate_ids candidates "
                + "JOIN wines w ON w.id = candidates.wine_id "
                + "WHERE w.is_active = true "
                + "ORDER BY candidates.identity_score DESC, w.id ASC";
        params.put("indexedBranchLimit", limit);
        params.put("indexedResultLimit", limit);
        params.put("indexedMatchLimit", LABEL_FULL_TEXT_MATCH_LIMIT);
        params.put("indexedRankLimit", limit * 2);
        params.put("wineryMatchLimit", LABEL_WINERY_MATCH_LIMIT);

        Query query = entityManager.createNativeQuery(
                sql, WineJpaEntity.class);
        params.forEach(query::setParameter);
        query.setHint(
                "jakarta.persistence.query.timeout", LABEL_INDEXED_QUERY_TIMEOUT_MS);
        List<WineJpaEntity> results = query.getResultList();
        return results.stream().map(WinePersistenceMapper::toDomain).toList();
    }

    /**
     * Retrieves structured commercial identifiers through ordered token
     * containment. Parameters are normalized by the application layer and are
     * bound values; wildcard placement never interpolates user input into SQL.
     */
    /**
     * The active wines of the producers named by an observed producer core. Candidate producers are kept only
     * when their normalized name contains the core as whole words, so "mevi" finds "Bodega Mevi" and "camunas"
     * finds "Finca Camuñas"; the five most similar producers are returned, most similar first.
     */
    @SuppressWarnings("unchecked")
    public List<Wine> findByProducerIdentity(String producerCore, int limit) {
        if (Objects.isNull(producerCore) || producerCore.isBlank()) {
            return List.of();
        }
        String normalizedName = "regexp_replace(lower(" + unaccented("wy.name")
                + "), '[^a-z0-9]+', ' ', 'g')";
        // Producer names as written (trigram index), plus producers whose unaccented catalog identity carries
        // the core, which also reaches accented names. Both branches are bounded before deduplication.
        String sql = "WITH producer_hits AS ("
                + "(SELECT wy.id AS winery_id FROM wineries wy "
                + "WHERE wy.is_active = true AND wy.name ILIKE CONCAT('%', CAST(:producerCore AS TEXT), '%') "
                + "ORDER BY wy.id LIMIT :producerHitLimit) "
                + "UNION "
                + "(SELECT w.winery_id FROM wine_catalog_search catalog "
                + "JOIN wines w ON w.id = catalog.wine_id "
                + "WHERE w.is_active = true AND w.winery_id IS NOT NULL "
                + "AND catalog.search_vector @@ "
                + accentTolerantQuery("plainto_tsquery", "CAST(:producerCore AS TEXT)") + " "
                + "LIMIT :producerHitLimit)"
                + "), producers AS ("
                + "SELECT wy.id, similarity(btrim(regexp_replace(regexp_replace(" + normalizedName
                + ", CAST(:producerDesignators AS TEXT), ' ', 'g'), ' +', ' ', 'g')), "
                + "CAST(:producerCore AS TEXT)) AS similarity "
                + "FROM wineries wy JOIN producer_hits hits ON hits.winery_id = wy.id "
                + "WHERE wy.is_active = true "
                + "AND ' ' || " + normalizedName + " || ' ' LIKE CONCAT('% ', CAST(:producerCore AS TEXT), ' %') "
                + "ORDER BY similarity DESC, wy.id ASC LIMIT :producerLimit"
                + ") SELECT w.* FROM producers p JOIN wines w ON w.winery_id = p.id "
                + "WHERE w.is_active = true "
                + "ORDER BY p.similarity DESC, w.name ASC, w.id ASC LIMIT :wineLimit";
        Query query = entityManager.createNativeQuery(sql, WineJpaEntity.class);
        query.setParameter("producerCore", producerCore.trim());
        query.setParameter("producerHitLimit", PRODUCER_HIT_LIMIT);
        query.setParameter("producerLimit", PRODUCER_LIMIT);
        query.setParameter("producerDesignators", PRODUCER_DESIGNATOR_PATTERN);
        query.setParameter("wineLimit", limit);
        query.setHint("jakarta.persistence.query.timeout", LABEL_INDEXED_QUERY_TIMEOUT_MS);
        List<WineJpaEntity> results = query.getResultList();
        return results.stream().map(WinePersistenceMapper::toDomain).toList();
    }

    @SuppressWarnings("unchecked")
    public List<Wine> findByCommercialIdentity(
            List<String> identityTerms, Integer vintage,
            String grapeVariety, String wineType, int limit) {
        if (identityTerms.isEmpty()) {
            return List.of();
        }
        Map<String, Object> params = new HashMap<>();
        List<String> predicates = new ArrayList<>();
        List<String> identityScores = new ArrayList<>();
        for (int index = 0; index < identityTerms.size(); index++) {
            String parameter = "commercialIdentity" + index;
            String predicate = "w.name ILIKE CAST(:" + parameter + " AS TEXT)";
            predicates.add(predicate);
            identityScores.add("CASE WHEN " + predicate + " THEN 1.0 ELSE 0.0 END");
            String flexibleTerm = identityTerms.get(index).toLowerCase(Locale.ROOT)
                    .replace(" ", "%");
            params.put(parameter, "%" + flexibleTerm + "%");
        }
        StringBuilder score = new StringBuilder("GREATEST(")
                .append(String.join(", ", identityScores))
                .append(")");
        if (Objects.nonNull(vintage)) {
            score.append(" + CASE WHEN w.vintage = :commercialVintage "
                    + "THEN 0.05 ELSE 0.0 END");
            params.put("commercialVintage", vintage);
        }
        if (Objects.nonNull(grapeVariety) && !grapeVariety.isBlank()) {
            score.append(" + CASE WHEN CAST(w.grapes AS TEXT) ILIKE CONCAT('%', "
                    + "CAST(:commercialGrape AS VARCHAR), '%') THEN 0.05 ELSE 0.0 END");
            params.put("commercialGrape", grapeVariety);
        }
        if (Objects.nonNull(wineType) && !wineType.isBlank()) {
            score.append(" + CASE WHEN w.wine_type = CAST(:commercialType AS VARCHAR) "
                    + "THEN 0.03 ELSE 0.0 END");
            params.put("commercialType", wineType.toUpperCase(Locale.ROOT));
        }
        String sql = "SELECT w.* FROM wines w WHERE w.is_active = true AND ("
                + String.join(" OR ", predicates) + ") ORDER BY " + score
                + " DESC, w.name ASC, w.id ASC LIMIT :commercialLimit";
        params.put("commercialLimit", limit);
        Query query = entityManager.createNativeQuery(
                sql, WineJpaEntity.class);
        params.forEach(query::setParameter);
        query.setHint("jakarta.persistence.query.timeout", LABEL_QUERY_TIMEOUT_MS);
        List<WineJpaEntity> results = query.getResultList();
        return results.stream().map(WinePersistenceMapper::toDomain).toList();
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private static String unaccented(String textExpression) {
        return UNACCENT_FUNCTION + "(" + textExpression + ")";
    }

    private static String accentTolerantQuery(String tsQueryFunction, String textExpression) {
        return "(" + tsQueryFunction + "('simple', " + unaccented(textExpression) + ") || "
                + tsQueryFunction + "('simple', " + textExpression + "))";
    }

    private static String accentTolerantLike(String column, String patternExpression) {
        return "(" + column + " LIKE " + unaccented(patternExpression) + " OR " + column + " LIKE "
                + patternExpression + ")";
    }

    private static String winePredicate(boolean includeInactive) {
        return activePredicate("w", includeInactive);
    }

    private static String activePredicate(String alias, boolean includeInactive) {
        return includeInactive ? "TRUE" : alias + ".is_active = true";
    }

    private static boolean isPresent(String value) {
        return Objects.nonNull(value) && !value.isBlank();
    }

    private static boolean hasWineFilters(String wineType, UUID wineryId, String country, String region,
                                          String grapeVariety) {
        return isPresent(wineType) || Objects.nonNull(wineryId) || isPresent(country) || isPresent(region)
                || isPresent(grapeVariety);
    }

    /**
     * Wines in name order, then ID, so wines sharing a name keep one order across offset pages. Each read follows a
     * partial name index, so a page never sorts the catalog (only wines of equal name are sorted by ID): the public
     * catalog reads active wines; the staff listing merges the first {@code pageWindow} active and inactive wines
     * (V61), because no index covers every wine.
     */
    private static String pageRowsByName(boolean includeInactive) {
        String active = "SELECT w.id, w.name FROM wines w WHERE w.is_active = true";
        if (!includeInactive) {
            return active;
        }
        return "(" + active + " ORDER BY " + NAME_ORDER + " LIMIT :pageWindow) UNION ALL "
                + "(SELECT w.id, w.name FROM wines w WHERE w.is_active = false "
                + "ORDER BY " + NAME_ORDER + " LIMIT :pageWindow)";
    }

    private PageResult<Wine> searchAll(Pageable pageable, boolean includeInactive) {
        long estimatedCount = estimateWinesCount(includeInactive);
        if (estimatedCount == 0) {
            return PageResult.empty();
        }
        int offset = Math.toIntExact(pageable.getOffset());
        int limit = pageable.getPageSize();
        Query dataQuery = entityManager.createNativeQuery(
                "WITH page_ids AS (SELECT page_rows.id, page_rows.name FROM ("
                        + pageRowsByName(includeInactive)
                        + ") page_rows ORDER BY page_rows.name ASC, page_rows.id ASC "
                        + "OFFSET :pageOffset LIMIT :pageLimit) "
                        + "SELECT w.* FROM page_ids page JOIN wines w ON w.id = page.id "
                        + "ORDER BY page.name ASC, page.id ASC",
                WineJpaEntity.class);
        if (includeInactive) {
            dataQuery.setParameter("pageWindow", offset + limit);
        }
        dataQuery.setParameter("pageOffset", offset);
        dataQuery.setParameter("pageLimit", limit);
        dataQuery.setHint(
                "jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        @SuppressWarnings("unchecked")
        List<WineJpaEntity> results = dataQuery.getResultList();
        return PageMapper.toPageResult(
                new PageImpl<>(results, pageable, estimatedCount).map(WinePersistenceMapper::toDomain));
    }

    @SuppressWarnings("unchecked")
    private PageResult<Wine> searchWithFiltersOnly(String wineType, UUID wineryId,
                                                    String country, String region,
                                                    String grapeVariety, Pageable pageable,
                                                    boolean includeInactive) {
        if (isPresent(grapeVariety)) {
            return searchGrapePage(wineType, wineryId, country, region, grapeVariety, pageable,
                    includeInactive);
        }
        Map<String, Object> params = new HashMap<>();
        String filters = buildWineFilterPredicates(
                wineType, wineryId, country, region, grapeVariety, params);
        params.put("pageOffset", Math.toIntExact(pageable.getOffset()));
        params.put("pageLimit", pageable.getPageSize() + 1);

        Query dataQuery = entityManager.createNativeQuery(
                "WITH page_ids AS ("
                        + "SELECT w.id, w.name FROM wines w "
                        + "WHERE " + winePredicate(includeInactive) + filters
                        + " ORDER BY " + NAME_ORDER + " OFFSET :pageOffset LIMIT :pageLimit"
                        + ") SELECT w.* FROM page_ids page "
                        + "JOIN wines w ON w.id = page.id ORDER BY page.name ASC, page.id ASC",
                WineJpaEntity.class);
        params.forEach(dataQuery::setParameter);
        dataQuery.setHint(
                "jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        List<WineJpaEntity> results = dataQuery.getResultList();
        return toEstimatedPageResult(results, pageable);
    }

    /**
     * A grape filter without text, in name order. Each grape key matching the filter is walked in name order
     * through {@code idx_wine_grape_search_name_page} (V86), at most {@link #GRAPE_WALK_LIMIT} entries per key,
     * checking the other filters on the index entry. The first {@code offset + size + 1} matches of every key
     * contain the page, so a common grape reads a page's worth of entries instead of every wine of the grape.
     * When a key reaches the walk limit with fewer matches (the other filters are sparse within the grape), the
     * page comes from the exact filtered set instead, which is then small.
     */
    @SuppressWarnings("unchecked")
    private PageResult<Wine> searchGrapePage(String wineType, UUID wineryId, String country, String region,
                                             String grapeVariety, Pageable pageable, boolean includeInactive) {
        Map<String, Object> params = new HashMap<>();
        String filters = buildFilterPredicates(
                "g", wineType, wineryId, country, region, null, params);
        int pageWindow = Math.toIntExact(pageable.getOffset()) + pageable.getPageSize() + 1;
        params.put("grapeVariety", grapeVariety);
        params.put("walkLimit", GRAPE_WALK_LIMIT);
        params.put("pageWindow", pageWindow);
        params.put("keyWindow", pageWindow + 1);
        params.put("pageOffset", Math.toIntExact(pageable.getOffset()));
        params.put("pageLimit", pageable.getPageSize() + 1);

        Query walkQuery = entityManager.createNativeQuery(
                "WITH grape_keys AS MATERIALIZED (SELECT k.grape_key FROM wine_grape_keys k "
                        + "WHERE k.grape_key ILIKE CONCAT('%', CAST(:grapeVariety AS VARCHAR), '%')), "
                        + "walked AS (SELECT k.grape_key, walk.wine_id, walk.name, walk.passes, walk.position "
                        + "FROM grape_keys k CROSS JOIN LATERAL (SELECT scanned.wine_id, scanned.name, "
                        + "scanned.passes, scanned.position FROM (SELECT g.wine_id, g.name, ("
                        + activePredicate("g", includeInactive) + filters
                        + ") AS passes, row_number() OVER (ORDER BY g.name, g.wine_id) AS position "
                        + "FROM wine_grape_search g WHERE g.grape_key = k.grape_key "
                        + "ORDER BY g.name, g.wine_id LIMIT :walkLimit) scanned "
                        + "WHERE scanned.passes OR scanned.position = :walkLimit LIMIT :keyWindow) walk), "
                        + "key_state AS (SELECT bool_or(reached_limit AND matched < :pageWindow) AS incomplete "
                        + "FROM (SELECT count(*) FILTER (WHERE passes) AS matched, "
                        + "bool_or(position = :walkLimit) AS reached_limit FROM walked GROUP BY grape_key) keys), "
                        + "page AS (SELECT wine_id, MIN(name) AS name FROM walked WHERE passes GROUP BY wine_id "
                        + "ORDER BY name, wine_id OFFSET :pageOffset LIMIT :pageLimit) "
                        + "SELECT page.wine_id, COALESCE(key_state.incomplete, false) AS incomplete "
                        + "FROM key_state LEFT JOIN page ON true ORDER BY page.name, page.wine_id");
        params.forEach(walkQuery::setParameter);
        walkQuery.setHint("jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        List<Object[]> rows = walkQuery.getResultList();
        if (Boolean.TRUE.equals(rows.getFirst()[1])) {
            return searchExactFilteredGrapePage(wineType, wineryId, country, region, grapeVariety, pageable,
                    includeInactive);
        }
        List<UUID> pageIds = rows.stream()
                .map(row -> (UUID) row[0])
                .filter(Objects::nonNull)
                .toList();
        return toEstimatedPageResult(hydrateInOrder(pageIds), pageable);
    }

    @SuppressWarnings("unchecked")
    private PageResult<Wine> searchExactFilteredGrapePage(String wineType, UUID wineryId, String country,
                                                          String region, String grapeVariety, Pageable pageable,
                                                          boolean includeInactive) {
        Map<String, Object> params = new HashMap<>();
        String filters = buildFilterPredicates(
                "catalog", wineType, wineryId, country, region, grapeVariety, params);
        params.put("pageOffset", Math.toIntExact(pageable.getOffset()));
        params.put("pageLimit", pageable.getPageSize() + 1);
        Query dataQuery = entityManager.createNativeQuery(
                "WITH page_ids AS (SELECT catalog.wine_id, catalog.name FROM " + FILTERED_CATALOG + " catalog "
                        + "WHERE " + activePredicate("catalog", includeInactive) + filters
                        + " ORDER BY catalog.name, catalog.wine_id OFFSET :pageOffset LIMIT :pageLimit) "
                        + "SELECT w.* FROM page_ids page JOIN wines w ON w.id = page.wine_id "
                        + "ORDER BY page.name, page.wine_id",
                WineJpaEntity.class);
        params.forEach(dataQuery::setParameter);
        dataQuery.setHint("jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        List<WineJpaEntity> results = dataQuery.getResultList();
        return toEstimatedPageResult(results, pageable);
    }

    /** Loads the page's wines by primary key and keeps the order the page query decided. */
    @SuppressWarnings("unchecked")
    private List<WineJpaEntity> hydrateInOrder(List<UUID> pageIds) {
        if (pageIds.isEmpty()) {
            return List.of();
        }
        Query query = entityManager.createNativeQuery(
                "SELECT w.* FROM wines w WHERE w.id IN (:pageIds)", WineJpaEntity.class);
        query.setParameter("pageIds", pageIds);
        query.setHint("jakarta.persistence.query.timeout", CATALOG_PREFIX_QUERY_TIMEOUT_MS);
        Map<UUID, WineJpaEntity> byId = new HashMap<>();
        for (WineJpaEntity entity : (List<WineJpaEntity>) query.getResultList()) {
            byId.put(entity.getId(), entity);
        }
        return pageIds.stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    @SuppressWarnings("unchecked")
    private PageResult<Wine> searchWithTextAndFilters(String[] words, String wineType, UUID wineryId,
                                                       String country, String region,
                                                       String grapeVariety, Pageable pageable,
                                                       boolean includeInactive,
                                                       WineSearchRefinement refinement) {
        List<CatalogSearchTier> identityTiers = containsShortSearchWord(words)
                ? List.of(CatalogSearchTier.CONTAINMENT, CatalogSearchTier.PREFIX)
                : List.of(CatalogSearchTier.PREFIX, CatalogSearchTier.CONTAINMENT);
        for (CatalogSearchTier tier : identityTiers) {
            PageResult<Wine> matches = executeCatalogSearchTier(
                    tier, words, wineType, wineryId,
                    country, region, grapeVariety, pageable, includeInactive, refinement);
            if (!matches.content().isEmpty()) {
                return matches;
            }
        }

        return executeCatalogSearchTier(
                CatalogSearchTier.FUZZY, words, wineType, wineryId,
                country, region, grapeVariety, pageable, includeInactive, refinement);
    }

    /** Scan settings of a tier's statement: see {@link #PIN_CANDIDATE_SCAN} and {@link #RESTORE_PARALLEL_SCANS}. */
    private void applyCandidateScanSettings(CatalogSearchTier tier) {
        entityManager.createNativeQuery(tier == CatalogSearchTier.FUZZY ? RESTORE_PARALLEL_SCANS : PIN_CANDIDATE_SCAN)
                .getSingleResult();
    }

    private boolean containsShortSearchWord(String[] words) {
        return Arrays.stream(words)
                .map(word -> word.toLowerCase(Locale.ROOT)
                        .replaceAll("[^\\p{L}\\p{N}]+", ""))
                .anyMatch(word -> word.length() <= MAX_SUBSTRING_COMPATIBILITY_LENGTH);
    }

    /**
     * Executes one stage of the catalog search chain. Exact/prefix identity is
     * deliberately evaluated before substring and typo-tolerant fallbacks so a
     * selective query never pays for broad trigram branches.
     */
    @SuppressWarnings("unchecked")
    private PageResult<Wine> executeCatalogSearchTier(
            CatalogSearchTier tier, String[] words, String wineType, UUID wineryId,
            String country, String region, String grapeVariety, Pageable pageable,
            boolean includeInactive, WineSearchRefinement refinement) {
        applyCandidateScanSettings(tier);
        Map<String, Object> params = new HashMap<>();
        final String activeWine = winePredicate(includeInactive);
        boolean refined = !refinement.isEmpty();
        String searchText = String.join(" ", words);
        String searchTsQuery = Arrays.stream(words)
                .map(this::toPrefixTsQuery)
                .collect(Collectors.joining(" & "));
        List<String> containmentPredicates = new ArrayList<>();
        if (tier == CatalogSearchTier.CONTAINMENT) {
            for (int index = 0; index < words.length; index++) {
                String parameter = "containedWord" + index;
                containmentPredicates.add(
                        accentTolerantLike("catalog.search_text", "CAST(:" + parameter + " AS TEXT)"));
                params.put(parameter, "%" + words[index].toLowerCase(Locale.ROOT) + "%");
            }
        }
        // Every page within the first MIN_CATALOG_CANDIDATE_LIMIT results ranks the same candidates (plus one, the
        // next-page probe of the last of those pages), so the pages of that window never repeat or skip a wine.
        int candidateLimit = Math.max(
                MIN_CATALOG_CANDIDATE_LIMIT,
                Math.toIntExact(pageable.getOffset()) + pageable.getPageSize()) + 1;
        // Every tier binds the whole search: the prefix and substring tiers score the phrase, the typo tier matches it.
        params.put("searchText", searchText);
        if (tier == CatalogSearchTier.PREFIX) {
            params.put("searchTsQuery", searchTsQuery);
        }
        params.put("candidateLimit", candidateLimit);
        boolean filtered = hasWineFilters(wineType, wineryId, country, region, grapeVariety);
        String candidateBranches;
        if (filtered) {
            String catalogFilters = buildFilterPredicates(
                    "catalog", wineType, wineryId, country, region, grapeVariety, params);
            if (refined) {
                catalogFilters += " AND EXISTS (SELECT 1 FROM wines rw WHERE rw.id = catalog.wine_id"
                        + refinementPredicates("rw", refinement, params) + ")";
            }
            candidateBranches = filteredCandidateBranches(
                    tier, containmentPredicates, catalogFilters, includeInactive);
        } else {
            candidateBranches = unfilteredCandidateBranches(
                    tier, containmentPredicates, activeWine, includeInactive,
                    refinementPredicates("w", refinement, params));
        }

        Query dataQuery;
        if (refined) {
            // Candidates are bounded per branch, so the requested order sorts at most a few thousand rows.
            SortKey key = SortKey.of(refinement.sortBy());
            String requestedOrder = Objects.isNull(key) ? "" : key.order("w", refinement.descending());
            dataQuery = entityManager.createNativeQuery("WITH candidate_scores AS ("
                    + candidateBranches
                    + "), page AS (SELECT wine_id, MAX(relevance) AS relevance "
                    + "FROM candidate_scores GROUP BY wine_id) "
                    + "SELECT w.* FROM page JOIN wines w ON w.id = page.wine_id WHERE " + activeWine
                    + " ORDER BY " + requestedOrder + "page.relevance DESC, w.name ASC, w.id ASC "
                    + "OFFSET :pageOffset LIMIT :pageLimit",
                    WineJpaEntity.class);
            params.put("pageOffset", Math.toIntExact(pageable.getOffset()));
            params.put("pageLimit", pageable.getPageSize() + 1);
            params.forEach(dataQuery::setParameter);
        } else if (filtered) {
            // Same order as the unfiltered statement: every candidate carries its wine's name (the read model's
            // name equals the wine's), so only the page's wines are loaded.
            dataQuery = entityManager.createNativeQuery("WITH candidate_scores AS ("
                    + candidateBranches
                    + "), page AS (SELECT wine_id, MAX(name) AS name, MAX(relevance) AS relevance "
                    + "FROM candidate_scores GROUP BY wine_id "
                    + "ORDER BY relevance DESC, name ASC, wine_id ASC OFFSET :pageOffset LIMIT :pageLimit) "
                    + "SELECT w.* FROM page JOIN wines w ON w.id = page.wine_id "
                    + "ORDER BY page.relevance DESC, page.name ASC, page.wine_id ASC",
                    WineJpaEntity.class);
            params.put("pageOffset", Math.toIntExact(pageable.getOffset()));
            params.put("pageLimit", pageable.getPageSize() + 1);
            params.forEach(dataQuery::setParameter);
        } else {
            String dataSql = "WITH candidate_scores AS ("
                    + candidateBranches
                    + "), candidate_ids AS ("
                    + "SELECT wine_id, MAX(relevance) AS relevance "
                    + "FROM candidate_scores GROUP BY wine_id"
                    + ") SELECT w.* "
                    + "FROM candidate_ids candidates JOIN wines w "
                    + "ON w.id = candidates.wine_id WHERE " + activeWine
                    + " ORDER BY candidates.relevance DESC, w.name ASC, w.id ASC";
            dataQuery = entityManager.createNativeQuery(dataSql, WineJpaEntity.class);
            params.forEach(dataQuery::setParameter);
            dataQuery.setFirstResult((int) pageable.getOffset());
            dataQuery.setMaxResults(pageable.getPageSize() + 1);
        }
        dataQuery.setHint(
                "jakarta.persistence.query.timeout",
                tier == CatalogSearchTier.PREFIX
                        ? CATALOG_PREFIX_QUERY_TIMEOUT_MS
                        : CATALOG_FALLBACK_QUERY_TIMEOUT_MS);
        List<WineJpaEntity> results = dataQuery.getResultList();
        return toEstimatedPageResult(results, pageable);
    }

    /**
     * The tier's candidates when no filter applies: the statements are unchanged since before V86. {@code filters}
     * holds the refinement predicates over {@code w}, empty for a search without refinement.
     */
    private static String unfilteredCandidateBranches(CatalogSearchTier tier, List<String> containmentPredicates,
                                                      String activeWine, boolean includeInactive,
                                                      String filters) {
        return switch (tier) {
            case PREFIX -> "(SELECT w.id AS wine_id, "
                + "2.0 + ts_rank_cd(catalog.search_vector, "
                + PREFIX_QUERY + ") "
                + "+ CASE WHEN LOWER(w.name) = LOWER(CAST(:searchText AS TEXT)) "
                + "THEN 2.0 ELSE 0.0 END + " + PHRASE_BONUS + " AS relevance "
                + "FROM wine_catalog_search catalog "
                + "JOIN wines w ON w.id = catalog.wine_id "
                + "WHERE " + activeWine + " "
                + "AND catalog.search_vector @@ "
                + PREFIX_QUERY + " "
                + filters
                + " LIMIT :candidateLimit)";
            case CONTAINMENT -> "(SELECT w.id AS wine_id, 1.5 + " + PHRASE_BONUS + " AS relevance "
                + "FROM wine_catalog_search catalog "
                + "JOIN wines w ON w.id = catalog.wine_id "
                + "WHERE " + activeWine + " AND "
                + String.join(" AND ", containmentPredicates)
                + filters
                + " LIMIT :candidateLimit)";
            case FUZZY -> fuzzyCandidateBranches(filters, includeInactive);
        };
    }

    /**
     * The tier's candidates when filters apply. Text and filters are conditions on one read model, so the
     * multicolumn GIN of V86 intersects them and only matching rows are read; the previous statements joined the
     * catalog to wines and let PostgreSQL walk every wine of a country or every text match (#531). Relevance is
     * computed from the same values: the read model's name equals the wine's name. The typo-tolerant tier reads
     * wine names from the read model too, and joins similar winery names to the read model's filtered rows.
     */
    private static String filteredCandidateBranches(CatalogSearchTier tier, List<String> containmentPredicates,
                                                    String catalogFilters, boolean includeInactive) {
        String activeCatalog = activePredicate("catalog", includeInactive);
        return switch (tier) {
            case PREFIX -> "(SELECT catalog.wine_id, catalog.name, "
                + "2.0 + ts_rank_cd(catalog.search_vector, "
                + PREFIX_QUERY + ") "
                + "+ CASE WHEN LOWER(catalog.name) = LOWER(CAST(:searchText AS TEXT)) "
                + "THEN 2.0 ELSE 0.0 END + " + PHRASE_BONUS + " AS relevance "
                + "FROM " + FILTERED_CATALOG + " catalog "
                + "WHERE " + activeCatalog + " "
                + "AND catalog.search_vector @@ "
                + PREFIX_QUERY
                + catalogFilters
                + " LIMIT :candidateLimit)";
            case CONTAINMENT -> "(SELECT catalog.wine_id, catalog.name, 1.5 + " + PHRASE_BONUS + " AS relevance "
                + "FROM " + FILTERED_CATALOG + " catalog "
                + "WHERE " + activeCatalog + " AND "
                + String.join(" AND ", containmentPredicates)
                + catalogFilters
                + " LIMIT :candidateLimit)";
            case FUZZY -> includeInactive
                ? String.join(" UNION ALL ",
                    filteredFuzzyWineNameBranch("catalog.is_active = true", catalogFilters),
                    filteredFuzzyWineNameBranch("catalog.is_active = false", catalogFilters),
                    filteredFuzzyWineryNameBranch("wy.is_active = true", catalogFilters),
                    filteredFuzzyWineryNameBranch("wy.is_active = false", catalogFilters))
                : filteredFuzzyWineNameBranch("catalog.is_active = true", catalogFilters) + " UNION ALL "
                    + filteredFuzzyWineryNameBranch("wy.is_active = true AND catalog.is_active = true",
                        catalogFilters);
        };
    }

    private static String filteredFuzzyWineNameBranch(String scope, String catalogFilters) {
        return "(SELECT catalog.wine_id, catalog.name, "
                + "1.0 + similarity(catalog.name, CAST(:searchText AS TEXT)) "
                + "AS relevance FROM " + FILTERED_CATALOG + " catalog "
                + "WHERE " + scope + " "
                + "AND catalog.name % CAST(:searchText AS TEXT)"
                + catalogFilters
                + " ORDER BY relevance DESC, catalog.wine_id ASC LIMIT :candidateLimit)";
    }

    private static String filteredFuzzyWineryNameBranch(String scope, String catalogFilters) {
        return "(SELECT catalog.wine_id, catalog.name, "
                + "0.75 + similarity(wy.name, CAST(:searchText AS TEXT)) "
                + "AS relevance FROM wineries wy "
                + "JOIN " + FILTERED_CATALOG + " catalog ON catalog.winery_id = wy.id "
                + "WHERE " + scope + " "
                + "AND wy.name % CAST(:searchText AS TEXT)"
                + catalogFilters
                + " ORDER BY relevance DESC, catalog.wine_id ASC LIMIT :candidateLimit)";
    }

    /**
     * Typo-tolerant candidates by wine name and by winery name. Only partial trigram indexes exist (active rows
     * since V3, inactive rows since V85), so the staff search reads active and inactive rows in separate
     * branches, each served by its own index; one branch over every row would compare every name (#519).
     */
    private static String fuzzyCandidateBranches(String filters, boolean includeInactive) {
        if (!includeInactive) {
            return fuzzyWineNameBranch("w.is_active = true", filters) + " UNION ALL "
                    + fuzzyWineryNameBranch("wy.is_active = true AND w.is_active = true", filters);
        }
        return String.join(" UNION ALL ",
                fuzzyWineNameBranch("w.is_active = true", filters),
                fuzzyWineNameBranch("w.is_active = false", filters),
                fuzzyWineryNameBranch("wy.is_active = true", filters),
                fuzzyWineryNameBranch("wy.is_active = false", filters));
    }

    private static String fuzzyWineNameBranch(String scope, String filters) {
        return "(SELECT w.id AS wine_id, "
                + "1.0 + similarity(w.name, CAST(:searchText AS TEXT)) "
                + "AS relevance FROM wines w "
                + "WHERE " + scope + " "
                + "AND w.name % CAST(:searchText AS TEXT) "
                + filters
                + " ORDER BY relevance DESC, w.id ASC LIMIT :candidateLimit)";
    }

    private static String fuzzyWineryNameBranch(String scope, String filters) {
        return "(SELECT w.id AS wine_id, "
                + "0.75 + similarity(wy.name, CAST(:searchText AS TEXT)) "
                + "AS relevance FROM wineries wy "
                + "JOIN wines w ON w.winery_id = wy.id "
                + "WHERE " + scope + " "
                + "AND wy.name % CAST(:searchText AS TEXT) "
                + filters
                + " ORDER BY relevance DESC, w.id ASC LIMIT :candidateLimit)";
    }

    private PageResult<Wine> toEstimatedPageResult(List<WineJpaEntity> results, Pageable pageable) {
        boolean hasNextPage = results.size() > pageable.getPageSize();
        List<WineJpaEntity> pageResults = hasNextPage
                ? results.subList(0, pageable.getPageSize())
                : results;
        long total = pageable.getOffset() + pageResults.size() + (hasNextPage ? 1 : 0);

        return PageResult.of(
                pageResults.stream().map(WinePersistenceMapper::toDomain).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                total);
    }

    /**
     * Produces predicates over the wine table only. Country and region names are resolved to their ids first, so
     * the page reads the wine composite indexes: with one id the filter is an equality that
     * {@code idx_wines_active_country_name_page} (or the region index) returns in name order. A subquery hid the
     * id from the planner, which then walked every active wine in name order looking for the country and timed out
     * for a country with few or no wines. A name that matches no country or region matches no wine.
     */
    private String buildWineFilterPredicates(
            String wineType, UUID wineryId, String country, String region,
            String grapeVariety, Map<String, Object> params) {
        StringBuilder filters = new StringBuilder();
        if (Objects.nonNull(wineType) && !wineType.isBlank()) {
            filters.append(" AND w.wine_type = CAST(:wineType AS VARCHAR)");
            params.put("wineType", wineType.toUpperCase(Locale.ROOT));
        }
        if (Objects.nonNull(wineryId)) {
            filters.append(" AND w.winery_id = :wineryId");
            params.put("wineryId", wineryId);
        }
        if (Objects.nonNull(country) && !country.isBlank()) {
            appendReferenceFilter(filters, "w.country_id", COUNTRY_IDS_BY_NAME, country, "countryIds", params);
        }
        if (Objects.nonNull(region) && !region.isBlank()) {
            appendReferenceFilter(filters, "w.region_id", REGION_IDS_BY_NAME, region, "regionIds", params);
        }
        if (Objects.nonNull(grapeVariety) && !grapeVariety.isBlank()) {
            filters.append(" AND CAST(w.grapes AS TEXT) ILIKE CONCAT('%', ")
                    .append("CAST(:grapeVariety AS VARCHAR), '%')");
            params.put("grapeVariety", grapeVariety);
        }
        return filters.toString();
    }

    @SuppressWarnings("unchecked")
    private void appendReferenceFilter(StringBuilder filters, String column, String idsByName, String name,
                                       String parameter, Map<String, Object> params) {
        Query query = entityManager.createNativeQuery(idsByName);
        query.setParameter("name", name);
        List<UUID> ids = ((List<Object>) query.getResultList()).stream().map(UUID.class::cast).toList();
        if (ids.isEmpty()) {
            filters.append(" AND FALSE");
            return;
        }
        filters.append(" AND ").append(column).append(" IN (:").append(parameter).append(")");
        params.put(parameter, ids);
    }

    /**
     * Filter predicates over a V86 read model ({@code catalog} for {@code wine_catalog_filter_search},
     * {@code g} for {@code wine_grape_search}), with the same parameters as the wine predicates. Country and region
     * names are resolved to ids before the scan ({@code ANY(ARRAY(...))} runs once), so they are index conditions.
     * A null grape leaves the grape out: the grape index matches grapes through its keys.
     */
    private static String buildFilterPredicates(
            String alias, String wineType, UUID wineryId, String country, String region,
            String grapeVariety, Map<String, Object> params) {
        StringBuilder filters = new StringBuilder();
        if (isPresent(wineType)) {
            filters.append(" AND ").append(alias).append(".wine_type = CAST(:wineType AS VARCHAR)");
            params.put("wineType", wineType.toUpperCase(Locale.ROOT));
        }
        if (Objects.nonNull(wineryId)) {
            filters.append(" AND ").append(alias).append(".winery_id = :wineryId");
            params.put("wineryId", wineryId);
        }
        if (isPresent(country)) {
            filters.append(" AND ").append(alias).append(".country_id = ANY(ARRAY(SELECT c_filter.id ")
                    .append("FROM countries c_filter ")
                    .append("WHERE LOWER(c_filter.name) = LOWER(CAST(:country AS VARCHAR))))");
            params.put("country", country);
        }
        if (isPresent(region)) {
            filters.append(" AND ").append(alias).append(".region_id = ANY(ARRAY(SELECT r_filter.id ")
                    .append("FROM regions r_filter ")
                    .append("WHERE LOWER(r_filter.name) = LOWER(CAST(:region AS VARCHAR))))");
            params.put("region", region);
        }
        if (isPresent(grapeVariety)) {
            filters.append(" AND ").append(alias).append(".grapes_text ILIKE CONCAT('%', ")
                    .append("CAST(:grapeVariety AS VARCHAR), '%')");
            params.put("grapeVariety", grapeVariety);
        }
        return filters.toString();
    }

    private List<Wine> findByVisualCues(String grapeVariety, String wineType, Integer vintage, int limit) {
        StringBuilder predicates = new StringBuilder("WHERE w.is_active = true");
        Map<String, Object> params = new HashMap<>();
        boolean hasFilter = false;

        if (Objects.nonNull(wineType) && !wineType.isBlank()) {
            predicates.append(" AND w.wine_type = CAST(:wineType AS VARCHAR)");
            params.put("wineType", wineType.toUpperCase());
            hasFilter = true;
        }
        if (Objects.nonNull(grapeVariety) && !grapeVariety.isBlank()) {
            predicates.append(" AND CAST(w.grapes AS TEXT) ILIKE CONCAT('%', CAST(:grapeVariety AS VARCHAR), '%')");
            params.put("grapeVariety", grapeVariety);
            hasFilter = true;
        }
        if (Objects.nonNull(vintage)) {
            predicates.append(" AND w.vintage = :vintage");
            params.put("vintage", vintage);
            hasFilter = true;
        }
        if (!hasFilter) {
            return List.of();
        }

        String sql = "WITH candidate_ids AS (SELECT w.id, w.rating_average, "
                + "w.rating_count FROM wines w " + predicates
                + " ORDER BY w.rating_average DESC NULLS LAST, "
                + "w.rating_count DESC NULLS LAST LIMIT :resultLimit) "
                + "SELECT w.* FROM candidate_ids candidates "
                + "JOIN wines w ON w.id = candidates.id "
                + "ORDER BY candidates.rating_average DESC NULLS LAST, "
                + "candidates.rating_count DESC NULLS LAST";
        params.put("resultLimit", limit);

        Query query = entityManager.createNativeQuery(sql, WineJpaEntity.class);
        params.forEach(query::setParameter);
        query.setHint("jakarta.persistence.query.timeout", LABEL_QUERY_TIMEOUT_MS);
        @SuppressWarnings("unchecked")
        List<WineJpaEntity> results = query.getResultList();
        return results.stream().map(WinePersistenceMapper::toDomain).toList();
    }

    private String[] parseSearchWords(String searchTerm) {
        if (Objects.isNull(searchTerm) || searchTerm.isBlank()) {
            return null;
        }
        String[] words = searchTerm.trim().split("\\s+");
        List<String> searchableWords = new ArrayList<>();
        for (String word : words) {
            String normalized = word.trim();
            if (!normalized.isBlank() && Objects.nonNull(toPrefixTsQuery(normalized))) {
                searchableWords.add(normalized);
            }
        }
        return searchableWords.isEmpty() ? null : searchableWords.toArray(String[]::new);
    }

    private String toPrefixTsQuery(String word) {
        String normalized = word
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", "");
        if (normalized.isBlank()) {
            return null;
        }
        return normalized + ":*";
    }

    private long estimateWinesCount(boolean includeInactive) {
        try {
            Query q = entityManager.createNativeQuery(
                    "SELECT reltuples::bigint FROM pg_class WHERE relname = 'wines'");
            long estimate = ((Number) q.getSingleResult()).longValue();
            if (estimate > 0) {
                return estimate;
            }
        } catch (Exception ignored) {
        }
        Query q = entityManager.createNativeQuery(
                includeInactive
                        ? "SELECT COUNT(*) FROM wines"
                        : "SELECT COUNT(*) FROM wines WHERE is_active = true");
        return ((Number) q.getSingleResult()).longValue();
    }
}
