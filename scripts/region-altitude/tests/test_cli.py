"""CLI surface: help, key handling, stop messages and the to-sql subcommand."""

import csv
import json

import pytest

from region_altitude import cli
from region_altitude.gemini import CreditsDepleted

KEY = "secret-gemini-key-xyz"
UCO_ID = "11111111-1111-1111-1111-111111111111"


@pytest.mark.parametrize("command", [[], ["research"], ["to-sql"]])
def test_help(capsys, command):
    with pytest.raises(SystemExit) as exit:
        cli.main([*command, "--help"])
    assert exit.value.code == 0
    assert "usage:" in capsys.readouterr().out


def test_defaults():
    args = cli.parser().parse_args(["research", "--input", "in.csv", "--output", "out.csv"])
    assert args.model == "gemini-3.8-flash"
    assert args.max_requests == 1500 and args.limit is None and args.min_wines == 0
    assert str(args.key_file).endswith("vinnot-local-tools/catalog-research/gemini.key")
    assert args.state is None


@pytest.mark.parametrize("option", [["--max-requests", "0"], ["--limit", "0"], ["--delay", "-1"],
                                    ["--model", "a/b"]])
def test_invalid_options(option):
    with pytest.raises(SystemExit):
        cli.parser().parse_args(["research", "--input", "i", "--output", "o", *option])


def regions_csv(tmp_path):
    path = tmp_path / "regions.csv"
    path.write_text("region_id,country_code,country_name,region_name,wine_count\n"
                    f"{UCO_ID},ar,Argentina,Valle de Uco,300\n", encoding="utf-8")
    return path


def test_missing_key_file_fails_cleanly(tmp_path, capsys):
    code = cli.main(["research", "--input", str(regions_csv(tmp_path)),
                     "--output", str(tmp_path / "o.csv"), "--key-file", str(tmp_path / "none")])
    assert code == 1 and "key file" in capsys.readouterr().err.lower()


def test_research_with_402_stops_and_never_leaks_key(tmp_path, monkeypatch, capsys):
    key_file = tmp_path / "gemini.key"
    key_file.write_text(KEY + "\n", encoding="utf-8")

    def transport(url, body, headers, timeout):
        assert headers["x-goog-api-key"] == KEY
        return 402, {}, b"{}"
    monkeypatch.setattr(cli, "default_transport", transport)
    output = tmp_path / "o.csv"
    code = cli.main(["research", "--input", str(regions_csv(tmp_path)), "--output", str(output),
                     "--key-file", str(key_file), "--delay", "0"])
    captured = capsys.readouterr()
    assert code == 2 and "402" in captured.err and "credits" in captured.err.lower()
    for text in (captured.out, captured.err, output.read_text(encoding="utf-8")):
        assert KEY not in text
    assert KEY.encode() not in (tmp_path / "o.csv.state.sqlite").read_bytes()
    assert isinstance(CreditsDepleted("x"), Exception)


def test_research_success_writes_csv(tmp_path, monkeypatch, capsys):
    key_file = tmp_path / "gemini.key"
    key_file.write_text(KEY, encoding="utf-8")
    text = json.dumps({"min_m": None, "max_m": None, "typical_m": None, "dispersed": True,
                       "source_urls": [], "note": "whole country"})
    body = json.dumps({"candidates": [{"content": {"parts": [{"text": text}]}}]}).encode()
    monkeypatch.setattr(cli, "default_transport", lambda *a: (200, {}, body))
    output = tmp_path / "o.csv"
    code = cli.main(["research", "--input", str(regions_csv(tmp_path)), "--output", str(output),
                     "--key-file", str(key_file), "--delay", "0"])
    assert code == 0
    with output.open(newline="", encoding="utf-8") as file:
        assert next(csv.DictReader(file))["status"] == "dispersed"
    assert "1 processed" in capsys.readouterr().err


def write_review(path, approved_min="900"):
    with path.open("w", newline="", encoding="utf-8") as file:
        writer = csv.DictWriter(file, ["region_id", "region_name", "min_m", "max_m", "typical_m",
                                       "verified_sources", "approved"])
        writer.writeheader()
        writer.writerow({"region_id": UCO_ID, "region_name": "Valle de Uco", "min_m": approved_min,
                         "max_m": "1700", "typical_m": "", "verified_sources": "https://a.example/uco",
                         "approved": "yes"})


def test_to_sql_writes_file(tmp_path):
    review = tmp_path / "review.csv"
    write_review(review)
    sql_path = tmp_path / "V200__seed.sql"
    assert cli.main(["to-sql", "--input", str(review), "--output", str(sql_path)]) == 0
    assert f"WHERE id='{UCO_ID}';" in sql_path.read_text(encoding="utf-8")


def test_to_sql_stdout_and_validation_error(tmp_path, capsys):
    review = tmp_path / "review.csv"
    write_review(review)
    assert cli.main(["to-sql", "--input", str(review)]) == 0
    assert "UPDATE regions" in capsys.readouterr().out
    write_review(review, approved_min="5000")
    assert cli.main(["to-sql", "--input", str(review)]) == 1
    assert "row 2" in capsys.readouterr().err


def test_to_sql_requires_approved_column(tmp_path, capsys):
    review = tmp_path / "review.csv"
    review.write_text("region_id,min_m\n", encoding="utf-8")
    assert cli.main(["to-sql", "--input", str(review)]) == 1
    assert "approved" in capsys.readouterr().err
