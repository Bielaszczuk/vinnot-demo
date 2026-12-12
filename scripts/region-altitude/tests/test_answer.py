"""Strict parsing and validation of the model's JSON answer."""

import json

import pytest

from region_altitude.answer import Answer, InvalidAnswer, parse_answer, validate_range


def payload(**overrides):
    base = {"min_m": 900, "max_m": 1700, "typical_m": 1100, "dispersed": False,
            "source_urls": ["https://example.org/uco"], "note": "Uco vineyards"}
    base.update(overrides)
    return json.dumps(base)


def test_parses_plain_json():
    answer = parse_answer(payload())
    assert answer == Answer(900, 1700, 1100, False, ("https://example.org/uco",), "Uco vineyards")
    assert answer.has_numbers


@pytest.mark.parametrize("fence", ["```json\n{}\n```", "```\n{}\n```", "  ```JSON\n{}```  "])
def test_strips_code_fences(fence):
    answer = parse_answer(fence.replace("{}", payload()))
    assert (answer.min_m, answer.max_m) == (900, 1700)


@pytest.mark.parametrize("text", [
    "", "not json", "Here it is: " + payload(), "[1, 2]", payload() + " trailing", "```json\n{\"min_m\": ```",
])
def test_rejects_non_json_or_prose(text):
    with pytest.raises(InvalidAnswer):
        parse_answer(text)


@pytest.mark.parametrize("overrides", [
    {"min_m": 1800, "max_m": 1700},
    {"min_m": -1},
    {"max_m": 6001},
    {"typical_m": 800},
    {"typical_m": 1800},
    {"min_m": "900"},
    {"max_m": 1700.5},
    {"min_m": True},
    {"dispersed": "no"},
    {"source_urls": "https://example.org"},
    {"source_urls": [3]},
    {"note": 7},
])
def test_rejects_inconsistent_or_mistyped_values(overrides):
    with pytest.raises(InvalidAnswer):
        parse_answer(payload(**overrides))


def test_single_bound_means_min_equals_max():
    answer = parse_answer(payload(min_m=None, max_m=1500, typical_m=None))
    assert (answer.min_m, answer.max_m, answer.typical_m) == (1500, 1500, None)


def test_no_numbers_and_dispersed_flag():
    answer = parse_answer(payload(min_m=None, max_m=None, typical_m=None, dispersed=True,
                                  source_urls=[]))
    assert not answer.has_numbers and answer.dispersed


def test_typical_alone_is_not_a_range():
    with pytest.raises(InvalidAnswer):
        parse_answer(payload(min_m=None, max_m=None, typical_m=1000))


def test_urls_deduplicated_and_capped_and_note_trimmed():
    urls = [f"https://example.org/{i}" for i in range(12)] + ["https://example.org/0"]
    answer = parse_answer(payload(source_urls=urls, note="x" * 900))
    assert len(answer.source_urls) == 8 and len(set(answer.source_urls)) == 8
    assert len(answer.note) == 500


def test_missing_optional_fields_default():
    answer = parse_answer('{"min_m": 100, "max_m": 200}')
    assert answer == Answer(100, 200, None, False, (), "")


@pytest.mark.parametrize("values", [(0, 6000, None), (900, 900, 900), (900, 1700, 1100)])
def test_validate_range_accepts(values):
    validate_range(*values)
