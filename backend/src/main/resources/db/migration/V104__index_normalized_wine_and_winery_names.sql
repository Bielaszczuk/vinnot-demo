-- Relevance order of the catalog text search (#556). A search ranked only the first 500 matches in table order,
-- so for a common word ("malbec" matches over 20,000 wines) a wine named exactly like the search, or the wines of
-- a winery with that name, were often not among the ranked candidates. The search now reads its best classes in
-- rank order through two indexes over the same normalization as the search read models (unaccented, lower case):
--
--   * idx_wines_search_name_page: wine names in byte order, then the ID. Wines whose name equals the search, then
--     the wines whose name starts with it, are one range of this index, read in rank order and stopped at the page
--     window. The C collation lets a range scan serve a prefix; is_active is included so the public search checks
--     it on the index entry. Inactive wines stay in the index for the staff search.
--   * idx_wineries_search_name_trgm: winery names, for wineries whose name equals the search (or a part of it, for
--     "winery + wine" searches) and wineries whose name holds the search.
--
-- Same runtime profile as V86 and V100 (0.65 CPU, 384 MB container): no parallel workers and a 16MB
-- maintenance_work_mem, so the builds spill to disk instead of growing the backend. On a 1.72M-wine copy of the
-- catalog the wine index takes about 100 MB and both builds finish in under ten seconds on a laptop. The migration
-- is one transaction: building an index takes a SHARE lock (reads, including catalog searches, continue; wine and
-- winery writes wait until commit).
SET LOCAL maintenance_work_mem = '16MB';
SET LOCAL max_parallel_maintenance_workers = 0;
SET LOCAL lock_timeout = '30s';

CREATE INDEX idx_wines_search_name_page
    ON public.wines ((lower(public.catalog_search_unaccent(name)) COLLATE "C"), id)
    INCLUDE (is_active);

CREATE INDEX idx_wineries_search_name_trgm
    ON public.wineries USING gin (lower(public.catalog_search_unaccent(name)) public.gin_trgm_ops);

ANALYZE public.wines;
ANALYZE public.wineries;
