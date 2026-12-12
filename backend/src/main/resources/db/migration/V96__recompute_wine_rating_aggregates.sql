-- Wine rating aggregates that drifted from their approved reviews (#556): a wine showed rating_count 2 with three
-- approved reviews. Every review mutation now locks the wine and recomputes both values from the approved reviews,
-- so this one-off recompute realigns the rows written before that, with the same definition: the count of approved
-- reviews and their average rounded to two decimals (0 without approved reviews).
--
-- Only wines that can be wrong are read and written: wines with a review in any state, or with a non-zero average
-- (found through idx_wines_rating). The catalog's other wines have no review and keep their zero values, so the
-- migration neither scans nor rewrites the whole wines table; only rows whose values change are updated.
SET LOCAL lock_timeout = '30s';

WITH candidates AS (
    SELECT DISTINCT review.wine_id AS id
    FROM public.reviews review
    UNION
    SELECT wine.id
    FROM public.wines wine
    WHERE wine.rating_average > 0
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
  AND (wine.rating_count <> actual.rating_count OR wine.rating_average <> actual.rating_average);
