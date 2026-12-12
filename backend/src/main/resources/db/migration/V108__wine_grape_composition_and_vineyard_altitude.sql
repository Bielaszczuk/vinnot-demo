-- #568 S3/S4: a wine's grape composition with the share of each grape, and the altitude range of its own vineyards.
-- grape_composition is a JSON array of {"grape": name, "percent": 1..100 or null}, ordered by percent (highest first,
-- unknown shares last); wines.grapes keeps the same names in the same order for every existing reader. Both stay
-- NULL until an editor sets them or a reviewer approves a verified catalog suggestion. A single altitude is stored
-- as min = max.
ALTER TABLE wines
    ADD COLUMN grape_composition jsonb
        CONSTRAINT chk_wines_grape_composition_array
            CHECK (grape_composition IS NULL OR jsonb_typeof(grape_composition) = 'array'),
    ADD COLUMN vineyard_altitude_min_m integer
        CONSTRAINT chk_wines_vineyard_altitude_min_m CHECK (vineyard_altitude_min_m BETWEEN 0 AND 6000),
    ADD COLUMN vineyard_altitude_max_m integer
        CONSTRAINT chk_wines_vineyard_altitude_max_m CHECK (vineyard_altitude_max_m BETWEEN 0 AND 6000),
    ADD CONSTRAINT chk_wines_vineyard_altitude_range
        CHECK ((vineyard_altitude_min_m IS NULL) = (vineyard_altitude_max_m IS NULL)
            AND (vineyard_altitude_min_m IS NULL OR vineyard_altitude_min_m <= vineyard_altitude_max_m));
