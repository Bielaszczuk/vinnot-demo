-- #568 S1/S2/S4: catalog suggestions are researched with grounded web search and stored only with the sources Vinnot
-- fetched itself and found to mention the wine and the proposed value. sources is a JSON array of
-- {"url": https address, "title": page title or null}. GRAPES suggestions may carry each grape's share
-- (proposed_composition, same shape as wines.grape_composition), and the new ALTITUDE field proposes the altitude
-- range of the wine's own vineyards.
ALTER TABLE wine_catalog_suggestions
    ADD COLUMN sources jsonb NOT NULL DEFAULT '[]'::jsonb
        CONSTRAINT chk_wine_catalog_suggestions_sources_array CHECK (jsonb_typeof(sources) = 'array'),
    ADD COLUMN proposed_composition jsonb
        CONSTRAINT chk_wine_catalog_suggestions_composition_array
            CHECK (proposed_composition IS NULL OR jsonb_typeof(proposed_composition) = 'array'),
    ADD COLUMN proposed_altitude_min_m integer
        CONSTRAINT chk_wine_catalog_suggestions_altitude_min_m CHECK (proposed_altitude_min_m BETWEEN 0 AND 6000),
    ADD COLUMN proposed_altitude_max_m integer
        CONSTRAINT chk_wine_catalog_suggestions_altitude_max_m CHECK (proposed_altitude_max_m BETWEEN 0 AND 6000),
    ADD CONSTRAINT chk_wine_catalog_suggestions_altitude_range
        CHECK ((proposed_altitude_min_m IS NULL) = (proposed_altitude_max_m IS NULL)
            AND (proposed_altitude_min_m IS NULL OR proposed_altitude_min_m <= proposed_altitude_max_m));

ALTER TABLE wine_catalog_suggestions DROP CONSTRAINT chk_wine_catalog_suggestions_field;
ALTER TABLE wine_catalog_suggestions ADD CONSTRAINT chk_wine_catalog_suggestions_field
    CHECK (field IN ('GRAPES', 'REGION', 'COUNTRY', 'ALTITUDE'));

-- Pending suggestions from the knowledge-only lookups carry no source and were never verified: drop them so the
-- verified pipeline looks those wines up again. Reviewed rows stay as the review trail.
DELETE FROM wine_catalog_suggestions
WHERE status = 'PENDING'
  AND sources = '[]'::jsonb;
