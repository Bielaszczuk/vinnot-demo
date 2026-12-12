-- Staff winery list ordered by founding year (#556).
--
-- GET /admin/wineries accepts sortBy=establishedYear since #556. The list reads active wineries (195K rows in the
-- catalog copy) ordered by established_year with wineries without a year last in both directions, then by ID. No
-- index covered the column, so every page read and sorted all active wineries. A descending NULLS LAST order is not
-- the backward reading of an ascending index, so each direction gets its own partial index; both end with the ID,
-- so a page reads its rows in order and stops at the page size. Same runtime profile as V100.
SET LOCAL maintenance_work_mem = '16MB';
SET LOCAL max_parallel_maintenance_workers = 0;
SET LOCAL lock_timeout = '30s';

CREATE INDEX idx_wineries_active_established_asc
    ON public.wineries (established_year ASC NULLS LAST, id)
    WHERE is_active = true;

CREATE INDEX idx_wineries_active_established_desc
    ON public.wineries (established_year DESC NULLS LAST, id)
    WHERE is_active = true;

ANALYZE public.wineries;
