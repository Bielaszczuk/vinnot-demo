-- The catalog import names a country it has no name for after its ISO code, so Madagascar was stored as "MG" and
-- every country selector listed it as "MG", after Mauricio (#556). Countries are stored with their Spanish name
-- (clients localize the label from the ISO code), so the row takes the name the other countries would have.
-- The update is skipped if another row already holds that name, and it touches no other country.
UPDATE public.countries
SET name = 'Madagascar'
WHERE code = 'mg'
  AND name = 'MG'
  AND NOT EXISTS (SELECT 1 FROM public.countries named WHERE LOWER(named.name) = 'madagascar');
