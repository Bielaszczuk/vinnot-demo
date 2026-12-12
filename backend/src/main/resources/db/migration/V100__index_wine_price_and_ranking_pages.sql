-- Wine pages that read the whole table (#556).
--
-- * Price: GET /wines honours minPrice, maxPrice and a price order since #556, but no index covered the price
--   columns, so a price filter or price order without text read every wine (about 300 ms on a 1.72M-wine copy of
--   the catalog, more on the production host). Few wines have a price, so a partial index over priced active
--   wines stays small; every price predicate of the search implies its condition, and the included name and ID
--   let a price page sort the matches without visiting one table page per priced wine.
-- * Rankings: the featured, top-rated, recent, popular and recommended pages now end their order with the wine ID
--   so offset pages are stable (#556). The previous ranking indexes stopped at the rating or date columns, and
--   nearly every wine shares the same rating (none) and creation time (the catalog import), so PostgreSQL read the
--   whole table and sorted it for every first page. Each ranking index is rebuilt with the ID as its last key, so
--   a page reads its rows in order and stops at the page size.
--
-- Same runtime profile as V86 (0.65 CPU, 384 MB container): no parallel workers and a 16MB maintenance_work_mem,
-- so index builds spill to disk instead of growing the backend. The migration is one transaction: building an
-- index takes a SHARE lock on wines (reads, including catalog searches, continue; wine writes wait until commit),
-- and the superseded indexes are dropped last, so their ACCESS EXCLUSIVE lock is held only until the commit.
SET LOCAL maintenance_work_mem = '16MB';
SET LOCAL max_parallel_maintenance_workers = 0;
SET LOCAL lock_timeout = '30s';

CREATE INDEX idx_wines_active_price_range
    ON public.wines (price_min, price_max) INCLUDE (name, id)
    WHERE is_active = true AND (price_min IS NOT NULL OR price_max IS NOT NULL);

CREATE INDEX idx_wines_active_created_page
    ON public.wines (created_at DESC, id)
    WHERE is_active = true;

CREATE INDEX idx_wines_active_rating_page
    ON public.wines (rating_average DESC, id)
    WHERE is_active = true;

CREATE INDEX idx_wines_active_popular_page
    ON public.wines (rating_count DESC, rating_average DESC, id)
    WHERE is_active = true;

CREATE INDEX idx_wines_active_recommended_page
    ON public.wines (is_featured DESC, rating_average DESC, rating_count DESC, id)
    WHERE is_active = true;

DROP INDEX public.idx_wines_active_created_desc;
DROP INDEX public.idx_wines_active_rating_desc;
DROP INDEX public.idx_wines_active_popular;
DROP INDEX public.idx_wines_active_recommended;

ANALYZE public.wines;
