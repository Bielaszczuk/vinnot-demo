-- #567 S5: the vineyard altitude range of a region (lowest, highest and typical altitude, in meters) with the sources
-- that state it, a finer reference for AI profiles than the single V106 average, which stays. Columns stay NULL until
-- a reviewed research seed fills them; a value without a verified source is never stored.
ALTER TABLE regions
    ADD COLUMN altitude_min_m integer
        CONSTRAINT chk_regions_altitude_min_m CHECK (altitude_min_m BETWEEN 0 AND 6000),
    ADD COLUMN altitude_max_m integer
        CONSTRAINT chk_regions_altitude_max_m CHECK (altitude_max_m BETWEEN 0 AND 6000),
    ADD COLUMN altitude_typical_m integer
        CONSTRAINT chk_regions_altitude_typical_m CHECK (altitude_typical_m BETWEEN 0 AND 6000),
    ADD COLUMN altitude_sources jsonb
        CONSTRAINT chk_regions_altitude_sources_array
            CHECK (altitude_sources IS NULL OR jsonb_typeof(altitude_sources) = 'array'),
    ADD CONSTRAINT chk_regions_altitude_range
        CHECK ((altitude_min_m IS NULL) = (altitude_max_m IS NULL)
            AND (altitude_min_m IS NULL OR altitude_min_m <= altitude_max_m)
            AND (altitude_typical_m IS NULL
                OR (altitude_min_m IS NOT NULL AND altitude_typical_m BETWEEN altitude_min_m AND altitude_max_m)));
