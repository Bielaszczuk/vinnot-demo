"""SQLite progress: one result per region (resume) and Gemini requests per UTC day (budget)."""

import json
import sqlite3
from pathlib import Path


class State:
    def __init__(self, path):
        self.connection = sqlite3.connect(Path(path))
        try:
            with self.connection:
                self.connection.execute("PRAGMA synchronous=FULL")
                self.connection.execute("""CREATE TABLE IF NOT EXISTS results (
                    region_id TEXT PRIMARY KEY, seq INTEGER NOT NULL, status TEXT NOT NULL,
                    row TEXT NOT NULL, updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)""")
                self.connection.execute("""CREATE TABLE IF NOT EXISTS requests (
                    day TEXT PRIMARY KEY, count INTEGER NOT NULL)""")
        except BaseException:
            self.connection.close()
            raise

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        self.connection.close()

    def is_done(self, region_id):
        """Rows with status error are retried by the next run; every other status is final."""
        found = self.connection.execute(
            "SELECT status FROM results WHERE region_id=?", (region_id,)).fetchone()
        return found is not None and found[0] != "error"

    def save(self, seq, row):
        with self.connection:
            self.connection.execute("""INSERT INTO results(region_id, seq, status, row)
                VALUES (?, ?, ?, ?) ON CONFLICT(region_id) DO UPDATE SET seq=excluded.seq,
                status=excluded.status, row=excluded.row, updated_at=CURRENT_TIMESTAMP""",
                (row["region_id"], seq, row["status"], json.dumps(row, ensure_ascii=False)))

    def rows(self):
        return [json.loads(row) for (row,) in
                self.connection.execute("SELECT row FROM results ORDER BY seq, region_id")]

    def requests_on(self, day):
        found = self.connection.execute(
            "SELECT count FROM requests WHERE day=?", (day.isoformat(),)).fetchone()
        return found[0] if found else 0

    def add_request(self, day):
        with self.connection:
            self.connection.execute("""INSERT INTO requests(day, count) VALUES (?, 1)
                ON CONFLICT(day) DO UPDATE SET count=count+1""", (day.isoformat(),))
