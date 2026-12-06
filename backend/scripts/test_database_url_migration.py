import os
import sys

backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, backend_dir)

import app.central_db as central_db


class _RecordingRawCursor:
    def __init__(self, log):
        self.log = log
        self.rowcount = 1
        self.lastrowid = 1

    def execute(self, sql, params=()):
        self.log.append((sql.strip(), params))
        if "SELECT COUNT(*) AS cnt FROM students" in sql or "SELECT COUNT(*) AS cnt FROM teachers" in sql:
            self._next = {"cnt": 0}
        elif "SELECT id FROM admins" in sql:
            self._next = {"id": 1}
        elif "RETURNING id" in sql:
            self._next = {"id": 99}
        else:
            self._next = None

    def fetchone(self):
        return self._next

    def fetchall(self):
        return []


class _RecordingRawConn:
    def __init__(self):
        self.log = []
        self.committed = False
        self.closed = False

    def cursor(self):
        return _RecordingRawCursor(self.log)

    def commit(self):
        self.committed = True

    def rollback(self):
        pass

    def close(self):
        self.closed = True


def run_tests():
    # 1. URL Normalization checks (Neon & Render style URLs)
    assert central_db.normalize_postgres_url("postgres://u:p@ep-cool.us-east-2.aws.neon.tech/neondb") == (
        "postgresql://u:p@ep-cool.us-east-2.aws.neon.tech/neondb?sslmode=require"
    )
    assert central_db.normalize_postgres_url("postgresql://u:p@ep-cool.neon.tech/db?channel_binding=require") == (
        "postgresql://u:p@ep-cool.neon.tech/db?channel_binding=require&sslmode=require"
    )
    assert central_db.normalize_postgres_url("postgresql://u:p@ep-cool.neon.tech/db?sslmode=require") == (
        "postgresql://u:p@ep-cool.neon.tech/db?sslmode=require"
    )
    assert central_db.normalize_postgres_url("postgresql://u:p@localhost:5432/attendi") == (
        "postgresql://u:p@localhost:5432/attendi"
    )
    print("[OK] PostgreSQL URL normalization (postgres:// -> postgresql:// + sslmode=require) verified.")

    # 2. Placeholder & RETURNING id conversion checks
    raw_pg = _RecordingRawConn()
    pg_conn = central_db._DbConn(raw_pg, is_pg=True)
    cur = pg_conn.cursor()
    cur.execute("SELECT * FROM students WHERE year = ? AND division = ?", ("SY", "D"))
    sql_select, params_select = raw_pg.log[-1]
    assert "?" not in sql_select and sql_select.count("%s") == 2, f"Unexpected PG SQL: {sql_select}"
    assert params_select == ("SY", "D")

    new_id = cur.insert_returning_id("INSERT INTO students (roll_number, name, year, division) VALUES (?, ?, ?, ?)", (1, "Test", "SY", "D"))
    sql_insert, _ = raw_pg.log[-1]
    assert sql_insert.endswith("RETURNING id") and sql_insert.count("%s") == 4
    assert new_id == 99
    print("[OK] _DbCursor SQLite (?) -> Postgres (%s) + RETURNING id adapter verified.")

    # 3. Verify Postgres Schema DDL uses SERIAL & BIGINT timestamps and seeds from SQLite cleanly
    orig_connect = central_db._connect_postgres
    orig_db_url = os.environ.get("DATABASE_URL")
    fake_raw = _RecordingRawConn()
    try:
        os.environ["DATABASE_URL"] = "postgresql://user:pass@ep-test.neon.tech/neondb"
        assert central_db.is_postgres() is True

        central_db._connect_postgres = lambda url: fake_raw
        central_db.init_central_db()

        ddl_sql = "\n".join(s for s, _ in fake_raw.log)
        assert "SERIAL PRIMARY KEY" in ddl_sql
        assert "timestamp BIGINT" in ddl_sql
        assert "AUTOINCREMENT" not in ddl_sql
        assert "INSERT OR IGNORE" not in ddl_sql
        assert "setval(pg_get_serial_sequence('students', 'id')" in ddl_sql
        assert "setval(pg_get_serial_sequence('teachers', 'id')" in ddl_sql
        # Seeded 980 students + 26 teachers
        student_inserts = [s for s, _ in fake_raw.log if s.startswith("INSERT INTO students (")]
        teacher_inserts = [s for s, _ in fake_raw.log if s.startswith("INSERT INTO teachers (")]
        assert len(student_inserts) == 980, f"Expected 980 seeded students, got {len(student_inserts)}"
        assert len(teacher_inserts) == 26, f"Expected 26 seeded teachers, got {len(teacher_inserts)}"
        assert fake_raw.committed is True and fake_raw.closed is True
        print("[OK] Postgres DDL (SERIAL/BIGINT) + automatic 980-student & 26-teacher SQLite->Postgres seeding + sequence reset verified.")
    finally:
        central_db._connect_postgres = orig_connect
        if orig_db_url is None:
            os.environ.pop("DATABASE_URL", None)
        else:
            os.environ["DATABASE_URL"] = orig_db_url

    assert central_db.is_postgres() is False
    print("[OK] Local SQLite fallback when DATABASE_URL is unset verified.")


if __name__ == "__main__":
    run_tests()
