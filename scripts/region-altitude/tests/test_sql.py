"""to-sql: approved review rows become validated UPDATE statements."""

import pytest

from region_altitude.sql import SqlInputError, to_sql

UCO_ID = "11111111-1111-1111-1111-111111111111"
CAF_ID = "22222222-2222-2222-2222-222222222222"


def row(**overrides):
    base = {"region_id": UCO_ID, "region_name": "Valle de Uco", "min_m": "900", "max_m": "1700",
            "typical_m": "1100", "verified_sources": "https://a.example/uco|https://b.example/uco",
            "approved": "yes"}
    base.update(overrides)
    return base


def test_approved_rows_become_updates():
    sql = to_sql([row(), row(region_id=CAF_ID, min_m="1683", max_m="2000", typical_m="",
                             verified_sources="https://a.example/c'afayate", approved=" YES ")])
    assert sql.splitlines()[-2:] == [
        "UPDATE regions SET altitude_min_m=900, altitude_max_m=1700, altitude_typical_m=1100, "
        "altitude_sources='[\"https://a.example/uco\", \"https://b.example/uco\"]'::jsonb "
        f"WHERE id='{UCO_ID}';",
        "UPDATE regions SET altitude_min_m=1683, altitude_max_m=2000, altitude_typical_m=NULL, "
        "altitude_sources='[\"https://a.example/c''afayate\"]'::jsonb "
        f"WHERE id='{CAF_ID}';",
    ]
    assert sql.startswith("-- ")


def test_unapproved_rows_are_ignored_even_when_invalid():
    sql = to_sql([row(approved=""), row(region_id=CAF_ID, approved="no", min_m="oops")])
    assert "UPDATE" not in sql


@pytest.mark.parametrize("overrides", [
    {"min_m": "1800"}, {"max_m": "6001"}, {"min_m": "-5"}, {"typical_m": "2000"},
    {"min_m": "9o0"}, {"max_m": ""}, {"min_m": "900.5"}, {"verified_sources": ""},
    {"verified_sources": "http://a.example/uco"}, {"verified_sources": "https://a.example/ uco"},
    {"region_id": "1; DROP TABLE regions"},
])
def test_invalid_approved_rows_fail_the_whole_export(overrides):
    with pytest.raises(SqlInputError) as error:
        to_sql([row(region_id=CAF_ID), row(**overrides)])
    assert "row 3" in str(error.value)


def test_duplicate_regions_are_rejected():
    with pytest.raises(SqlInputError):
        to_sql([row(), row()])


def test_all_problems_are_listed():
    with pytest.raises(SqlInputError) as error:
        to_sql([row(min_m="x"), row(region_id=CAF_ID, verified_sources="")])
    assert "row 2" in str(error.value) and "row 3" in str(error.value)
