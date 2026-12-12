"""Decide whether a fetched page supports the reported altitude of a region.

A page is a verified source when its text names the region and states at least one
reported number next to an altitude unit. Matching ignores accents and case, reads
Spanish/English thousands separators and converts feet to metres.
"""

import re
import unicodedata
from dataclasses import dataclass, field
from html.parser import HTMLParser

METRE_TOLERANCE = 5
FEET_TOLERANCE = 15
FEET_TO_METRES = 0.3048
NEARBY_WINDOW = 400
DISAGREEMENT_MARGIN = 250
MAX_PLAUSIBLE = 9000

_GROUP_SPACE = re.compile(r"(?<=\d)[    ](?=\d{3}(?!\d))")
_NUMBER = r"(?<![\d.,])(?P<{0}>\d{{1,3}}(?:[.,]\d{{3}})+|\d+)(?:[.,](?P<{0}_fraction>\d+))?"
_SEPARATOR = r"\s?(?:-|–|—|to|and|a|y|e|hasta|al|bis|et)\s?(?:los |las |les |the )?"
_METRES = (r"metros|metro|meters|meter|metres|metre|mts|mt|"
           r"m\.?\s?s\.?\s?n\.?\s?m\.?|m\.?\s?a\.?\s?s\.?\s?l\.?|masl|m")
_FEET = r"feet|foot|ft|pies"
_FIGURE = re.compile(
    _NUMBER.format("first") + rf"(?:{_SEPARATOR}" + _NUMBER.format("second").replace("(?<![\\d.,])", "")
    + rf")?\s?(?:(?P<feet>{_FEET})|(?:{_METRES}))(?![a-z])"
)


@dataclass(frozen=True)
class Figure:
    meters: int
    position: int
    feet: bool


@dataclass
class SourceCheck:
    verified: bool
    matched: set = field(default_factory=set)
    nearby_outside: list = field(default_factory=list)


def normalize(text):
    """Lower-case, accent-free, single-spaced text; digit-group spaces are removed first."""
    text = _GROUP_SPACE.sub("", text)
    text = unicodedata.normalize("NFKD", text)
    text = "".join(char for char in text if not unicodedata.combining(char))
    return " ".join(text.lower().split())


class _TextExtractor(HTMLParser):
    _SKIPPED = {"script", "style", "noscript", "template", "svg"}

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.parts = []
        self.skipping = 0

    def handle_starttag(self, tag, attrs):
        if tag in self._SKIPPED:
            self.skipping += 1

    def handle_endtag(self, tag):
        if tag in self._SKIPPED and self.skipping:
            self.skipping -= 1

    def handle_data(self, data):
        if not self.skipping:
            self.parts.append(data)


def html_to_text(html):
    extractor = _TextExtractor()
    extractor.feed(html)
    extractor.close()
    return " ".join(extractor.parts)


def _value(match, name):
    integer = re.sub(r"[.,]", "", match.group(name))
    fraction = match.group(f"{name}_fraction")
    return float(f"{integer}.{fraction}" if fraction else integer)


def altitude_figures(normalized):
    """Altitude figures (in metres) found in normalized text, in order of appearance."""
    figures = []
    for match in _FIGURE.finditer(normalized):
        feet = match.group("feet") is not None
        for name in ("first", "second"):
            if match.group(name) is None:
                continue
            value = _value(match, name)
            meters = round(value * FEET_TO_METRES) if feet else round(value)
            if 0 <= meters <= MAX_PLAUSIBLE:
                figures.append(Figure(meters, match.start(), feet))
    return figures


def _region_patterns(region_name):
    names = {region_name, re.sub(r"\s*\([^)]*\)", " ", region_name)}
    for name in names:
        words = normalize(name.replace("-", " ")).split()
        if words:
            yield re.compile(r"(?<![a-z0-9])" + r"[\s-]+".join(map(re.escape, words)) + r"(?![a-z0-9])")


def region_positions(normalized, region_name):
    return sorted({match.start() for pattern in _region_patterns(region_name)
                   for match in pattern.finditer(normalized)})


def check_source(text, region_name, answer):
    normalized = normalize(text)
    positions = region_positions(normalized, region_name)
    if not positions:
        return SourceCheck(False)
    figures = altitude_figures(normalized)
    matched = set()
    for name, value in (("min", answer.min_m), ("max", answer.max_m), ("typical", answer.typical_m)):
        if value is None:
            continue
        for figure in figures:
            if abs(figure.meters - value) <= (FEET_TOLERANCE if figure.feet else METRE_TOLERANCE):
                matched.add(name)
                break
    outside = []
    if answer.has_numbers:
        low, high = answer.min_m - DISAGREEMENT_MARGIN, answer.max_m + DISAGREEMENT_MARGIN
        for figure in figures:
            near = any(abs(figure.position - position) <= NEARBY_WINDOW for position in positions)
            if near and not low <= figure.meters <= high:
                outside.append(figure.meters)
    return SourceCheck(bool(matched), matched, outside)
