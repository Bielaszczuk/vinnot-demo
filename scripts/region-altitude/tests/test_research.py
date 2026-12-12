"""End-to-end research runs with stubbed Gemini and pages: statuses, flags, resume, budget, stops."""

import csv
import datetime
import json

import pytest

from region_altitude.fetch import FetchError
from region_altitude.gemini import CreditsDepleted, GeminiError, RateLimited
from region_altitude.output import COLUMNS
from region_altitude.research import Budget, InputError, read_regions, run
from region_altitude.state import State

UCO_ID = "11111111-1111-1111-1111-111111111111"
CAFAYATE_ID = "22222222-2222-2222-2222-222222222222"
ARG_ID = "33333333-3333-3333-3333-333333333333"
LUJAN_ID = "44444444-4444-4444-4444-444444444444"
TODAY = datetime.date(2026, 11, 20)


def write_input(path, rows):
    with path.open("w", newline="", encoding="utf-8") as file:
        writer = csv.writer(file)
        writer.writerow(["region_id", "country_code", "country_name", "region_name", "wine_count"])
        writer.writerows(rows)
    return path


def answer(min_m=None, max_m=None, typical_m=None, dispersed=False, urls=(), note=""):
    return json.dumps({"min_m": min_m, "max_m": max_m, "typical_m": typical_m,
                       "dispersed": dispersed, "source_urls": list(urls), "note": note})


class StubClient:
    def __init__(self, answers, budget=None):
        self.answers = answers
        self.budget = budget
        self.prompts = []

    def generate(self, prompt):
        if self.budget:
            self.budget.consume()
        self.prompts.append(prompt)
        subject = prompt.splitlines()[0]
        for name, value in self.answers.items():
            if f'"{name}"' in subject:
                if isinstance(value, Exception):
                    raise value
                return value
        raise AssertionError(f"unexpected prompt {prompt[:80]}")


class StubFetcher:
    def __init__(self, pages):
        self.pages = pages
        self.urls = []

    def fetch(self, url):
        self.urls.append(url)
        page = self.pages.get(url)
        if page is None:
            raise FetchError("unreachable")
        return page


REGIONS = [
    (UCO_ID, "ar", "Argentina", "Valle de Uco", "300"),
    (CAFAYATE_ID, "ar", "Argentina", "Cafayate", "120"),
    (ARG_ID, "ar", "Argentina", "Wine of Argentina", "80"),
    (LUJAN_ID, "ar", "Argentina", "Luján de Cuyo", "5"),
]

ANSWERS = {
    "Valle de Uco": answer(900, 1700, 1100, urls=["https://a.example/uco", "https://b.example/uco",
                                                  "https://c.example/dead"], note="Uco"),
    "Cafayate": answer(1683, 2000, None, urls=["https://a.example/cafayate"]),
    "Wine of Argentina": answer(dispersed=True, note="pseudo-region"),
    "Luján de Cuyo": answer(note="nothing found"),
}

PAGES = {
    "https://a.example/uco": "Los viñedos del Valle de Uco están entre 900 y 1.700 msnm.",
    "https://b.example/uco": "Valle de Uco vineyards typically sit at 1,100 m.",
    "https://a.example/cafayate": "Cafayate is a lovely town at 1683 hectares of history.",
}


def read_output(path):
    with path.open(newline="", encoding="utf-8") as file:
        reader = csv.DictReader(file)
        assert reader.fieldnames == COLUMNS
        return {row["region_id"]: row for row in reader}


def research(tmp_path, answers=ANSWERS, pages=PAGES, regions=REGIONS, max_requests=1500, **kwargs):
    regions_path = write_input(tmp_path / "regions.csv", regions)
    output = tmp_path / "review.csv"
    with State(tmp_path / "state.sqlite") as state:
        budget = Budget(state, max_requests, today=lambda: TODAY)
        client = StubClient(answers, budget)
        fetcher = StubFetcher(pages)
        outcome = run(read_regions(regions_path), state=state, client=client, fetcher=fetcher,
                      output=output, budget=budget, delay=0, sleep=lambda s: None, **kwargs)
    return outcome, read_output(output) if output.exists() else {}, client, fetcher


def test_statuses_numbers_and_sources(tmp_path):
    outcome, rows, _, fetcher = research(tmp_path)
    assert outcome.stop_reason is None and outcome.processed == 4

    uco = rows[UCO_ID]
    assert (uco["status"], uco["min_m"], uco["max_m"], uco["typical_m"]) == ("verified", "900", "1700", "1100")
    assert uco["verified_sources"] == "https://a.example/uco|https://b.example/uco"
    assert uco["unverified_sources"] == "https://c.example/dead"
    assert uco["dispersed"] == "false" and uco["needs_review"] == "" and uco["approved"] == ""
    assert (uco["country_code"], uco["region_name"], uco["wine_count"]) == ("ar", "Valle de Uco", "300")

    cafayate = rows[CAFAYATE_ID]
    assert cafayate["status"] == "unverified"
    assert (cafayate["min_m"], cafayate["max_m"]) == ("1683", "2000")
    assert cafayate["verified_sources"] == ""

    assert rows[ARG_ID]["status"] == "dispersed" and rows[ARG_ID]["dispersed"] == "true"
    assert rows[LUJAN_ID]["status"] == "no_answer" and rows[LUJAN_ID]["note"] == "nothing found"
    assert "https://a.example/cafayate" in fetcher.urls
    assert list(rows) == [UCO_ID, CAFAYATE_ID, ARG_ID, LUJAN_ID]


def test_prompt_targets_vineyard_altitude_of_the_region(tmp_path):
    _, _, client, _ = research(tmp_path, regions=REGIONS[:1])
    prompt = client.prompts[0]
    assert "Valle de Uco" in prompt and "Argentina" in prompt
    assert "vineyard" in prompt.lower() and "dispersed" in prompt and "source_urls" in prompt


def test_invalid_answer_and_api_error_become_error_rows(tmp_path):
    answers = {**ANSWERS, "Valle de Uco": answer(1800, 1700), "Cafayate": GeminiError("HTTP 500")}
    _, rows, _, _ = research(tmp_path, answers=answers, regions=REGIONS[:2])
    assert rows[UCO_ID]["status"] == "error" and "invalid answer" in rows[UCO_ID]["note"]
    assert rows[CAFAYATE_ID]["status"] == "error" and rows[CAFAYATE_ID]["min_m"] == ""


@pytest.mark.parametrize(("answers", "pages", "flag"), [
    ({"Valle de Uco": answer(900, 1700, urls=["https://a.example/uco"])},
     {"https://a.example/uco": PAGES["https://a.example/uco"]}, "single_source"),
    ({"Valle de Uco": answer(500, 1900, urls=["https://a.example/w", "https://b.example/w"])},
     {"https://a.example/w": "Valle de Uco: 500 to 1900 m", "https://b.example/w": "Valle de Uco 1900 m"},
     "wide_range"),
    ({"Valle de Uco": answer(900, 1700, urls=["https://a.example/uco", "https://b.example/d"])},
     {"https://a.example/uco": PAGES["https://a.example/uco"],
      "https://b.example/d": "Valle de Uco vineyards between 900 and 2,800 m."}, "sources_disagree"),
    ({"Valle de Uco": answer(900, 1700, 1100, urls=["https://a.example/t", "https://b.example/t"])},
     {"https://a.example/t": "Valle de Uco at 1,100 m", "https://b.example/t": "Valle de Uco 1100 m"},
     "range_unconfirmed"),
])
def test_needs_review_flags(tmp_path, answers, pages, flag):
    _, rows, _, _ = research(tmp_path, answers=answers, pages=pages, regions=REGIONS[:1])
    assert rows[UCO_ID]["status"] == "verified"
    assert flag in rows[UCO_ID]["needs_review"].split(";")


def test_resume_skips_done_rows_and_retries_errors(tmp_path):
    answers = {**ANSWERS, "Cafayate": GeminiError("HTTP 500")}
    outcome, rows, client, _ = research(tmp_path, answers=answers, limit=2)
    assert outcome.processed == 2 and set(rows) == {UCO_ID, CAFAYATE_ID}
    assert rows[CAFAYATE_ID]["status"] == "error"

    outcome, rows, client, _ = research(tmp_path)
    assert outcome.processed == 3
    assert not any("Valle de Uco" in prompt for prompt in client.prompts)
    assert rows[CAFAYATE_ID]["status"] == "unverified"
    assert list(rows) == [UCO_ID, CAFAYATE_ID, ARG_ID, LUJAN_ID]


def test_min_wines_filter(tmp_path):
    outcome, rows, _, _ = research(tmp_path, min_wines=100)
    assert set(rows) == {UCO_ID, CAFAYATE_ID} and outcome.processed == 2


def test_daily_budget_stops_cleanly_and_persists_across_runs(tmp_path):
    outcome, rows, _, _ = research(tmp_path, max_requests=2)
    assert outcome.stop_reason == "budget" and set(rows) == {UCO_ID, CAFAYATE_ID}
    outcome, rows, client, _ = research(tmp_path, max_requests=2)
    assert outcome.stop_reason == "budget" and outcome.processed == 0 and client.prompts == []
    outcome, rows, _, _ = research(tmp_path, max_requests=4)
    assert outcome.stop_reason is None and len(rows) == 4


def test_budget_counts_per_utc_day(tmp_path):
    with State(tmp_path / "s.sqlite") as state:
        Budget(state, 1, today=lambda: TODAY).consume()
        assert Budget(state, 1, today=lambda: TODAY).exhausted()
        assert not Budget(state, 1, today=lambda: TODAY + datetime.timedelta(days=1)).exhausted()


@pytest.mark.parametrize(("error", "reason"), [
    (CreditsDepleted("402"), "credits"), (RateLimited("429"), "rate_limited"),
])
def test_stop_conditions_keep_progress(tmp_path, error, reason):
    answers = {**ANSWERS, "Cafayate": error}
    outcome, rows, _, _ = research(tmp_path, answers=answers)
    assert outcome.stop_reason == reason and outcome.processed == 1
    assert set(rows) == {UCO_ID}


def test_spreadsheet_formulas_in_notes_are_neutralised(tmp_path):
    answers = {**ANSWERS, "Luján de Cuyo": answer(note="=HYPERLINK(\"x\")")}
    _, rows, _, _ = research(tmp_path, answers=answers, regions=REGIONS[3:])
    assert rows[LUJAN_ID]["note"].startswith("'=")


@pytest.mark.parametrize("rows", [
    [("not-a-uuid", "ar", "Argentina", "X", "1")],
    [(UCO_ID, "ar", "Argentina", "", "1")],
    [(UCO_ID, "ar", "Argentina", "X", "many")],
    [(UCO_ID, "ar", "Argentina", "X", "1"), (UCO_ID, "ar", "Argentina", "Y", "1")],
])
def test_input_is_validated(tmp_path, rows):
    with pytest.raises(InputError):
        read_regions(write_input(tmp_path / "bad.csv", rows))


def test_input_requires_columns(tmp_path):
    path = tmp_path / "bad.csv"
    path.write_text("region_id,region_name\n", encoding="utf-8")
    with pytest.raises(InputError):
        read_regions(path)
