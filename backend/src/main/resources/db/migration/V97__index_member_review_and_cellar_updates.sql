-- Member freshness probes of the on-demand taste affinity refresh (#556).
--
-- Reading a member's quiz status, a profile or the suggestions first checks whether one of the member's reviews or
-- cellar entries changed after their affinities were computed (JdbcTasteAffinityRefresher). Each check is a range on
-- updated_at within one member, so a (user_id, updated_at) index answers it with one index probe instead of
-- visiting every review or cellar entry of the member. The reviews index replaces idx_reviews_user_id, whose single
-- column it leads with, so it also keeps indexing the reviews.user_id foreign key; cellar_wines keeps its
-- (user_id, wine_id) unique key.
--
-- Same runtime profile as V86 and V100 (0.65 CPU, 384 MB container): no parallel workers and a 16MB
-- maintenance_work_mem. The migration is one transaction: building an index takes a SHARE lock on its table (reads
-- continue; review and cellar writes wait until commit), and the superseded index is dropped last, so its ACCESS
-- EXCLUSIVE lock is held only until the commit.
SET LOCAL maintenance_work_mem = '16MB';
SET LOCAL max_parallel_maintenance_workers = 0;
SET LOCAL lock_timeout = '30s';

CREATE INDEX idx_reviews_user_updated ON public.reviews (user_id, updated_at);

CREATE INDEX idx_cellar_wines_user_updated ON public.cellar_wines (user_id, updated_at);

DROP INDEX public.idx_reviews_user_id;

ANALYZE public.reviews;
ANALYZE public.cellar_wines;
