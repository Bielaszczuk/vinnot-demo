"""Research orchestration: input regions -> Gemini answer -> fetched verification -> review rows."""

import csv
import datetime
import time
import uuid
from dataclasses import dataclass

from .answer import InvalidAnswer, parse_answer
from .fetch import FetchError
from .gemini import CreditsDepleted, FatalApiError, GeminiError, RateLimited
from .output import write_csv
from .prompt import build_prompt
from .verify import check_source

INPUT_COLUMNS = ("region_id", "country_code", "country_name", "region_name", "wine_count")
WIDE_RANGE_METRES = 1200


class InputError(ValueError):
    pass


class BudgetExhausted(Exception):
    pass


@dataclass(frozen=True)
class Region:
    region_id: str
    country_code: str
    country_name: str
    region_name: str
    wine_count: int
    seq: int


@dataclass(frozen=True)
class Outcome:
    processed: int
    stop_reason: str | None
    message: str = ""


def read_regions(path):
    """Read and validate the input CSV, keeping file order."""
    with open(path, newline="", encoding="utf-8-sig") as file:
        reader = csv.DictReader(file)
        missing = [column for column in INPUT_COLUMNS if column not in (reader.fieldnames or [])]
        if missing:
            raise InputError(f"input CSV is missing columns: {', '.join(missing)}")
        regions, seen = [], set()
        for line, row in enumerate(reader, start=2):
            try:
                region_id = str(uuid.UUID(row["region_id"].strip()))
            except (ValueError, AttributeError) as error:
                raise InputError(f"line {line}: region_id is not a UUID") from error
            name = (row["region_name"] or "").strip()
            if not name:
                raise InputError(f"line {line}: region_name is empty")
            count = (row["wine_count"] or "").strip()
            if not count.isdigit():
                raise InputError(f"line {line}: wine_count is not a non-negative integer")
            if region_id in seen:
                raise InputError(f"line {line}: duplicate region_id")
            seen.add(region_id)
            regions.append(Region(region_id, (row["country_code"] or "").strip(),
                                  (row["country_name"] or "").strip(), name, int(count), line))
        return regions


class Budget:
    """Gemini requests per UTC day, persisted in the state so reruns share the cap."""

    def __init__(self, state, limit, today=None):
        self.state = state
        self.limit = limit
        self.today = today or (lambda: datetime.datetime.now(datetime.UTC).date())

    def exhausted(self):
        return self.state.requests_on(self.today()) >= self.limit

    def consume(self):
        if self.exhausted():
            raise BudgetExhausted()
        self.state.add_request(self.today())


def _number(value):
    return "" if value is None else str(value)


def research_region(region, client, fetcher):
    row = {"region_id": region.region_id, "country_code": region.country_code,
           "region_name": region.region_name, "wine_count": str(region.wine_count),
           "min_m": "", "max_m": "", "typical_m": "", "dispersed": "false", "status": "error",
           "verified_sources": "", "unverified_sources": "", "note": "", "needs_review": "",
           "approved": ""}
    try:
        text = client.generate(build_prompt(region.region_name, region.country_name))
    except (CreditsDepleted, RateLimited, FatalApiError):
        raise
    except GeminiError as error:
        return {**row, "note": f"gemini error: {error}"}
    try:
        answer = parse_answer(text)
    except InvalidAnswer as error:
        return {**row, "note": f"invalid answer: {error}"}

    row.update(min_m=_number(answer.min_m), max_m=_number(answer.max_m),
               typical_m=_number(answer.typical_m), dispersed=str(answer.dispersed).lower(),
               note=answer.note)
    if answer.dispersed or not answer.has_numbers:
        row.update(status="dispersed" if answer.dispersed else "no_answer",
                   unverified_sources="|".join(answer.source_urls))
        return row

    verified, unverified, checks = [], [], []
    for url in answer.source_urls:
        try:
            check = check_source(fetcher.fetch(url), region.region_name, answer)
        except FetchError:
            unverified.append(url)
            continue
        if check.verified:
            verified.append(url)
            checks.append(check)
        else:
            unverified.append(url)
    row.update(status="verified" if verified else "unverified",
               verified_sources="|".join(verified), unverified_sources="|".join(unverified))
    if verified:
        row["needs_review"] = ";".join(review_flags(answer, checks))
    return row


def review_flags(answer, checks):
    flags = []
    if len(checks) == 1:
        flags.append("single_source")
    if answer.max_m - answer.min_m > WIDE_RANGE_METRES:
        flags.append("wide_range")
    if any(check.nearby_outside for check in checks):
        flags.append("sources_disagree")
    confirmed = set().union(*(check.matched for check in checks))
    if not {"min", "max"} <= confirmed:
        flags.append("range_unconfirmed")
    return flags


def run(regions, *, state, client, fetcher, output, budget, limit=None, min_wines=0, delay=1.0,
        sleep=time.sleep, log=lambda message: None):
    """Process pending regions in file order; returns why the run stopped (None = finished)."""
    processed, stop_reason, message = 0, None, ""
    try:
        for region in regions:
            if region.wine_count < min_wines or state.is_done(region.region_id):
                continue
            if limit is not None and processed >= limit:
                break
            if budget.exhausted():
                stop_reason = "budget"
                break
            if processed and delay:
                sleep(delay)
            try:
                row = research_region(region, client, fetcher)
            except BudgetExhausted:
                stop_reason = "budget"
                break
            except CreditsDepleted:
                stop_reason = "credits"
                break
            except RateLimited:
                stop_reason = "rate_limited"
                break
            except FatalApiError as error:
                stop_reason, message = "fatal", str(error)
                break
            state.save(region.seq, row)
            processed += 1
            write_csv(output, state.rows())
            log(f"[{processed}] {region.region_name} ({region.country_code}): {row['status']}"
                + (f" [{row['needs_review']}]" if row["needs_review"] else ""))
    finally:
        write_csv(output, state.rows())
    return Outcome(processed, stop_reason, message)
