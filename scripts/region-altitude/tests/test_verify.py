"""Source verification: region name plus a reported number next to an altitude unit."""

import pytest

from region_altitude.answer import Answer
from region_altitude.verify import altitude_figures, check_source, html_to_text, normalize

UCO = Answer(900, 1700, 1100, False, (), "")


def test_normalize_folds_accents_case_and_spaces():
    assert normalize("  Luján  DE\tCuyo Ñandú ") == "lujan de cuyo nandu"


def test_accent_and_case_insensitive_region_and_spanish_range():
    page = "Los viñedos del VALLE DE UCO se ubican entre 900 y 1.700 msnm."
    result = check_source(page, "Valle de Uco", UCO)
    assert result.verified
    assert result.matched == {"min", "max"}


def test_region_with_accent_in_name_matches_unaccented_page():
    page = "Vineyards in lujan de cuyo sit around 1,100 m above sea level."
    assert check_source(page, "Luján de Cuyo", UCO).matched == {"typical"}


@pytest.mark.parametrize("figure", [
    "1,700 meters", "1700 metres", "1.700 metros", "1700m", "1 700 m", "1 700 m",
    "1700 m.s.n.m.", "1700 m s.n.m.", "1700 masl", "1700 m.a.s.l.", "1.700 mts", "1700 m.",
])
def test_metric_unit_variants(figure):
    page = f"Valle de Uco: vineyards reach {figure} in Gualtallary."
    assert "max" in check_source(page, "Valle de Uco", UCO).matched


@pytest.mark.parametrize("figure", ["5,577 feet", "5577 ft", "5.577 pies"])
def test_feet_are_converted_to_meters(figure):
    page = f"Valle de Uco vineyards climb to {figure}."
    assert check_source(page, "Valle de Uco", UCO).matched == {"max"}


def test_range_in_feet_converts_both_ends():
    figures = [f.meters for f in altitude_figures(normalize("from 2,953 to 5,577 ft"))]
    assert figures == [900, 1700]


@pytest.mark.parametrize("separator", ["-", "–", " to ", " and ", " a ", " y ", " hasta "])
def test_range_shares_trailing_unit(separator):
    figures = [f.meters for f in altitude_figures(normalize(f"900{separator}1700 m"))]
    assert figures == [900, 1700]


@pytest.mark.parametrize("page", [
    "Valle de Uco was settled in 1700 and planted 900 hectares.",
    "Valle de Uco exports 1.700 mil botellas.",
    "Valle de Uco sits 1700 km from Buenos Aires.",
])
def test_numbers_without_altitude_unit_do_not_verify(page):
    assert not check_source(page, "Valle de Uco", UCO).verified


def test_region_absent_does_not_verify():
    page = "Vineyards between 900 and 1700 m."
    assert not check_source(page, "Valle de Uco", UCO).verified


def test_region_name_needs_word_boundaries():
    answer = Answer(500, 600, None, False, (), "")
    assert not check_source("Toroni vineyards at 500 m", "Toro", answer).verified
    assert check_source("Toro (DO) vineyards at 500 m", "Toro", answer).verified


def test_parenthetical_qualifier_is_optional():
    page = "Valle de Uco vineyards at 1,100 m."
    assert check_source(page, "Valle de Uco (Mendoza)", UCO).verified


def test_figures_near_region_outside_range_are_reported():
    page = "Valle de Uco vineyards range from 900 to 2,600 m."
    result = check_source(page, "Valle de Uco", UCO)
    assert result.verified and 2600 in result.nearby_outside


def test_html_to_text_drops_scripts_styles_and_entities():
    html = ("<html><head><style>p{}</style><script>var x='1700 m Valle de Uco';</script></head>"
            "<body><p>Valle&nbsp;de <b>Uco</b>: 1.700&nbsp;msnm</p></body></html>")
    text = html_to_text(html)
    assert "var x" not in text
    assert check_source(text, "Valle de Uco", UCO).matched == {"max"}
