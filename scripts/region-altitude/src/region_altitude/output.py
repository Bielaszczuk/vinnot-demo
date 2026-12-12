"""Atomic review CSV export."""

import csv
import os
import tempfile
from pathlib import Path

COLUMNS = ["region_id", "country_code", "region_name", "wine_count", "min_m", "max_m",
           "typical_m", "dispersed", "status", "verified_sources", "unverified_sources", "note",
           "needs_review", "approved"]
_FORMULA_PREFIXES = ("=", "+", "-", "@", "\t", "\r")


def _cell(value):
    text = "" if value is None else str(value)
    # Spreadsheets would evaluate model-written text starting with these characters.
    return "'" + text if text.startswith(_FORMULA_PREFIXES) else text


def write_csv(path, rows):
    path = Path(path)
    descriptor, temporary = tempfile.mkstemp(prefix=f".{path.name}.", dir=path.parent)
    try:
        with os.fdopen(descriptor, "w", newline="", encoding="utf-8") as file:
            writer = csv.DictWriter(file, COLUMNS, extrasaction="ignore")
            writer.writeheader()
            for row in rows:
                writer.writerow({column: _cell(row.get(column)) for column in COLUMNS})
        os.replace(temporary, path)
    except BaseException:
        Path(temporary).unlink(missing_ok=True)
        raise
