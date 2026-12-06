import sys
import os
import asyncio
backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, backend_dir)

from app.central_db import (
    get_sync_versions, get_all_sync_bundle, get_all_students,
    get_all_teachers, get_central_attendance_sessions
)
from app.college_excel import get_master_excel_path

async def run_direct_tests():
    print("Testing Central Database Functions Directly...")
    
    # 1. Sync Versions
    versions = get_sync_versions()
    print("  [OK] Sync Versions:", versions)

    # 2. Bundle
    bundle = get_all_sync_bundle()
    assert bundle["status"] == "success"
    assert len(bundle["students"]) == 980
    assert len(bundle["teachers"]) == 26
    print(f"  [OK] Sync Bundle: {len(bundle['students'])} students, {len(bundle['teachers'])} teachers")

    # 3. Filtered students
    syd_students = get_all_students(year="SY", division="D")
    assert len(syd_students) == 74
    print(f"  [OK] Filtered Students (SY-D): {len(syd_students)} students")

    # 4. Filtered students (FY-A)
    fya_students = get_all_students(year="FY", division="A")
    assert len(fya_students) == 65
    print(f"  [OK] Filtered Students (FY-A): {len(fya_students)} students")

    # 5. Master College Excel Path
    excel_path = get_master_excel_path()
    assert os.path.exists(excel_path)
    print(f"  [OK] Master College Excel: {excel_path} ({os.path.getsize(excel_path)} bytes)")

    print("\nALL BACKEND CHECKS VERIFIED SUCCESSFULLY!")

if __name__ == "__main__":
    asyncio.run(run_direct_tests())
