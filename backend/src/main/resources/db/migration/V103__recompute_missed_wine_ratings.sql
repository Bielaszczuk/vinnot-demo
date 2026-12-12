-- Wine rating aggregates that V96 did not realign (#556). V96 selected wines with a review in any state or with a
-- non-zero rating_average, so a wine without reviews whose rating_count is not zero while rating_average already is
-- kept its stale count. Its change filter also compared with <>, which skips a row whose stored value is NULL (the
-- columns are NOT NULL, so this is only a safeguard).
--
-- Same definition as V96 and as the recompute every review mutation runs: the count of approved reviews and their
-- average rounded to two decimals (0 without approved reviews). The candidates add the wines with any non-zero
-- aggregate, so every wine that can be wrong is read; IS DISTINCT FROM updates only rows whose values differ, so a
-- second run, or a wine V96 already fixed, writes nothing. Wines without reviews and with zero values stay untouched.
SET LOCAL lock_timeout = '30s';

WITH candidates AS (
    SELECT DISTINCT review.wine_id AS id
    FROM public.reviews review
    UNION
    SELECT wine.id
    FROM public.wines wine
    WHERE wine.rating_count IS DISTINCT FROM 0
       OR wine.rating_average IS DISTINCT FROM 0
),
actual AS (
    SELECT candidate.id,
           COUNT(review.id) FILTER (WHERE review.publication_status = 'APPROVED') AS rating_count,
           COALESCE(ROUND(AVG(review.rating) FILTER (WHERE review.publication_status = 'APPROVED'), 2), 0)
               AS rating_average
    FROM candidates candidate
    LEFT JOIN public.reviews review ON review.wine_id = candidate.id
    GROUP BY candidate.id
)
UPDATE public.wines wine
SET rating_count = actual.rating_count,
    rating_average = actual.rating_average
FROM actual
WHERE wine.id = actual.id
  AND (wine.rating_count IS DISTINCT FROM actual.rating_count
       OR wine.rating_average IS DISTINCT FROM actual.rating_average);
