"""Strict parsing of the model answer and the altitude range rules shared with to-sql."""

import json
import re
from dataclasses import dataclass

MIN_ALTITUDE = 0
MAX_ALTITUDE = 6000
MAX_URLS = 8
MAX_NOTE = 500
_FENCE = re.compile(r"^```[a-zA-Z]*\s*\n?(.*?)\n?\s*```$", re.DOTALL)


class InvalidAnswer(ValueError):
    pass


@dataclass(frozen=True)
class Answer:
    min_m: int | None
    max_m: int | None
    typical_m: int | None
    dispersed: bool
    source_urls: tuple[str, ...]
    note: str

    @property
    def has_numbers(self):
        return self.min_m is not None and self.max_m is not None


def validate_range(min_m, max_m, typical_m):
    """Raise InvalidAnswer unless 0 <= min <= max <= 6000 and typical (if any) is within."""
    for name, value in (("min_m", min_m), ("max_m", max_m), ("typical_m", typical_m)):
        if value is not None and not MIN_ALTITUDE <= value <= MAX_ALTITUDE:
            raise InvalidAnswer(f"{name} outside {MIN_ALTITUDE}..{MAX_ALTITUDE}")
    if min_m is None or max_m is None:
        raise InvalidAnswer("min_m and max_m are required")
    if min_m > max_m:
        raise InvalidAnswer("min_m greater than max_m")
    if typical_m is not None and not min_m <= typical_m <= max_m:
        raise InvalidAnswer("typical_m outside [min_m, max_m]")


def _integer(data, name):
    value = data.get(name)
    if value is None:
        return None
    if isinstance(value, bool) or not isinstance(value, int):
        raise InvalidAnswer(f"{name} must be an integer or null")
    return value


def parse_answer(text):
    """Parse the model text as one JSON object (code fences allowed, prose rejected)."""
    stripped = (text or "").strip()
    fenced = _FENCE.match(stripped)
    if fenced:
        stripped = fenced.group(1).strip()
    try:
        data = json.loads(stripped)
    except json.JSONDecodeError as error:
        raise InvalidAnswer("answer is not a JSON object") from error
    if not isinstance(data, dict):
        raise InvalidAnswer("answer is not a JSON object")

    min_m, max_m, typical_m = (_integer(data, name) for name in ("min_m", "max_m", "typical_m"))
    if (min_m is None) != (max_m is None):
        min_m = max_m = min_m if min_m is not None else max_m
    if min_m is None:
        if typical_m is not None:
            raise InvalidAnswer("typical_m without a range")
    else:
        validate_range(min_m, max_m, typical_m)

    dispersed = data.get("dispersed", False)
    if not isinstance(dispersed, bool):
        raise InvalidAnswer("dispersed must be a boolean")
    urls = data.get("source_urls", [])
    if not isinstance(urls, list) or not all(isinstance(url, str) for url in urls):
        raise InvalidAnswer("source_urls must be a list of strings")
    unique = tuple(dict.fromkeys(url.strip() for url in urls if url.strip()))[:MAX_URLS]
    note = data.get("note", "") or ""
    if not isinstance(note, str):
        raise InvalidAnswer("note must be a string")
    return Answer(min_m, max_m, typical_m, dispersed, unique, " ".join(note.split())[:MAX_NOTE])
