"""
Import Official College Student and Faculty Data into Central SQLite DB (attendi_central.db)
Preserves attendance_sessions, attendance_records, and misbehavior_warnings.
Replaces students and teachers with the 26 official faculty and 980 official students.
"""

import os
import sys
import re
import sqlite3
import datetime
import openpyxl

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from app.auth_utils import hash_password, normalize_photo_url

EXCEL_PATH = r"C:\Users\gawal\.gemini\antigravity\brain\3c8c283b-e3ea-4748-b794-580241b7614d\.user_uploaded\media_1795850974976_3f767a4b.xlsx"
DB_PATH = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "attendi_central.db")

FALLBACK_CELLS = {
    ("FYAN-B", 65): {"contact": "8888861362", "parent_contact": "9075331446"},
    ("FYAN-E", 60): {"contact": "8788634139"},
    ("FYAN-E", 61): {"contact": "9325051524"},
    ("FYAN-E", 62): {"contact": "8799845445"},
    ("FYAN-E", 63): {"contact": "8208739855"},
}

def clean_str(val):
    if val is None:
        return ""
    s = str(val).strip()
    if s.lower() in ("none", "nan", "#value!", "null"):
        return ""
    return s

def clean_phone(val, fallback=""):
    if fallback:
        return fallback
    if val is None:
        return ""
    s = str(val).strip()
    if s.lower() in ("none", "nan", "#value!", "null", ""):
        return ""
    try:
        if "." in s:
            f = float(s)
            return str(int(f))
        # Keep only digits
        digits = re.sub(r"[^\d]", "", s)
        return digits
    except Exception:
        return re.sub(r"[^\d]", "", s)

def clean_zprn(val):
    if val is None:
        return ""
    s = str(val).strip()
    if s.lower() in ("none", "nan", "#value!", "null", ""):
        return ""
    try:
        if "." in s:
            f = float(s)
            if f.is_integer():
                return str(int(f))
    except Exception:
        pass
    return s

def parse_class_assign(val):
    if not val:
        return (0, "SY", "A")
    s = str(val).strip().upper()
    match = re.search(r'(FY|SY|TY)\s*(?:AN)?\s*[-–\s]+([A-F])', s)
    if match:
        year = match.group(1)
        div = match.group(2)
        return (1, year, div)
    return (0, "SY", "A")

def parse_year_div(sheet_name):
    s = sheet_name.upper().replace(" ", "")
    match = re.search(r'(FY|SY|TY)AN?[-_]?([A-F])', s)
    if match:
        return match.group(1), match.group(2)
    raise ValueError(f"Could not parse Year/Div from sheet: {sheet_name}")

def run_import():
    print(f"Connecting to Central Database: {DB_PATH}")
    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()

    # Verify existing counts
    cursor.execute("SELECT COUNT(*) FROM students")
    prev_students = cursor.fetchone()[0]
    cursor.execute("SELECT COUNT(*) FROM teachers")
    prev_teachers = cursor.fetchone()[0]
    cursor.execute("SELECT COUNT(*) FROM attendance_sessions")
    sessions_count = cursor.fetchone()[0]
    cursor.execute("SELECT COUNT(*) FROM attendance_records")
    records_count = cursor.fetchone()[0]
    cursor.execute("SELECT COUNT(*) FROM misbehavior_warnings")
    warnings_count = cursor.fetchone()[0]

    print(f"Current DB State before import:")
    print(f"  Students: {prev_students}")
    print(f"  Teachers: {prev_teachers}")
    print(f"  Attendance Sessions: {sessions_count} (PRESERVED)")
    print(f"  Attendance Records: {records_count} (PRESERVED)")
    print(f"  Misbehavior Warnings: {warnings_count} (PRESERVED)")

    print(f"\nLoading Excel file: {EXCEL_PATH}")
    wb = openpyxl.load_workbook(EXCEL_PATH, data_only=True)

    # 1. Clear old student and teacher data
    cursor.execute("DELETE FROM students")
    cursor.execute("DELETE FROM teachers")
    conn.commit()

    now = datetime.datetime.now().isoformat()

    # 2. Import Faculty
    ws_fac = wb["Faculty Information Data"]
    faculty_rows = []
    for r in range(2, 28):
        name = clean_str(ws_fac.cell(r, 1).value)
        if not name:
            continue
        mobile = clean_phone(ws_fac.cell(r, 2).value)
        zprn = clean_zprn(ws_fac.cell(r, 3).value)
        email = clean_str(ws_fac.cell(r, 4).value).lower()
        photo = normalize_photo_url(clean_str(ws_fac.cell(r, 5).value)) or ""
        cls_assign = clean_str(ws_fac.cell(r, 6).value)
        subjects = clean_str(ws_fac.cell(r, 7).value)

        is_class_teacher, assigned_year, assigned_div = parse_class_assign(cls_assign)
        pw_hash = hash_password(zprn or "12345")

        cursor.execute("""
        INSERT INTO teachers (
            name, faculty_id, email, password, password_hash, must_change_password, phone, department, designation,
            photo_uri, is_access_granted, is_class_teacher, assigned_class_year,
            assigned_class_division, assigned_subjects_raw, updated_at
        ) VALUES (?, ?, ?, '', ?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """, (
            name,
            zprn,
            email,
            pw_hash,
            mobile,
            "Artificial Intelligence & Machine Learning",
            "Assistant Professor",
            photo,
            1, # Access granted
            is_class_teacher,
            assigned_year,
            assigned_div,
            subjects,
            now
        ))
        faculty_rows.append(name)

    print(f"Successfully imported {len(faculty_rows)} faculty members.")

    # 3. Import Students from all 15 sheets
    total_students_imported = 0
    sheet_import_summary = {}

    for sheet_name in wb.sheetnames:
        if sheet_name == "Faculty Information Data":
            continue

        year, div = parse_year_div(sheet_name)
        ws = wb[sheet_name]

        # Determine start row (skip header if present)
        first_c1 = ws.cell(1, 1).value
        if first_c1 is None or str(first_c1).strip().lower().startswith("roll"):
            start_r = 2
        else:
            start_r = 1

        sheet_count = 0
        for r in range(start_r, ws.max_row + 1):
            raw_roll = ws.cell(r, 1).value
            raw_zprn = ws.cell(r, 2).value
            raw_name = ws.cell(r, 3).value
            raw_contact = ws.cell(r, 4).value
            raw_parent = ws.cell(r, 5).value
            raw_mother = ws.cell(r, 6).value

            if raw_roll is None and raw_zprn is None and raw_name is None:
                continue

            try:
                roll_num = int(float(raw_roll)) if raw_roll is not None else (sheet_count + 1)
            except Exception:
                roll_num = sheet_count + 1

            name = clean_str(raw_name).upper()
            zprn = clean_zprn(raw_zprn)

            # Check fallbacks for damaged excel date cells
            fb = FALLBACK_CELLS.get((sheet_name, roll_num), {})
            contact = clean_phone(raw_contact, fb.get("contact", ""))
            parent_contact = clean_phone(raw_parent, fb.get("parent_contact", ""))
            mother_contact = clean_phone(raw_mother, fb.get("mother_contact", ""))

            cursor.execute("""
            INSERT INTO students (
                roll_number, name, enrollment_no, year, division, gender,
                contact, parent_contact, mother_contact, photo_uri, is_active, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)
            """, (
                roll_num,
                name,
                zprn,
                year,
                div,
                "M", # Default gender
                contact,
                parent_contact,
                mother_contact,
                None,
                now
            ))

            sheet_count += 1
            total_students_imported += 1

        sheet_import_summary[f"{year} {div} ({sheet_name})"] = sheet_count

    # 4. Bump Sync Versions
    cursor.execute("""
    UPDATE sync_meta 
    SET version = version + 1, last_updated = ? 
    WHERE entity_name IN ('students', 'teachers')
    """, (now,))

    conn.commit()

    # Final Verification
    cursor.execute("SELECT COUNT(*) FROM students")
    final_students = cursor.fetchone()[0]
    cursor.execute("SELECT COUNT(*) FROM teachers")
    final_teachers = cursor.fetchone()[0]
    cursor.execute("SELECT entity_name, version, last_updated FROM sync_meta")
    meta_versions = cursor.fetchall()

    conn.close()

    print("\n================ IMPORT REPORT ================")
    print(f"Total Faculty in Database: {final_teachers}")
    print(f"Total Students in Database: {final_students}")
    print("\nBreakdown by Class & Division:")
    for cls_name, cnt in sheet_import_summary.items():
        print(f"  {cls_name}: {cnt} students")

    print("\nUpdated Sync Meta Versions:")
    for m in meta_versions:
        print(f"  Entity: {m[0]} -> Version {m[1]} (Updated: {m[2]})")
    print("===============================================")

if __name__ == "__main__":
    run_import()
