-- Drops the V104 indexes (#556). The relevance order that read them was withdrawn before release: on the 2 GB
-- development host, whose memory does not hold the catalog, its index walks and per-row checks read thousands of
-- random pages and took seconds (deep pages and filtered searches up to 11 s, past the 2 s timeout), while the
-- previous statements answer the same searches in tens to hundreds of milliseconds. Nothing reads these indexes
-- any more, and keeping them would only slow every wine and winery write. V104 stays because development already
-- applied it.
SET LOCAL lock_timeout = '30s';

DROP INDEX IF EXISTS public.idx_wines_search_name_page;
DROP INDEX IF EXISTS public.idx_wineries_search_name_trgm;
