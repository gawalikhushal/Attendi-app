import os
import json
import sqlite3
import datetime
import requests
from typing import List, Dict, Any, Optional

from app.auth_utils import hash_password, verify_password, normalize_photo_url

DEFAULT_DB_PATH = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "attendi_central.db")
DB_PATH = os.environ.get("ATTENDI_DB_PATH", DEFAULT_DB_PATH)

ADMIN_USERNAME = "ZealPoly@2026"
INITIAL_ADMIN_PASS = "Kzeal@2026"


def get_database_url() -> str:
    return (os.environ.get("DATABASE_URL") or "").strip()


def is_postgres() -> bool:
    if DB_PATH != DEFAULT_DB_PATH and DB_PATH != os.environ.get("ATTENDI_DB_PATH", DEFAULT_DB_PATH):
        return False
    url = get_database_url().lower()
    return url.startswith("postgres://") or url.startswith("postgresql://")


def normalize_postgres_url(url: str) -> str:
    clean = (url or "").strip()
    if clean.startswith("postgres://"):
        clean = "postgresql://" + clean[len("postgres://"):]
    lower = clean.lower()
    is_local = ("localhost" in lower) or ("127.0.0.1" in lower)
    if clean and "sslmode=" not in lower and not is_local:
        sep = "&" if "?" in clean else "?"
        clean = f"{clean}{sep}sslmode=require"
    return clean


class _DbCursor:
    def __init__(self, raw_cursor, is_pg: bool):
        self.raw = raw_cursor
        self.is_pg = is_pg

    def _prepare_sql(self, sql: str) -> str:
        if not self.is_pg:
            return sql
        return sql.replace("?", "%s")

    def execute(self, sql: str, params=()):
        prepared = self._prepare_sql(sql)
        self.raw.execute(prepared, tuple(params) if not isinstance(params, (list, tuple)) else params)
        return self

    def insert_returning_id(self, sql: str, params=()) -> int:
        if self.is_pg:
            prepared = self._prepare_sql(sql).rstrip().rstrip(";") + " RETURNING id"
            self.raw.execute(prepared, tuple(params) if not isinstance(params, (list, tuple)) else params)
            row = self.raw.fetchone()
            return int(row["id"]) if row else 0
        self.raw.execute(sql, tuple(params) if not isinstance(params, (list, tuple)) else params)
        return int(self.raw.lastrowid or 0)

    def fetchone(self):
        return self.raw.fetchone()

    def fetchall(self):
        return self.raw.fetchall()

    @property
    def rowcount(self) -> int:
        return self.raw.rowcount

    @property
    def lastrowid(self):
        return getattr(self.raw, "lastrowid", None)


class _DbConn:
    def __init__(self, raw_conn, is_pg: bool):
        self.raw = raw_conn
        self.is_pg = is_pg

    def cursor(self) -> _DbCursor:
        return _DbCursor(self.raw.cursor(), self.is_pg)

    def execute(self, sql: str, params=()) -> _DbCursor:
        cur = self.cursor()
        return cur.execute(sql, params)

    def commit(self):
        self.raw.commit()

    def rollback(self):
        self.raw.rollback()

    def close(self):
        self.raw.close()


def _connect_postgres(db_url: str):
    import psycopg
    from psycopg.rows import dict_row

    normalized = normalize_postgres_url(db_url)
    return psycopg.connect(normalized, row_factory=dict_row, connect_timeout=15)


def get_connection() -> _DbConn:
    if is_postgres():
        raw = _connect_postgres(get_database_url())
        return _DbConn(raw, is_pg=True)
    raw = sqlite3.connect(DB_PATH, timeout=30.0)
    raw.row_factory = sqlite3.Row
    raw.execute("PRAGMA journal_mode=WAL")
    raw.execute("PRAGMA foreign_keys=ON")
    return _DbConn(raw, is_pg=False)


def _init_sqlite_schema(cursor: _DbCursor):
    cursor.execute("""
    CREATE TABLE IF NOT EXISTS sync_meta (
        entity_name TEXT PRIMARY KEY,
        version INTEGER DEFAULT 1,
        last_updated TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS app_settings (
        setting_key TEXT PRIMARY KEY,
        setting_value TEXT DEFAULT '',
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS admins (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        username TEXT UNIQUE NOT NULL,
        password_hash TEXT NOT NULL,
        full_name TEXT DEFAULT 'College Administrator',
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS students (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        roll_number INTEGER NOT NULL,
        name TEXT NOT NULL,
        enrollment_no TEXT,
        year TEXT NOT NULL,
        division TEXT NOT NULL,
        gender TEXT DEFAULT 'M',
        contact TEXT,
        parent_contact TEXT,
        mother_contact TEXT,
        photo_uri TEXT,
        is_active INTEGER DEFAULT 1,
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS teachers (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        name TEXT NOT NULL,
        faculty_id TEXT DEFAULT '',
        email TEXT UNIQUE NOT NULL,
        password TEXT NOT NULL DEFAULT '',
        password_hash TEXT DEFAULT '',
        must_change_password INTEGER DEFAULT 1,
        phone TEXT DEFAULT '',
        department TEXT DEFAULT 'Artificial Intelligence & Machine Learning',
        designation TEXT DEFAULT 'Assistant Professor',
        photo_uri TEXT,
        is_access_granted INTEGER DEFAULT 1,
        is_class_teacher INTEGER DEFAULT 0,
        assigned_class_year TEXT DEFAULT 'SY',
        assigned_class_division TEXT DEFAULT 'A',
        assigned_subjects_raw TEXT DEFAULT '',
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS attendance_sessions (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        client_session_uuid TEXT,
        year TEXT NOT NULL,
        division TEXT NOT NULL,
        subject TEXT NOT NULL,
        date TEXT NOT NULL,
        time_slot TEXT NOT NULL,
        period TEXT DEFAULT '',
        teacher_name TEXT DEFAULT '',
        present_count INTEGER DEFAULT 0,
        absent_count INTEGER DEFAULT 0,
        total_students INTEGER DEFAULT 0,
        timestamp INTEGER,
        created_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS attendance_records (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        session_id INTEGER NOT NULL,
        student_id INTEGER NOT NULL,
        student_roll_number INTEGER NOT NULL,
        student_name TEXT NOT NULL,
        enrollment_no TEXT,
        is_present INTEGER NOT NULL,
        timestamp INTEGER,
        FOREIGN KEY(session_id) REFERENCES attendance_sessions(id) ON DELETE CASCADE
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS misbehavior_warnings (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        student_id INTEGER NOT NULL,
        student_name TEXT NOT NULL,
        student_roll_number INTEGER NOT NULL,
        zprn TEXT DEFAULT '',
        year TEXT NOT NULL,
        division TEXT NOT NULL,
        incident_type TEXT NOT NULL,
        severity TEXT NOT NULL,
        remarks TEXT,
        reported_by TEXT,
        date TEXT,
        time_slot TEXT,
        warning_count INTEGER DEFAULT 1,
        timestamp INTEGER,
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS sheets_sync_outbox (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        session_id INTEGER NOT NULL,
        idempotency_key TEXT UNIQUE NOT NULL,
        payload_json TEXT NOT NULL,
        webhook_url TEXT DEFAULT '',
        status TEXT DEFAULT 'PENDING',
        attempts INTEGER DEFAULT 0,
        last_error TEXT DEFAULT '',
        next_retry_at TEXT,
        created_at TEXT,
        synced_at TEXT,
        FOREIGN KEY(session_id) REFERENCES attendance_sessions(id) ON DELETE CASCADE
    )
    """)

    for tbl, col, col_type in [
        ("teachers", "faculty_id", "TEXT DEFAULT ''"),
        ("teachers", "department", "TEXT DEFAULT 'Artificial Intelligence & Machine Learning'"),
        ("teachers", "designation", "TEXT DEFAULT 'Assistant Professor'"),
        ("teachers", "photo_uri", "TEXT"),
        ("teachers", "password_hash", "TEXT DEFAULT ''"),
        ("teachers", "must_change_password", "INTEGER DEFAULT 1"),
        ("attendance_sessions", "client_session_uuid", "TEXT"),
    ]:
        try:
            cursor.execute(f"ALTER TABLE {tbl} ADD COLUMN {col} {col_type}")
        except Exception:
            pass

    cursor.execute(
        "CREATE UNIQUE INDEX IF NOT EXISTS idx_attendance_client_uuid ON attendance_sessions(client_session_uuid) "
        "WHERE client_session_uuid IS NOT NULL AND client_session_uuid != ''"
    )


def _init_postgres_schema(cursor: _DbCursor):
    cursor.execute("""
    CREATE TABLE IF NOT EXISTS sync_meta (
        entity_name TEXT PRIMARY KEY,
        version INTEGER DEFAULT 1,
        last_updated TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS app_settings (
        setting_key TEXT PRIMARY KEY,
        setting_value TEXT DEFAULT '',
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS admins (
        id SERIAL PRIMARY KEY,
        username TEXT UNIQUE NOT NULL,
        password_hash TEXT NOT NULL,
        full_name TEXT DEFAULT 'College Administrator',
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS students (
        id SERIAL PRIMARY KEY,
        roll_number INTEGER NOT NULL,
        name TEXT NOT NULL,
        enrollment_no TEXT,
        year TEXT NOT NULL,
        division TEXT NOT NULL,
        gender TEXT DEFAULT 'M',
        contact TEXT,
        parent_contact TEXT,
        mother_contact TEXT,
        photo_uri TEXT,
        is_active INTEGER DEFAULT 1,
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS teachers (
        id SERIAL PRIMARY KEY,
        name TEXT NOT NULL,
        faculty_id TEXT DEFAULT '',
        email TEXT UNIQUE NOT NULL,
        password TEXT NOT NULL DEFAULT '',
        password_hash TEXT DEFAULT '',
        must_change_password INTEGER DEFAULT 1,
        phone TEXT DEFAULT '',
        department TEXT DEFAULT 'Artificial Intelligence & Machine Learning',
        designation TEXT DEFAULT 'Assistant Professor',
        photo_uri TEXT,
        is_access_granted INTEGER DEFAULT 1,
        is_class_teacher INTEGER DEFAULT 0,
        assigned_class_year TEXT DEFAULT 'SY',
        assigned_class_division TEXT DEFAULT 'A',
        assigned_subjects_raw TEXT DEFAULT '',
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS attendance_sessions (
        id SERIAL PRIMARY KEY,
        client_session_uuid TEXT,
        year TEXT NOT NULL,
        division TEXT NOT NULL,
        subject TEXT NOT NULL,
        date TEXT NOT NULL,
        time_slot TEXT NOT NULL,
        period TEXT DEFAULT '',
        teacher_name TEXT DEFAULT '',
        present_count INTEGER DEFAULT 0,
        absent_count INTEGER DEFAULT 0,
        total_students INTEGER DEFAULT 0,
        timestamp BIGINT,
        created_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS attendance_records (
        id SERIAL PRIMARY KEY,
        session_id INTEGER NOT NULL REFERENCES attendance_sessions(id) ON DELETE CASCADE,
        student_id INTEGER NOT NULL,
        student_roll_number INTEGER NOT NULL,
        student_name TEXT NOT NULL,
        enrollment_no TEXT,
        is_present INTEGER NOT NULL,
        timestamp BIGINT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS misbehavior_warnings (
        id SERIAL PRIMARY KEY,
        student_id INTEGER NOT NULL,
        student_name TEXT NOT NULL,
        student_roll_number INTEGER NOT NULL,
        zprn TEXT DEFAULT '',
        year TEXT NOT NULL,
        division TEXT NOT NULL,
        incident_type TEXT NOT NULL,
        severity TEXT NOT NULL,
        remarks TEXT,
        reported_by TEXT,
        date TEXT,
        time_slot TEXT,
        warning_count INTEGER DEFAULT 1,
        timestamp BIGINT,
        updated_at TEXT
    )
    """)

    cursor.execute("""
    CREATE TABLE IF NOT EXISTS sheets_sync_outbox (
        id SERIAL PRIMARY KEY,
        session_id INTEGER NOT NULL REFERENCES attendance_sessions(id) ON DELETE CASCADE,
        idempotency_key TEXT UNIQUE NOT NULL,
        payload_json TEXT NOT NULL,
        webhook_url TEXT DEFAULT '',
        status TEXT DEFAULT 'PENDING',
        attempts INTEGER DEFAULT 0,
        last_error TEXT DEFAULT '',
        next_retry_at TEXT,
        created_at TEXT,
        synced_at TEXT
    )
    """)

    for tbl, col, col_type in [
        ("teachers", "faculty_id", "TEXT DEFAULT ''"),
        ("teachers", "department", "TEXT DEFAULT 'Artificial Intelligence & Machine Learning'"),
        ("teachers", "designation", "TEXT DEFAULT 'Assistant Professor'"),
        ("teachers", "photo_uri", "TEXT"),
        ("teachers", "password_hash", "TEXT DEFAULT ''"),
        ("teachers", "must_change_password", "INTEGER DEFAULT 1"),
        ("attendance_sessions", "client_session_uuid", "TEXT"),
    ]:
        cursor.execute(f"ALTER TABLE {tbl} ADD COLUMN IF NOT EXISTS {col} {col_type}")

    cursor.execute(
        "CREATE UNIQUE INDEX IF NOT EXISTS idx_attendance_client_uuid ON attendance_sessions(client_session_uuid) "
        "WHERE client_session_uuid IS NOT NULL AND client_session_uuid != ''"
    )


def _seed_postgres_from_sqlite_if_empty(conn: _DbConn):
    """
    On first boot against an empty PostgreSQL database (e.g. fresh Neon + Render deploy),
    automatically copy official seed data from local attendi_central.db and reset SERIAL sequences.
    """
    if not conn.is_pg or not os.path.exists(DB_PATH):
        return

    cur = conn.cursor()
    st_cnt = cur.execute("SELECT COUNT(*) AS cnt FROM students").fetchone()["cnt"]
    th_cnt = cur.execute("SELECT COUNT(*) AS cnt FROM teachers").fetchone()["cnt"]
    if st_cnt > 0 or th_cnt > 0:
        return

    src = sqlite3.connect(DB_PATH, timeout=15.0)
    src.row_factory = sqlite3.Row
    try:
        def _src_rows(table: str):
            try:
                return [dict(r) for r in src.execute(f"SELECT * FROM {table}").fetchall()]
            except Exception:
                return []

        for r in _src_rows("admins"):
            cur.execute(
                """
                INSERT INTO admins (id, username, password_hash, full_name, updated_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (username) DO UPDATE SET
                    password_hash = excluded.password_hash,
                    full_name = excluded.full_name,
                    updated_at = excluded.updated_at
                """,
                (r["id"], r["username"], r["password_hash"], r.get("full_name", "College Administrator"), r.get("updated_at")),
            )

        for r in _src_rows("app_settings"):
            cur.execute(
                """
                INSERT INTO app_settings (setting_key, setting_value, updated_at)
                VALUES (?, ?, ?)
                ON CONFLICT (setting_key) DO UPDATE SET
                    setting_value = excluded.setting_value,
                    updated_at = excluded.updated_at
                """,
                (r["setting_key"], r.get("setting_value", ""), r.get("updated_at")),
            )

        for r in _src_rows("students"):
            cur.execute(
                """
                INSERT INTO students (
                    id, roll_number, name, enrollment_no, year, division, gender,
                    contact, parent_contact, mother_contact, photo_uri, is_active, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING
                """,
                (
                    r["id"], r["roll_number"], r["name"], r.get("enrollment_no"),
                    r["year"], r["division"], r.get("gender", "M"),
                    r.get("contact"), r.get("parent_contact"), r.get("mother_contact"),
                    normalize_photo_url(r.get("photo_uri")), r.get("is_active", 1), r.get("updated_at"),
                ),
            )

        for r in _src_rows("teachers"):
            fac_id = (r.get("faculty_id") or "").strip()
            pw_hash = (r.get("password_hash") or "").strip() or (hash_password(fac_id) if fac_id else "")
            cur.execute(
                """
                INSERT INTO teachers (
                    id, name, faculty_id, email, password, password_hash, must_change_password, phone,
                    department, designation, photo_uri, is_access_granted, is_class_teacher,
                    assigned_class_year, assigned_class_division, assigned_subjects_raw, updated_at
                ) VALUES (?, ?, ?, ?, '', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (email) DO NOTHING
                """,
                (
                    r["id"], r["name"], fac_id, r["email"].strip().lower(), pw_hash,
                    r.get("must_change_password", 1), r.get("phone", ""),
                    r.get("department", "Artificial Intelligence & Machine Learning"),
                    r.get("designation", "Assistant Professor"),
                    normalize_photo_url(r.get("photo_uri")),
                    r.get("is_access_granted", 1), r.get("is_class_teacher", 0),
                    r.get("assigned_class_year", "SY"), r.get("assigned_class_division", "A"),
                    r.get("assigned_subjects_raw", ""), r.get("updated_at"),
                ),
            )

        for r in _src_rows("attendance_sessions"):
            cur.execute(
                """
                INSERT INTO attendance_sessions (
                    id, client_session_uuid, year, division, subject, date, time_slot, period,
                    teacher_name, present_count, absent_count, total_students, timestamp, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING
                """,
                (
                    r["id"], r.get("client_session_uuid"), r["year"], r["division"], r["subject"],
                    r["date"], r["time_slot"], r.get("period", ""), r.get("teacher_name", ""),
                    r.get("present_count", 0), r.get("absent_count", 0), r.get("total_students", 0),
                    r.get("timestamp"), r.get("created_at"),
                ),
            )

        for r in _src_rows("attendance_records"):
            cur.execute(
                """
                INSERT INTO attendance_records (
                    id, session_id, student_id, student_roll_number, student_name,
                    enrollment_no, is_present, timestamp
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING
                """,
                (
                    r["id"], r["session_id"], r["student_id"], r["student_roll_number"],
                    r["student_name"], r.get("enrollment_no"), r["is_present"], r.get("timestamp"),
                ),
            )

        for r in _src_rows("misbehavior_warnings"):
            cur.execute(
                """
                INSERT INTO misbehavior_warnings (
                    id, student_id, student_name, student_roll_number, zprn, year, division,
                    incident_type, severity, remarks, reported_by, date, time_slot,
                    warning_count, timestamp, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING
                """,
                (
                    r["id"], r["student_id"], r["student_name"], r["student_roll_number"],
                    r.get("zprn", ""), r["year"], r["division"], r["incident_type"],
                    r["severity"], r.get("remarks"), r.get("reported_by"),
                    r.get("date"), r.get("time_slot"), r.get("warning_count", 1),
                    r.get("timestamp"), r.get("updated_at"),
                ),
            )

        for r in _src_rows("sync_meta"):
            cur.execute(
                """
                INSERT INTO sync_meta (entity_name, version, last_updated)
                VALUES (?, ?, ?)
                ON CONFLICT (entity_name) DO UPDATE SET
                    version = excluded.version,
                    last_updated = excluded.last_updated
                """,
                (r["entity_name"], r.get("version", 1), r.get("last_updated")),
            )

        for tbl in (
            "admins", "students", "teachers", "attendance_sessions",
            "attendance_records", "misbehavior_warnings", "sheets_sync_outbox",
        ):
            cur.execute(
                f"SELECT setval(pg_get_serial_sequence('{tbl}', 'id'), COALESCE((SELECT MAX(id) FROM {tbl}), 1), (SELECT COUNT(*) > 0 FROM {tbl}))"
            )
    finally:
        src.close()


def init_central_db():
    conn = get_connection()
    cursor = conn.cursor()

    if conn.is_pg:
        _init_postgres_schema(cursor)
    else:
        _init_sqlite_schema(cursor)

    now = datetime.datetime.now().isoformat()

    # Initialize sync_meta
    for entity in ("students", "teachers", "attendance", "misbehavior", "settings"):
        cursor.execute(
            "INSERT INTO sync_meta (entity_name, version, last_updated) VALUES (?, 1, ?) ON CONFLICT (entity_name) DO NOTHING",
            (entity, now),
        )

    # Initialize app_settings
    for k in ("google_sheets_webhook_url", "master_spreadsheet_url"):
        cursor.execute(
            "INSERT INTO app_settings (setting_key, setting_value, updated_at) VALUES (?, '', ?) ON CONFLICT (setting_key) DO NOTHING",
            (k, now),
        )

    if conn.is_pg:
        _seed_postgres_from_sqlite_if_empty(conn)

    # Ensure single authoritative Administrator account (ZealPoly@2026) with secure PBKDF2 hash
    cursor.execute("DELETE FROM admins WHERE username != ?", (ADMIN_USERNAME,))
    existing_admin = cursor.execute("SELECT id FROM admins WHERE username = ?", (ADMIN_USERNAME,)).fetchone()
    if not existing_admin:
        cursor.execute(
            "INSERT INTO admins (username, password_hash, full_name, updated_at) VALUES (?, ?, ?, ?)",
            (ADMIN_USERNAME, hash_password(INITIAL_ADMIN_PASS), "Zeal Polytechnic Administrator", now),
        )

    # Migrate teachers: ensure password_hash is initialized from ZPRN (faculty_id), clear plaintext password,
    # and normalize Google Drive share links into direct thumbnail image URLs.
    teacher_rows = cursor.execute("SELECT id, faculty_id, password, password_hash, photo_uri FROM teachers").fetchall()
    teachers_changed = False
    for tr in teacher_rows:
        updates = {}
        if not tr["password_hash"]:
            initial_pw = (tr["faculty_id"] or "").strip() or (tr["password"] or "").strip()
            if initial_pw:
                updates["password_hash"] = hash_password(initial_pw)
        if tr["password"]:
            updates["password"] = ""
        norm_photo = normalize_photo_url(tr["photo_uri"])
        if norm_photo != tr["photo_uri"] and norm_photo is not None:
            updates["photo_uri"] = norm_photo

        if updates:
            set_clause = ", ".join([f"{k} = ?" for k in updates.keys()])
            vals = list(updates.values()) + [tr["id"]]
            cursor.execute(f"UPDATE teachers SET {set_clause} WHERE id = ?", vals)
            teachers_changed = True

    if teachers_changed:
        cursor.execute("UPDATE sync_meta SET version = version + 1, last_updated = ? WHERE entity_name = 'teachers'", (now,))

    conn.commit()
    conn.close()


def bump_version(entity_name: str):
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    conn.execute(
        """
        INSERT INTO sync_meta (entity_name, version, last_updated)
        VALUES (?, 1, ?)
        ON CONFLICT(entity_name) DO UPDATE SET
            version = sync_meta.version + 1,
            last_updated = excluded.last_updated
        """,
        (entity_name, now),
    )
    conn.commit()
    conn.close()


def get_sync_versions() -> Dict[str, Any]:
    conn = get_connection()
    rows = conn.execute("SELECT entity_name, version, last_updated FROM sync_meta").fetchall()
    conn.close()
    return {row["entity_name"]: {"version": row["version"], "last_updated": row["last_updated"]} for row in rows}


# ==================== APP SETTINGS ====================

def get_app_settings() -> Dict[str, str]:
    conn = get_connection()
    rows = conn.execute("SELECT setting_key, setting_value FROM app_settings").fetchall()
    conn.close()
    return {r["setting_key"]: r["setting_value"] for r in rows}


def update_app_settings(data: Dict[str, Any]) -> Dict[str, str]:
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    for key in ("google_sheets_webhook_url", "master_spreadsheet_url"):
        if key in data and data[key] is not None:
            conn.execute(
                """
                INSERT INTO app_settings (setting_key, setting_value, updated_at)
                VALUES (?, ?, ?)
                ON CONFLICT(setting_key) DO UPDATE SET
                    setting_value = excluded.setting_value,
                    updated_at = excluded.updated_at
                """,
                (key, str(data[key]).strip(), now),
            )
    conn.commit()
    conn.close()
    bump_version("settings")
    return get_app_settings()


# ==================== AUTHENTICATION ====================

def _sanitize_teacher_row(row: Any) -> Dict[str, Any]:
    d = dict(row)
    d.pop("password_hash", None)
    d["password"] = ""  # Never expose passwords or hashes to clients
    d["photo_uri"] = normalize_photo_url(d.get("photo_uri"))
    return d


def authenticate_user(role: str, username: str, password: str) -> Dict[str, Any]:
    """
    Secure authentication against salted PBKDF2 hashes in central SQLite DB.
    - ADMIN: username == 'ZealPoly@2026'
    - TEACHER: email matches faculty record, password verified against password_hash (default ZPRN)
    """
    role_upper = (role or "").strip().upper()
    clean_user = (username or "").strip()
    clean_pass = (password or "").strip()

    if not clean_user or not clean_pass:
        return {"authenticated": False, "error": "Username/email and password are required.", "status_code": 400}

    conn = get_connection()

    if role_upper == "ADMIN":
        row = conn.execute("SELECT * FROM admins WHERE username = ?", (clean_user,)).fetchone()
        conn.close()
        if not row or not verify_password(clean_pass, row["password_hash"]):
            return {"authenticated": False, "error": "Invalid administrator username or password.", "status_code": 401}
        return {
            "authenticated": True,
            "role": "ADMIN",
            "username": row["username"],
            "full_name": row["full_name"],
        }

    # TEACHER login
    clean_email = clean_user.lower()
    row = conn.execute("SELECT * FROM teachers WHERE LOWER(email) = ?", (clean_email,)).fetchone()
    if not row:
        conn.close()
        return {"authenticated": False, "error": f"No faculty account registered for '{clean_email}'.", "status_code": 401}

    stored_hash = row["password_hash"] or ""
    authenticated = verify_password(clean_pass, stored_hash)

    # Fallback check ONLY if a legacy row has no password_hash yet: verify against ZPRN and immediately upgrade hash
    if not authenticated and not stored_hash:
        zprn = (row["faculty_id"] or "").strip()
        if zprn and clean_pass == zprn:
            authenticated = True
            now = datetime.datetime.now().isoformat()
            conn.execute(
                "UPDATE teachers SET password_hash = ?, password = '', updated_at = ? WHERE id = ?",
                (hash_password(zprn), now, row["id"]),
            )
            conn.commit()

    if not authenticated:
        conn.close()
        return {"authenticated": False, "error": f"Incorrect password for {clean_email}.", "status_code": 401}

    if not row["is_access_granted"]:
        conn.close()
        return {
            "authenticated": False,
            "error": "Access Revoked: Your account access has been revoked by the Administrator.",
            "status_code": 403,
        }

    teacher_sanitized = _sanitize_teacher_row(row)
    conn.close()
    return {
        "authenticated": True,
        "role": "TEACHER",
        "teacher": teacher_sanitized,
    }


def change_user_password(role: str, username: str, current_password: str, new_password: str) -> Dict[str, Any]:
    role_upper = (role or "").strip().upper()
    clean_user = (username or "").strip()
    cur_pw = (current_password or "").strip()
    new_pw = (new_password or "").strip()

    if len(new_pw) < 5:
        return {"success": False, "error": "New password must be at least 5 characters long.", "status_code": 400}

    conn = get_connection()
    now = datetime.datetime.now().isoformat()

    if role_upper == "ADMIN":
        row = conn.execute("SELECT * FROM admins WHERE username = ?", (clean_user,)).fetchone()
        if not row or not verify_password(cur_pw, row["password_hash"]):
            conn.close()
            return {"success": False, "error": "Current administrator password is incorrect.", "status_code": 401}
        conn.execute(
            "UPDATE admins SET password_hash = ?, updated_at = ? WHERE id = ?",
            (hash_password(new_pw), now, row["id"]),
        )
        conn.commit()
        conn.close()
        return {"success": True, "message": "Administrator password updated securely."}

    clean_email = clean_user.lower()
    row = conn.execute("SELECT * FROM teachers WHERE LOWER(email) = ?", (clean_email,)).fetchone()
    if not row or not verify_password(cur_pw, row["password_hash"]):
        conn.close()
        return {"success": False, "error": "Current faculty password is incorrect.", "status_code": 401}

    conn.execute(
        "UPDATE teachers SET password_hash = ?, password = '', must_change_password = 0, updated_at = ? WHERE id = ?",
        (hash_password(new_pw), now, row["id"]),
    )
    conn.commit()
    conn.close()
    bump_version("teachers")
    return {"success": True, "message": "Password updated securely."}


# ==================== STUDENTS ====================

def get_all_students(year: Optional[str] = None, division: Optional[str] = None) -> List[Dict[str, Any]]:
    conn = get_connection()
    query = "SELECT * FROM students WHERE is_active = 1"
    params = []
    if year:
        query += " AND year = ?"
        params.append(year)
    if division:
        query += " AND division = ?"
        params.append(division)
    query += " ORDER BY year ASC, division ASC, roll_number ASC"
    rows = conn.execute(query, params).fetchall()
    conn.close()
    result = []
    for r in rows:
        d = dict(r)
        d["photo_uri"] = normalize_photo_url(d.get("photo_uri"))
        result.append(d)
    return result


def upsert_student(data: Dict[str, Any]) -> Dict[str, Any]:
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    student_id = data.get("remoteId") or data.get("id")
    roll = data.get("rollNumber") or data.get("roll_number")
    year = data.get("year")
    division = data.get("division")
    enroll = (data.get("enrollmentNo") or data.get("enrollment_no") or "").strip() or None
    photo = normalize_photo_url(data.get("photoUri") or data.get("photo_uri"))

    existing = None
    if student_id:
        existing = conn.execute("SELECT id FROM students WHERE id = ?", (student_id,)).fetchone()
    if not existing and year and division and roll is not None:
        existing = conn.execute(
            "SELECT id FROM students WHERE year = ? AND division = ? AND roll_number = ? AND is_active = 1",
            (year, division, roll),
        ).fetchone()
    if not existing and enroll:
        existing = conn.execute(
            "SELECT id FROM students WHERE enrollment_no = ? AND is_active = 1",
            (enroll,),
        ).fetchone()

    if existing:
        student_id = existing["id"]
        conn.execute(
            """
            UPDATE students SET
                roll_number = ?, name = ?, enrollment_no = ?, year = ?, division = ?,
                gender = ?, contact = ?, parent_contact = ?, mother_contact = ?, photo_uri = ?,
                is_active = 1, updated_at = ?
            WHERE id = ?
            """,
            (
                roll,
                data.get("name"),
                enroll,
                year,
                division,
                data.get("gender", "M"),
                data.get("contact"),
                data.get("parentContact") or data.get("parent_contact"),
                data.get("motherContact") or data.get("mother_contact"),
                photo,
                now,
                student_id,
            ),
        )
    else:
        cursor = conn.cursor()
        student_id = cursor.insert_returning_id(
            """
            INSERT INTO students (
                roll_number, name, enrollment_no, year, division, gender,
                contact, parent_contact, mother_contact, photo_uri, is_active, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)
            """,
            (
                roll,
                data.get("name"),
                enroll,
                year,
                division,
                data.get("gender", "M"),
                data.get("contact"),
                data.get("parentContact") or data.get("parent_contact"),
                data.get("motherContact") or data.get("mother_contact"),
                photo,
                now,
            ),
        )

    conn.commit()
    conn.close()
    bump_version("students")
    return {"id": student_id, "status": "saved", "updated_at": now}


def delete_student(student_id: int):
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    conn.execute("UPDATE students SET is_active = 0, updated_at = ? WHERE id = ?", (now, student_id))
    conn.commit()
    conn.close()
    bump_version("students")


def bulk_upsert_students(students_list: List[Dict[str, Any]]) -> int:
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    count = 0
    for st in students_list:
        roll = st.get("rollNumber") or st.get("roll_number")
        name = st.get("name")
        year = st.get("year")
        division = st.get("division")
        enroll = st.get("enrollmentNo") or st.get("enrollment_no")
        photo = normalize_photo_url(st.get("photoUri") or st.get("photo_uri"))

        existing = conn.execute(
            "SELECT id FROM students WHERE roll_number = ? AND year = ? AND division = ?",
            (roll, year, division),
        ).fetchone()

        if existing:
            conn.execute(
                """
                UPDATE students SET
                    name = ?, enrollment_no = ?, gender = ?, contact = ?,
                    parent_contact = ?, mother_contact = ?, photo_uri = ?, is_active = 1, updated_at = ?
                WHERE id = ?
                """,
                (
                    name,
                    enroll,
                    st.get("gender", "M"),
                    st.get("contact"),
                    st.get("parentContact") or st.get("parent_contact"),
                    st.get("motherContact") or st.get("mother_contact"),
                    photo,
                    now,
                    existing["id"],
                ),
            )
        else:
            conn.execute(
                """
                INSERT INTO students (
                    roll_number, name, enrollment_no, year, division, gender,
                    contact, parent_contact, mother_contact, photo_uri, is_active, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)
                """,
                (
                    roll,
                    name,
                    enroll,
                    year,
                    division,
                    st.get("gender", "M"),
                    st.get("contact"),
                    st.get("parentContact") or st.get("parent_contact"),
                    st.get("motherContact") or st.get("mother_contact"),
                    photo,
                    now,
                ),
            )
        count += 1

    conn.commit()
    conn.close()
    bump_version("students")
    return count


# ==================== TEACHERS ====================

def get_all_teachers() -> List[Dict[str, Any]]:
    conn = get_connection()
    rows = conn.execute("SELECT * FROM teachers ORDER BY name ASC").fetchall()
    conn.close()
    return [_sanitize_teacher_row(row) for row in rows]


def upsert_teacher(data: Dict[str, Any]) -> Dict[str, Any]:
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    teacher_id = data.get("remoteId") or data.get("id")
    email = (data.get("email") or "").strip().lower()
    faculty_id = (data.get("facultyId") or data.get("faculty_id") or "").strip()
    raw_password = (data.get("password") or "").strip()
    photo = normalize_photo_url(data.get("photoUri") or data.get("photo_uri"))

    existing = None
    if teacher_id:
        existing = conn.execute("SELECT * FROM teachers WHERE id = ?", (teacher_id,)).fetchone()
    if not existing and email:
        existing = conn.execute("SELECT * FROM teachers WHERE LOWER(email) = ?", (email,)).fetchone()

    if existing:
        teacher_id = existing["id"]
        new_hash = existing["password_hash"]
        if raw_password:
            new_hash = hash_password(raw_password)
        elif not new_hash and faculty_id:
            new_hash = hash_password(faculty_id)

        conn.execute(
            """
            UPDATE teachers SET
                name = ?, faculty_id = ?, email = ?, password = '', password_hash = ?, phone = ?,
                department = ?, designation = ?, photo_uri = ?,
                is_access_granted = ?, is_class_teacher = ?, assigned_class_year = ?,
                assigned_class_division = ?, assigned_subjects_raw = ?, updated_at = ?
            WHERE id = ?
            """,
            (
                data.get("name"),
                faculty_id,
                email,
                new_hash,
                data.get("phone", ""),
                data.get("department", "Artificial Intelligence & Machine Learning"),
                data.get("designation", "Assistant Professor"),
                photo,
                1 if data.get("isAccessGranted", True) else 0,
                1 if data.get("isClassTeacher", False) else 0,
                data.get("assignedClassYear", "SY"),
                data.get("assignedClassDivision", "A"),
                data.get("assignedSubjectsRaw", ""),
                now,
                teacher_id,
            ),
        )
    else:
        initial_pw = raw_password if raw_password else (faculty_id or "12345")
        pw_hash = hash_password(initial_pw)
        cursor = conn.cursor()
        teacher_id = cursor.insert_returning_id(
            """
            INSERT INTO teachers (
                name, faculty_id, email, password, password_hash, must_change_password, phone,
                department, designation, photo_uri, is_access_granted, is_class_teacher,
                assigned_class_year, assigned_class_division, assigned_subjects_raw, updated_at
            ) VALUES (?, ?, ?, '', ?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                data.get("name"),
                faculty_id,
                email,
                pw_hash,
                data.get("phone", ""),
                data.get("department", "Artificial Intelligence & Machine Learning"),
                data.get("designation", "Assistant Professor"),
                photo,
                1 if data.get("isAccessGranted", True) else 0,
                1 if data.get("isClassTeacher", False) else 0,
                data.get("assignedClassYear", "SY"),
                data.get("assignedClassDivision", "A"),
                data.get("assignedSubjectsRaw", ""),
                now,
            ),
        )

    conn.commit()
    conn.close()
    bump_version("teachers")
    return {"id": teacher_id, "status": "saved", "updated_at": now}


def update_teacher_access(teacher_id: int, is_granted: bool, email: Optional[str] = None):
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    if email:
        conn.execute(
            "UPDATE teachers SET is_access_granted = ?, updated_at = ? WHERE id = ? OR LOWER(email) = ?",
            (1 if is_granted else 0, now, teacher_id, email.strip().lower()),
        )
    else:
        conn.execute(
            "UPDATE teachers SET is_access_granted = ?, updated_at = ? WHERE id = ?",
            (1 if is_granted else 0, now, teacher_id),
        )
    conn.commit()
    conn.close()
    bump_version("teachers")


def delete_teacher(teacher_id: int):
    conn = get_connection()
    conn.execute("DELETE FROM teachers WHERE id = ?", (teacher_id,))
    conn.commit()
    conn.close()
    bump_version("teachers")


def get_teacher_status(teacher_id: int) -> Optional[Dict[str, Any]]:
    conn = get_connection()
    row = conn.execute(
        "SELECT id, name, email, is_access_granted, is_class_teacher, assigned_class_year, assigned_class_division FROM teachers WHERE id = ?",
        (teacher_id,),
    ).fetchone()
    conn.close()
    return dict(row) if row else None


# ==================== ATTENDANCE SESSIONS & RECORDS ====================

def save_central_attendance_session(payload: Dict[str, Any]) -> Dict[str, Any]:
    """
    Idempotently save attendance session and records to central database.
    Resolves authoritative student_id from central students table.
    Increments attendance version in sync_meta only when created/updated.
    """
    conn = get_connection()
    cursor = conn.cursor()
    now = datetime.datetime.now().isoformat()
    now_ms = int(datetime.datetime.now().timestamp() * 1000)

    year = (payload.get("year") or "SY").strip()
    division = (payload.get("division") or "A").strip()
    subject = (payload.get("subject") or "").strip()
    date_str = (payload.get("date") or "").strip()
    time_slot = (payload.get("time_slot") or payload.get("timeSlot") or payload.get("period") or "").strip()
    period = (payload.get("period") or time_slot).strip()
    teacher_name = (payload.get("teacher_name") or payload.get("teacherName") or "").strip()
    client_uuid = (payload.get("client_session_uuid") or payload.get("clientSessionUuid") or "").strip() or None
    records = payload.get("records", [])

    # Build lookup of authoritative central students for this class
    class_students = cursor.execute(
        "SELECT id, roll_number, enrollment_no FROM students WHERE year = ? AND division = ? AND is_active = 1",
        (year, division),
    ).fetchall()
    roll_to_id = {int(s["roll_number"]): int(s["id"]) for s in class_students}
    enroll_to_id = {str(s["enrollment_no"]).strip(): int(s["id"]) for s in class_students if s["enrollment_no"]}

    present_count = sum(1 for r in records if r.get("is_present") or r.get("isPresent"))
    absent_count = len(records) - present_count

    # Idempotency check by client_session_uuid first, then composite slot key
    existing = None
    if client_uuid:
        existing = cursor.execute(
            "SELECT id FROM attendance_sessions WHERE client_session_uuid = ?",
            (client_uuid,),
        ).fetchone()
    if not existing:
        existing = cursor.execute(
            "SELECT id FROM attendance_sessions WHERE year = ? AND division = ? AND subject = ? AND date = ? AND time_slot = ?",
            (year, division, subject, date_str, time_slot),
        ).fetchone()

    if existing:
        session_id = existing["id"]
        cursor.execute(
            """
            UPDATE attendance_sessions SET
                client_session_uuid = COALESCE(CAST(? AS TEXT), client_session_uuid),
                period = ?, teacher_name = ?, present_count = ?, absent_count = ?,
                total_students = ?, timestamp = ?
            WHERE id = ?
            """,
            (client_uuid, period, teacher_name, present_count, absent_count, len(records), now_ms, session_id),
        )
        # Replace records cleanly for this session (atomic within same transaction)
        cursor.execute("DELETE FROM attendance_records WHERE session_id = ?", (session_id,))
    else:
        session_id = cursor.insert_returning_id(
            """
            INSERT INTO attendance_sessions (
                client_session_uuid, year, division, subject, date, time_slot, period, teacher_name,
                present_count, absent_count, total_students, timestamp, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                client_uuid,
                year,
                division,
                subject,
                date_str,
                time_slot,
                period,
                teacher_name,
                present_count,
                absent_count,
                len(records),
                now_ms,
                now,
            ),
        )

    for r in records:
        roll = int(r.get("roll_number") or r.get("rollNumber") or 0)
        name = r.get("name") or r.get("student_name") or ""
        enrollment_no = (r.get("enrollment_no") or r.get("enrollmentNo") or "").strip()
        auth_student_id = (
            enroll_to_id.get(enrollment_no)
            or roll_to_id.get(roll)
            or (int(r["student_id"]) if str(r.get("student_id", "")).isdigit() else 0)
        )
        is_p = 1 if (r.get("is_present") or r.get("isPresent")) else 0

        cursor.execute(
            """
            INSERT INTO attendance_records (
                session_id, student_id, student_roll_number, student_name, enrollment_no, is_present, timestamp
            ) VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            (session_id, auth_student_id, roll, name, enrollment_no, is_p, now_ms),
        )

    conn.commit()
    conn.close()
    bump_version("attendance")

    return {
        "status": "success",
        "session_id": session_id,
        "idempotency_key": client_uuid or f"{year}_{division}_{date_str}_{time_slot}_{subject}",
        "present_count": present_count,
        "absent_count": absent_count,
        "total_records": len(records),
        "created_at": now,
    }


def get_central_attendance_sessions(
    year: Optional[str] = None,
    division: Optional[str] = None,
    date: Optional[str] = None,
) -> List[Dict[str, Any]]:
    conn = get_connection()
    query = "SELECT * FROM attendance_sessions WHERE 1=1"
    params = []
    if year:
        query += " AND year = ?"
        params.append(year)
    if division:
        query += " AND division = ?"
        params.append(division)
    if date:
        query += " AND date = ?"
        params.append(date)
    query += " ORDER BY timestamp DESC"

    sessions = [dict(r) for r in conn.execute(query, params).fetchall()]

    for s in sessions:
        records_query = "SELECT * FROM attendance_records WHERE session_id = ? ORDER BY student_roll_number ASC"
        records = [dict(r) for r in conn.execute(records_query, (s["id"],)).fetchall()]
        s["records"] = records

    conn.close()
    return sessions


# ==================== GOOGLE SHEETS TRANSACTIONAL OUTBOX ====================

def enqueue_sheets_outbox(session_id: int, idempotency_key: str, payload: Dict[str, Any], webhook_url: Optional[str] = None) -> Dict[str, Any]:
    """
    Persist a Google Sheets synchronization job inside sheets_sync_outbox.
    Guarantees attendance is never lost if Google Sheets fails or is slow.
    """
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    resolved_webhook = (webhook_url or "").strip()
    if not resolved_webhook:
        row = conn.execute("SELECT setting_value FROM app_settings WHERE setting_key = 'google_sheets_webhook_url'").fetchone()
        resolved_webhook = (row["setting_value"] or "").strip() if row else ""

    payload_copy = dict(payload)
    payload_copy["idempotency_key"] = idempotency_key
    payload_json = json.dumps(payload_copy)

    conn.execute(
        """
        INSERT INTO sheets_sync_outbox (
            session_id, idempotency_key, payload_json, webhook_url, status, attempts, next_retry_at, created_at
        ) VALUES (?, ?, ?, ?, 'PENDING', 0, ?, ?)
        ON CONFLICT(idempotency_key) DO UPDATE SET
            payload_json = excluded.payload_json,
            webhook_url = CASE WHEN excluded.webhook_url != '' THEN excluded.webhook_url ELSE sheets_sync_outbox.webhook_url END,
            status = CASE WHEN sheets_sync_outbox.status = 'SYNCED' THEN 'PENDING' ELSE sheets_sync_outbox.status END,
            next_retry_at = excluded.next_retry_at
        """,
        (session_id, idempotency_key, payload_json, resolved_webhook, now, now),
    )
    conn.commit()
    conn.close()
    return {"queued": True, "idempotency_key": idempotency_key, "has_webhook": bool(resolved_webhook)}


def process_sheets_outbox_batch(max_items: int = 10) -> Dict[str, int]:
    """
    Processes pending/retryable outbox items against Google Sheets Apps Script webhook.
    Marks items SYNCED only after Google Sheets confirms 2xx success.
    """
    conn = get_connection()
    now_dt = datetime.datetime.now()
    now_iso = now_dt.isoformat()

    # Read latest global webhook setting as fallback
    setting_row = conn.execute("SELECT setting_value FROM app_settings WHERE setting_key = 'google_sheets_webhook_url'").fetchone()
    global_webhook = (setting_row["setting_value"] or "").strip() if setting_row else ""

    rows = conn.execute(
        """
        SELECT * FROM sheets_sync_outbox
        WHERE status IN ('PENDING', 'FAILED')
          AND attempts < 20
          AND (next_retry_at IS NULL OR next_retry_at <= ?)
        ORDER BY id ASC
        LIMIT ?
        """,
        (now_iso, max_items),
    ).fetchall()

    processed = 0
    synced = 0
    failed = 0

    for item in rows:
        target_url = (item["webhook_url"] or "").strip() or global_webhook
        if not target_url:
            # No webhook configured yet; keep pending silently without burning retry attempts
            continue

        processed += 1
        attempts = item["attempts"] + 1
        try:
            is_loopback = target_url.startswith("http://127.0.0.1") or target_url.startswith("http://localhost")
            resp = requests.post(
                target_url,
                data=item["payload_json"],
                headers={"Content-Type": "application/json"},
                proxies={"http": None, "https": None} if is_loopback else None,
                timeout=15,
            )
            if 200 <= resp.status_code < 300:
                conn.execute(
                    """
                    UPDATE sheets_sync_outbox
                    SET status = 'SYNCED', attempts = ?, last_error = '', synced_at = ?
                    WHERE id = ?
                    """,
                    (attempts, now_iso, item["id"]),
                )
                synced += 1
            else:
                raise RuntimeError(f"HTTP {resp.status_code}: {resp.text[:160]}")
        except Exception as exc:
            backoff_sec = min(300, 5 * (2 ** min(attempts, 6)))
            next_retry = (now_dt + datetime.timedelta(seconds=backoff_sec)).isoformat()
            conn.execute(
                """
                UPDATE sheets_sync_outbox
                SET status = 'FAILED', attempts = ?, last_error = ?, next_retry_at = ?
                WHERE id = ?
                """,
                (attempts, str(exc)[:300], next_retry, item["id"]),
            )
            failed += 1

    conn.commit()
    conn.close()
    return {"processed": processed, "synced": synced, "failed": failed}


def get_sheets_outbox_summary() -> Dict[str, Any]:
    conn = get_connection()
    counts = conn.execute(
        "SELECT status, COUNT(*) as cnt FROM sheets_sync_outbox GROUP BY status"
    ).fetchall()
    recent = conn.execute(
        "SELECT id, session_id, idempotency_key, status, attempts, last_error, created_at, synced_at FROM sheets_sync_outbox ORDER BY id DESC LIMIT 20"
    ).fetchall()
    conn.close()
    summary = {"PENDING": 0, "FAILED": 0, "SYNCED": 0}
    for c in counts:
        summary[c["status"]] = c["cnt"]
    return {"counts": summary, "recent": [dict(r) for r in recent]}


def retry_failed_sheets_outbox() -> int:
    conn = get_connection()
    now = datetime.datetime.now().isoformat()
    cur = conn.execute(
        "UPDATE sheets_sync_outbox SET status = 'PENDING', next_retry_at = ? WHERE status = 'FAILED'",
        (now,),
    )
    updated = cur.rowcount
    conn.commit()
    conn.close()
    return updated


# ==================== MISBEHAVIOR / DISCIPLINARY WARNINGS ====================

def get_all_misbehaviors(year: Optional[str] = None, division: Optional[str] = None) -> List[Dict[str, Any]]:
    conn = get_connection()
    query = "SELECT * FROM misbehavior_warnings WHERE 1=1"
    params = []
    if year:
        query += " AND year = ?"
        params.append(year)
    if division:
        query += " AND division = ?"
        params.append(division)
    query += " ORDER BY timestamp DESC"
    rows = conn.execute(query, params).fetchall()
    conn.close()
    return [dict(r) for r in rows]


def upsert_misbehavior(data: Dict[str, Any]) -> Dict[str, Any]:
    conn = get_connection()
    cursor = conn.cursor()
    now = datetime.datetime.now().isoformat()
    now_ms = int(datetime.datetime.now().timestamp() * 1000)

    student_id = data.get("student_id") or data.get("studentId") or 0
    roll = data.get("student_roll_number") or data.get("studentRollNumber") or data.get("roll_number") or 0
    year = data.get("year", "SY")
    division = data.get("division", "A")

    existing = cursor.execute(
        "SELECT id, warning_count FROM misbehavior_warnings WHERE student_id = ? OR (student_roll_number = ? AND year = ? AND division = ?)",
        (student_id, roll, year, division),
    ).fetchone()

    if existing:
        new_count = existing["warning_count"] + 1
        incident_id = existing["id"]
        cursor.execute(
            """
            UPDATE misbehavior_warnings SET
                incident_type = ?, severity = ?, remarks = ?, reported_by = ?,
                date = ?, time_slot = ?, warning_count = ?, timestamp = ?, updated_at = ?
            WHERE id = ?
            """,
            (
                data.get("incident_type") or data.get("incidentType", "Disruption"),
                data.get("severity", "MEDIUM"),
                data.get("remarks", ""),
                data.get("reported_by") or data.get("reportedBy", "Faculty"),
                data.get("date", ""),
                data.get("time_slot") or data.get("timeSlot", ""),
                new_count,
                now_ms,
                now,
                incident_id,
            ),
        )
    else:
        incident_id = cursor.insert_returning_id(
            """
            INSERT INTO misbehavior_warnings (
                student_id, student_name, student_roll_number, zprn, year, division,
                incident_type, severity, remarks, reported_by, date, time_slot,
                warning_count, timestamp, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)
            """,
            (
                student_id,
                data.get("student_name") or data.get("studentName", ""),
                roll,
                data.get("zprn", ""),
                year,
                division,
                data.get("incident_type") or data.get("incidentType", "Disruption"),
                data.get("severity", "MEDIUM"),
                data.get("remarks", ""),
                data.get("reported_by") or data.get("reportedBy", "Faculty"),
                data.get("date", ""),
                data.get("time_slot") or data.get("timeSlot", ""),
                now_ms,
                now,
            ),
        )
        new_count = 1

    conn.commit()
    conn.close()
    bump_version("misbehavior")
    return {"id": incident_id, "warning_count": new_count, "status": "saved"}


def delete_misbehavior(incident_id: int):
    conn = get_connection()
    conn.execute("DELETE FROM misbehavior_warnings WHERE id = ?", (incident_id,))
    conn.commit()
    conn.close()
    bump_version("misbehavior")


# ==================== ALL DATA SYNC BUNDLE ====================

def get_all_sync_bundle() -> Dict[str, Any]:
    return {
        "status": "success",
        "versions": get_sync_versions(),
        "students": get_all_students(),
        "teachers": get_all_teachers(),
        "attendance_sessions": get_central_attendance_sessions(),
        "misbehavior_warnings": get_all_misbehaviors(),
        "settings": get_app_settings(),
    }
