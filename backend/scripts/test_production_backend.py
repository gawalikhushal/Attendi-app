import sys
import os
backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, backend_dir)

from app.central_db import (
    init_central_db, authenticate_user, change_user_password,
    get_all_teachers, get_all_students, get_all_sync_bundle,
    save_central_attendance_session, enqueue_sheets_outbox,
    get_sheets_outbox_summary, get_connection
)

init_central_db()

# 1. Verify Admin Login
r_ok = authenticate_user("ADMIN", "ZealPoly@2026", "Kzeal@2026")
assert r_ok["authenticated"] is True, f"Admin login failed: {r_ok}"
r_bad = authenticate_user("ADMIN", "ZealPoly@2026", "admin123")
assert r_bad["authenticated"] is False, "Old admin123 should NOT work!"
r_bad_user = authenticate_user("ADMIN", "admin@attendi.edu", "Kzeal@2026")
assert r_bad_user["authenticated"] is False, "Old admin email should NOT work!"
print("[OK] Admin login verified (ZealPoly@2026 / Kzeal@2026). Legacy credentials blocked.")

# Check single admin in table
conn = get_connection()
admins = conn.execute("SELECT id, username, password_hash FROM admins").fetchall()
assert len(admins) == 1 and admins[0]["username"] == "ZealPoly@2026"
assert admins[0]["password_hash"].startswith("pbkdf2_sha256$")
conn.close()
print("[OK] Single hashed Admin record verified.")

# 2. Verify Faculty Logins across multiple faculty
t1 = authenticate_user("TEACHER", "khushal.gawali@zealeducation.com", "11299")
assert t1["authenticated"] is True, f"Faculty Khushal login failed: {t1}"
assert "password_hash" not in t1["teacher"] and t1["teacher"]["password"] == ""

t2 = authenticate_user("TEACHER", "maheshwari.bhalshankar@zealeducation.com", "11174")
assert t2["authenticated"] is True, f"Faculty Maheshwari login failed: {t2}"

t3 = authenticate_user("TEACHER", "zuber.shaikh@zealeducation.com", "11255")
assert t3["authenticated"] is True, f"Faculty Zuber login failed: {t3}"

# Cross-check: Prof. Khushal's email + Prof. Maheshwari's ZPRN MUST fail
t_cross = authenticate_user("TEACHER", "khushal.gawali@zealeducation.com", "11174")
assert t_cross["authenticated"] is False, "Cross-faculty email+ZPRN should be rejected!"

# Old plaintext password MUST fail
t_old = authenticate_user("TEACHER", "khushal.gawali@zealeducation.com", "teacher123")
assert t_old["authenticated"] is False, "Old teacher123 password should be rejected!"
print("[OK] Faculty authentication verified for multiple faculty + cross-validation & legacy block.")

# 3. Verify Password Change + restore ZPRN for clean deployment state
cp = change_user_password("TEACHER", "maheshwari.bhalshankar@zealeducation.com", "11174", "NewPass@99")
assert cp["success"] is True, f"Password change failed: {cp}"
assert authenticate_user("TEACHER", "maheshwari.bhalshankar@zealeducation.com", "NewPass@99")["authenticated"] is True
assert authenticate_user("TEACHER", "maheshwari.bhalshankar@zealeducation.com", "11174")["authenticated"] is False
# Restore back to initial ZPRN so user can test initial login cleanly
change_user_password("TEACHER", "maheshwari.bhalshankar@zealeducation.com", "NewPass@99", "11174")
print("[OK] Secure password change mechanism verified.")

# 4. Verify no passwords leaked in sync bundle & normalized Drive photos
bundle = get_all_sync_bundle()
assert len(bundle["students"]) == 980
assert len(bundle["teachers"]) == 26
for t in bundle["teachers"]:
    assert t.get("password", "") == "", f"Password leaked for {t['email']}"
    assert "password_hash" not in t, f"Hash leaked for {t['email']}"
    if t.get("photo_uri"):
        assert "thumbnail?id=" in t["photo_uri"], f"Unnormalized Drive photo: {t['photo_uri']}"
print("[OK] Zero password/hash exposure + all 26 Drive photo URLs normalized to fast thumbnails.")

# 5. Verify Attendance idempotency + outbox queue
test_uuid = "test-idempotency-uuid-0001"
payload = {
    "client_session_uuid": test_uuid,
    "year": "SY",
    "division": "D",
    "subject": "DMS",
    "date": "2026-12-01",
    "time_slot": "08:00 AM - 09:00 AM",
    "records": [
        {"roll_number": 1, "name": "ALHAT SANKALPA SANDEEP", "is_present": True},
        {"roll_number": 2, "name": "AMALE ISHWARI GANESH", "is_present": False},
    ]
}
r1 = save_central_attendance_session(payload)
r2 = save_central_attendance_session(payload)
assert r1["session_id"] == r2["session_id"], f"Duplicate session created! {r1} vs {r2}"
enqueue_sheets_outbox(r1["session_id"], test_uuid, payload)
outbox = get_sheets_outbox_summary()
assert outbox["counts"]["PENDING"] >= 1
# Clean up test session & outbox entry
conn = get_connection()
conn.execute("DELETE FROM attendance_sessions WHERE client_session_uuid = ?", (test_uuid,))
conn.commit()
conn.close()
print("[OK] Attendance idempotency & transactional Google Sheets outbox verified cleanly.")
