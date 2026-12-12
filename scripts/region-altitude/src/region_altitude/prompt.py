"""The research prompt sent to Gemini for one region."""

ANSWER_SHAPE = ('{"min_m": int|null, "max_m": int|null, "typical_m": int|null, '
                '"dispersed": bool, "source_urls": ["https://..."], "note": "short explanation"}')


def build_prompt(region_name, country_name):
    region = region_name.replace('"', "'")
    return f"""Research the altitude of the VINEYARDS of the wine region "{region}" ({country_name}).

Rules:
- Report vineyard altitude in metres above sea level: the lowest and highest planted vineyards (min_m, max_m) and the most typical vineyard altitude (typical_m). Never use the altitude of a town, a city or the geographic centre of the region.
- Use Google Search. Report only numbers that a source page states explicitly for the vineyards of this region.
- Every URL in source_urls must be a real page that names "{region}" and states at least one of the reported numbers. Prefer appellation regulators, wine institutes, government or academic sources and winery pages. Never invent or guess URLs.
- If only one altitude is published, use it for both min_m and max_m.
- A large region still gets its range, even a wide one (for example a whole province or state such as Toscana or California): report the lowest and highest planted vineyards that sources state and the most typical altitude.
- Set dispersed to true and leave the numbers null only when "{region}" is not a geographic wine area: a catch-all designation such as "Wine of Argentina", "Vin de France" or a whole country used as a label category.
- If no reliable figure exists, use null for the numbers and explain why in note.

Answer with JSON only, no prose and no code fences, exactly this shape:
{ANSWER_SHAPE}"""
