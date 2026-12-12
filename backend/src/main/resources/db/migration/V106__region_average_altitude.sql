-- #563 S5: a region's average vineyard altitude in meters, a regional reference for AI profiles of wines that state
-- no altitude of their own. Seeded only for wine regions with a commonly cited average; dispersed regions (whose
-- vineyards span very different altitudes) and pseudo-regions such as "Wine of Argentina" stay NULL.
ALTER TABLE regions
    ADD COLUMN average_altitude_m integer
        CONSTRAINT chk_regions_average_altitude_m CHECK (average_altitude_m BETWEEN 0 AND 6000);

UPDATE regions r
SET average_altitude_m = seed.altitude
FROM (VALUES
          -- Argentina
          ('ar', 'Mendoza', 900),
          ('ar', 'San Juan', 650),
          ('ar', 'Salta', 1750),
          ('ar', 'La Rioja', 1100),
          ('ar', 'Patagonia', 300),
          ('ar', 'Neuquén', 350),
          ('ar', 'Río Negro', 250),
          ('ar', 'Catamarca', 1600),
          ('ar', 'Tucumán', 1900),
          ('ar', 'Jujuy', 2500),
          ('ar', 'Valle de Uco', 1150),
          ('ar', 'Luján de Cuyo', 950),
          ('ar', 'Maipú', 800),
          ('ar', 'Valle de Cafayate', 1700),
          ('ar', 'Tupungato', 1200),
          ('ar', 'Tunuyán', 1150),
          ('ar', 'San Carlos', 1100),
          ('ar', 'San Rafael', 650),
          ('ar', 'Agrelo', 1000),
          ('ar', 'Gualtallary', 1400),
          ('ar', 'Perdriel', 1000),
          ('ar', 'Vista Flores', 1050),
          ('ar', 'Paraje Altamira', 1100),
          ('ar', 'La Consulta', 1050),
          ('ar', 'Barrancas', 750),
          ('ar', 'Lunlunta', 920),
          ('ar', 'Ugarteche', 1000),
          ('ar', 'Las Compuertas', 1080),
          ('ar', 'San Martín', 650),
          ('ar', 'Famatina', 1200),
          ('ar', 'Fiambalá', 1600),
          ('ar', 'Valles Calchaquíes', 1900),
          ('ar', 'Valle de Pedernal', 1350),
          ('ar', 'Valle de Zonda', 700),
          ('ar', 'Valle de Tulum', 640),
          ('ar', 'Valle de Traslasierra', 900),
          -- Spain
          ('es', 'Rioja', 500),
          ('es', 'Ribera del Duero', 850),
          ('es', 'Priorat', 400),
          ('es', 'Rías Baixas', 100),
          ('es', 'Jerez', 80),
          ('es', 'Toro', 700),
          ('es', 'Rueda', 750),
          ('es', 'Jumilla', 700),
          -- France
          ('fr', 'Bordeaux', 50),
          ('fr', 'Bourgogne', 300),
          ('fr', 'Champagne', 200),
          ('fr', 'Alsace', 300),
          -- Chile
          ('cl', 'Valle de Colchagua', 200),
          ('cl', 'Valle del Maipo', 550),
          ('cl', 'Valle de Casablanca', 300)
     ) AS seed(country_code, region_name, altitude)
JOIN countries c ON lower(c.code) = seed.country_code
WHERE r.country_id = c.id
  AND lower(r.name) = lower(seed.region_name);
