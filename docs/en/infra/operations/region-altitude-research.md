# Region vineyard altitude research

`scripts/region-altitude` researches the vineyard altitude range of each wine
region with Gemini and Google Search grounding, verifies every source by fetching
it, and writes a review CSV. Nothing reaches the database until a person approves
rows and a Flyway migration built from them is merged. It is local operational
tooling, outside Vinnot processes, using only the Python standard library.

## Quick path

1. Export regions from production, ordered by wine count, to a CSV with
   `region_id,country_code,country_name,region_name,wine_count`.
2. Run `research` (it resumes on rerun and stops at the daily request budget).
3. Copy the review CSV, check rows, and write `yes` in `approved` for each row to seed.
4. Run `to-sql` on the reviewed copy and paste the output into a new migration.
   `V<next>` is the number after the latest migration; the first reviewed seed was
   `V111__seed_region_altitude_ranges.sql`.

```bash
export PYTHONPATH=scripts/region-altitude/src
python3 -m region_altitude research --input regions.csv --output altitude-review.csv
python3 -m region_altitude to-sql --input altitude-reviewed.csv --output V<next>__region_altitude_ranges.sql
```

Keep every CSV, state file and key outside Git, in a mode-0700 directory.

## Research options

| Option | Default | Meaning |
|--------|---------|---------|
| `--key-file` | `~/vinnot-local-tools/catalog-research/gemini.key` | File holding the Gemini API key (mode 0600). The key is sent only in the `x-goog-api-key` header and never printed, logged or stored. |
| `--model` | `gemini-3.8-flash` | Gemini model for `generateContent` with the `google_search` tool. |
| `--limit` | none | Regions to process in this run. |
| `--min-wines` | `0` | Skip regions with fewer wines. |
| `--max-requests` | `1500` | Gemini requests per UTC day, retries included, shared by every run through the state file. |
| `--delay` | `1.0` | Seconds between regions. |
| `--attempts` | `4` | Attempts on 429, 5xx and network errors, with exponential backoff and `Retry-After`. |
| `--state` | `<output>.state.sqlite` | Progress file. Reruns skip finished rows and retry `error` rows. |

Exit codes: `0` finished or daily budget reached; `1` invalid input, missing key,
persistent 429 or a 401/403/404 key or model problem; `2` HTTP 402, prepaid credits
depleted. Finished rows are always kept and the CSV is rewritten atomically.

## How a row is decided

The model must answer JSON only:
`{"min_m", "max_m", "typical_m", "dispersed", "source_urls", "note"}`. The grounded
endpoint returns no `groundingMetadata`, so the tool trusts no URL until it fetches it.

| Step | Rule |
|------|------|
| Parsing | One JSON object, code fences allowed. Integers 0..6000, `min_m <= max_m`, `typical_m` inside the range; a single bound means min = max. Anything else is an `error` row. |
| Fetching | https on port 443 only, no credentials in the URL, every DNS answer must be public (no private, loopback, link-local or CGNAT addresses), connection pinned to the checked address, redirects re-checked, 8 s timeout, 2 MB body cap, HTML or plain text only. |
| Verification | The page text (tags stripped, accents and case ignored) names the region and states at least one reported number next to an altitude unit: m, msnm, m.s.n.m., masl, metros, meters, metres, or ft/feet/pies converted to metres. |

| Status | Meaning |
|--------|---------|
| `verified` | Valid numbers and at least one verified source. |
| `unverified` | Numbers without a verified source: review only, never seeded. |
| `dispersed` | Pseudo-region or vineyards too spread out for a range (for example "Wine of Argentina"). |
| `no_answer` | The model found no reliable figure. |
| `error` | API or parsing failure; retried by the next run. |

`needs_review` lists why a verified row needs a closer look: `single_source`,
`wide_range` (more than 1,200 m), `sources_disagree` (a source shows a figure near the
region name more than 250 m outside the range) or `range_unconfirmed` (no source states
the minimum or the maximum).

## Review and seeding

- Review a copy of the CSV: a rerun rewrites the research output.
- Open every source of rows flagged in `needs_review` and of every `unverified` row before
  trusting it. Correct numbers or sources in the copy when the pages say otherwise.
- `approved=yes` rows need integer `min_m` and `max_m`, an optional `typical_m` inside the
  range and at least one https URL in `verified_sources`. If one approved row is invalid,
  `to-sql` writes nothing and lists every invalid row.
- The output sets `altitude_min_m`, `altitude_max_m`, `altitude_typical_m` and
  `altitude_sources` (a JSON array of URLs) by region id. `average_altitude_m` from V106 stays.

## Seeded data

`V111__seed_region_altitude_ranges.sql` seeds 425 of the 479 regions with the most wines
(about 80% of the catalog). Each row cites at least one page that states its figures:

- World Winery Map area pages: vineyards mapped there, measured against the Copernicus
  DEM; `typical_m` is the median ("half of them above"). Where the area has another name
  (for example Toscana and Tuscany), `needs_review` says `name_mismatch`.
- Rows researched with this tool, and manual web research checked with the same verifier.

The other 54 regions stay NULL: catch-all designations, regions without a published
vineyard range, and rows whose numbers no fetched page confirmed.

## Cost

Grounding with Google Search on paid projects includes 5,000 free requests per month,
then costs USD 14 per 1,000 requests, plus the model tokens
([Gemini API pricing](https://ai.google.dev/gemini-api/docs/pricing)). Every attempt,
retries included, counts against `--max-requests`; check the month's usage in Google AI
Studio before raising it.

## Tests

```bash
python3 -m venv "$(mktemp -d)/venv"   # outside the worktree
<venv>/bin/pip install "pytest>=9,<10"
<venv>/bin/python -m pytest scripts/region-altitude
```

Tests stub Gemini, DNS and every page; sockets are blocked.
