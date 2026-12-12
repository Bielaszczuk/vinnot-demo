"""Command line: `research` writes the review CSV, `to-sql` turns approved rows into UPDATEs.

See docs/en/infra/operations/region-altitude-research.md for the full workflow.
"""

import argparse
import csv
import sys
from pathlib import Path

from .fetch import PageFetcher
from .gemini import DEFAULT_MODEL, MODEL_PATTERN, GeminiClient, default_transport
from .research import Budget, InputError, read_regions, run
from .sql import SqlInputError, to_sql
from .state import State

DEFAULT_KEY_FILE = Path("~/vinnot-local-tools/catalog-research/gemini.key")
STOP_MESSAGES = {
    "budget": (0, "Daily request budget of {max_requests} reached; rerun after 00:00 UTC to continue."),
    "credits": (2, "Stopped: Gemini returned HTTP 402 (prepaid credits depleted). Top up the "
                   "credits, then rerun the same command; finished rows are kept."),
    "rate_limited": (1, "Stopped: Gemini kept answering HTTP 429 (rate limited). Rerun later; "
                        "finished rows are kept."),
    "fatal": (1, "Stopped: {message}"),
}


class KeyFileError(Exception):
    pass


def _positive(value):
    number = int(value)
    if number < 1:
        raise argparse.ArgumentTypeError("must be at least 1")
    return number


def _non_negative(value):
    number = int(value)
    if number < 0:
        raise argparse.ArgumentTypeError("must be 0 or more")
    return number


def _delay(value):
    number = float(value)
    if number < 0:
        raise argparse.ArgumentTypeError("must be 0 or more")
    return number


def _model(value):
    if not MODEL_PATTERN.match(value):
        raise argparse.ArgumentTypeError("invalid model name")
    return value


def parser():
    root = argparse.ArgumentParser(
        prog="region-altitude",
        description="Research vineyard altitude ranges of wine regions with Gemini + Google Search "
                    "grounding, verify sources by fetching them, and export reviewed rows as SQL.")
    commands = root.add_subparsers(dest="command", required=True)

    research = commands.add_parser("research", help="research regions and write the review CSV")
    research.add_argument("--input", type=Path, required=True,
                          help="CSV: region_id,country_code,country_name,region_name,wine_count")
    research.add_argument("--output", type=Path, required=True, help="review CSV to (re)write")
    research.add_argument("--state", type=Path,
                          help="progress SQLite file (default: <output>.state.sqlite)")
    research.add_argument("--key-file", type=Path, default=DEFAULT_KEY_FILE,
                          help="file holding the Gemini API key (default: %(default)s)")
    research.add_argument("--model", type=_model, default=DEFAULT_MODEL, help="default: %(default)s")
    research.add_argument("--limit", type=_positive, help="regions to process in this run")
    research.add_argument("--min-wines", type=_non_negative, default=0,
                          help="skip regions with fewer wines (default: %(default)s)")
    research.add_argument("--max-requests", type=_positive, default=1500,
                          help="Gemini requests per UTC day, retries included (default: %(default)s)")
    research.add_argument("--delay", type=_delay, default=1.0,
                          help="seconds between regions (default: %(default)s)")
    research.add_argument("--attempts", type=_positive, default=4,
                          help="attempts per region on 429/5xx/network errors (default: %(default)s)")

    export = commands.add_parser("to-sql", help="turn approved review rows into UPDATE statements")
    export.add_argument("--input", type=Path, required=True,
                        help="reviewed CSV with an approved column (yes = include)")
    export.add_argument("--output", type=Path, help="SQL file to write (default: stdout)")
    return root


def read_key(path):
    path = Path(path).expanduser()
    try:
        key = path.read_text(encoding="utf-8").strip()
    except OSError as error:
        raise KeyFileError(f"Gemini key file not readable: {path}") from error
    if not key or any(char.isspace() for char in key):
        raise KeyFileError(f"Gemini key file is empty or malformed: {path}")
    return key


def _error(message):
    print(message, file=sys.stderr)


def _research(args):
    try:
        regions = read_regions(args.input)
    except (InputError, OSError) as error:
        _error(f"Invalid input CSV: {error}")
        return 1
    try:
        key = read_key(args.key_file)
    except KeyFileError as error:
        _error(str(error))
        return 1
    state_path = args.state or args.output.with_name(args.output.name + ".state.sqlite")
    with State(state_path) as state:
        budget = Budget(state, args.max_requests)
        client = GeminiClient(key, args.model, transport=default_transport, attempts=args.attempts,
                              on_request=budget.consume)
        outcome = run(regions, state=state, client=client, fetcher=PageFetcher(), output=args.output,
                      budget=budget, limit=args.limit, min_wines=args.min_wines, delay=args.delay,
                      log=_error)
    _error(f"{outcome.processed} processed; review CSV: {args.output}")
    if outcome.stop_reason is None:
        return 0
    code, message = STOP_MESSAGES[outcome.stop_reason]
    _error(message.format(max_requests=args.max_requests, message=outcome.message))
    return code


def _to_sql(args):
    try:
        with args.input.open(newline="", encoding="utf-8-sig") as file:
            reader = csv.DictReader(file)
            if "approved" not in (reader.fieldnames or []):
                _error("Review CSV needs an 'approved' column (yes = include).")
                return 1
            sql = to_sql(list(reader))
    except OSError as error:
        _error(f"Cannot read review CSV: {error}")
        return 1
    except SqlInputError as error:
        _error(f"No SQL written; fix these approved rows:\n{error}")
        return 1
    if args.output:
        args.output.write_text(sql, encoding="utf-8")
    else:
        sys.stdout.write(sql)
    return 0


def main(argv=None):
    args = parser().parse_args(argv)
    return _research(args) if args.command == "research" else _to_sql(args)
