import sys
import os
backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, backend_dir)

from fastapi.testclient import TestClient
from app.main import app

client = TestClient(app)

def test_endpoints():
    print("Testing Central Backend Endpoints...")
    
    # 1. Health
    r = client.get("/api/health")
    assert r.status_code == 200, f"Health failed: {r.text}"
    print("  [OK] /api/health ->", r.json()["status"])

    # 2. Sync Versions
    r = client.get("/api/sync/version")
    assert r.status_code == 200, f"Sync version failed: {r.text}"
    versions = r.json()
    print("  [OK] /api/sync/version ->", versions)

    # 3. Full Sync Bundle
    r = client.get("/api/sync/all")
    assert r.status_code == 200, f"Sync all failed: {r.text}"
    data = r.json()
    assert len(data["students"]) == 980, f"Expected 980 students, got {len(data['students'])}"
    assert len(data["teachers"]) == 26, f"Expected 26 teachers, got {len(data['teachers'])}"
    print(f"  [OK] /api/sync/all -> {len(data['students'])} students, {len(data['teachers'])} teachers")

    # 4. Teachers list
    r = client.get("/api/teachers")
    assert r.status_code == 200
    teachers = r.json()
    print(f"  [OK] /api/teachers -> {len(teachers)} teachers")

    # 5. Students list by year/div
    r = client.get("/api/students?year=SY&division=D")
    assert r.status_code == 200
    st_syd = r.json()
    assert len(st_syd) == 74
    print(f"  [OK] /api/students?year=SY&division=D -> {len(st_syd)} students (SY-D)")

    # 6. College Excel Export
    r = client.get("/api/attendance/export-college-excel")
    assert r.status_code == 200
    assert "spreadsheetml" in r.headers.get("content-type", "")
    print(f"  [OK] /api/attendance/export-college-excel -> {len(r.content)} bytes generated")

    print("\nALL CENTRAL API ENDPOINTS FUNCTIONING PERFECTLY!")

if __name__ == "__main__":
    test_endpoints()
