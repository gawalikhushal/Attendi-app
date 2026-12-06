import http.server
import json
import os
import shutil
import socket
import socketserver
import sys
import tempfile
import threading
import time

import requests
import uvicorn

backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, backend_dir)

import app.central_db as central_db


class MockWebhookState:
    fail_mode = True
    received_payloads = []


class MockWebhookHandler(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        body = self.rfile.read(length).decode("utf-8") if length > 0 else "{}"
        if MockWebhookState.fail_mode:
            self.send_response(500)
            self.end_headers()
            self.wfile.write(b'{"status":"error","message":"Temporary failure"}')
            return
        MockWebhookState.received_payloads.append(json.loads(body))
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(b'{"status":"ok"}')

    def log_message(self, format, *args):
        return


def find_free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]


def run_tests():
    prod_db = os.path.join(backend_dir, "attendi_central.db")
    assert os.path.exists(prod_db), f"Production DB missing at {prod_db}"

    with tempfile.TemporaryDirectory() as tmpdir:
        temp_db = os.path.join(tmpdir, "test_attendi_central.db")
        shutil.copy2(prod_db, temp_db)

        # Point central_db to isolated copy so production DB remains spotless
        central_db.DB_PATH = temp_db
        central_db.init_central_db()

        # Start ephemeral local mock Google Apps Script server
        httpd = socketserver.TCPServer(("127.0.0.1", 0), MockWebhookHandler)
        webhook_port = httpd.server_address[1]
        webhook_thread = threading.Thread(target=httpd.serve_forever, daemon=True)
        webhook_thread.start()
        webhook_url = f"http://127.0.0.1:{webhook_port}/exec"

        # Start real FastAPI Uvicorn server on ephemeral port
        from app.main import app
        api_port = find_free_port()
        base_url = f"http://127.0.0.1:{api_port}"
        config = uvicorn.Config(app, host="127.0.0.1", port=api_port, log_level="warning")
        server = uvicorn.Server(config)
        api_thread = threading.Thread(target=server.run, daemon=True)
        api_thread.start()

        http = requests.Session()
        http.trust_env = False

        # Wait until /api/health responds
        deadline = time.time() + 25.0
        healthy = False
        while time.time() < deadline:
            try:
                r = http.get(f"{base_url}/api/health", timeout=1.0)
                if r.status_code == 200:
                    healthy = True
                    break
            except Exception:
                time.sleep(0.1)
        assert healthy, "Uvicorn test server failed to start"

        try:
            # 1. Health & Version check
            r = http.get(f"{base_url}/api/health", timeout=5)
            assert r.status_code == 200 and r.json()["status"] == "healthy"
            assert r.json()["db_backend"] == "sqlite"

            v0 = http.get(f"{base_url}/api/sync/version", timeout=5).json()["versions"]
            assert v0["students"]["version"] >= 1

            # 2. Authentication Tests (Admin + Multi-Faculty + Rejections)
            r = http.post(f"{base_url}/api/auth/login", json={
                "role": "ADMIN", "username": "ZealPoly@2026", "password": "Kzeal@2026"
            }, timeout=5)
            assert r.status_code == 200 and r.json()["authenticated"] is True

            r_legacy = http.post(f"{base_url}/api/auth/login", json={
                "role": "ADMIN", "username": "ZealPoly@2026", "password": "admin123"
            }, timeout=5)
            assert r_legacy.status_code == 401

            r_fac1 = http.post(f"{base_url}/api/auth/login", json={
                "role": "TEACHER", "username": "khushal.gawali@zealeducation.com", "password": "11299"
            }, timeout=5)
            assert r_fac1.status_code == 200
            fac1 = r_fac1.json()["teacher"]
            assert fac1.get("password", "") == "" and "password_hash" not in fac1
            assert "thumbnail?id=" in fac1.get("photo_uri", "")

            r_fac2 = http.post(f"{base_url}/api/auth/login", json={
                "role": "TEACHER", "username": "zuber.shaikh@zealeducation.com", "password": "11255"
            }, timeout=5)
            assert r_fac2.status_code == 200
            fac2 = r_fac2.json()["teacher"]

            # Cross-faculty ZPRN rejection
            r_cross = http.post(f"{base_url}/api/auth/login", json={
                "role": "TEACHER", "username": "khushal.gawali@zealeducation.com", "password": "11255"
            }, timeout=5)
            assert r_cross.status_code == 401

            # 3. Password change endpoint
            r_pw = http.post(f"{base_url}/api/auth/change-password", json={
                "role": "TEACHER",
                "username": "zuber.shaikh@zealeducation.com",
                "current_password": "11255",
                "new_password": "ZuberNew@2026"
            }, timeout=5)
            assert r_pw.status_code == 200
            assert http.post(f"{base_url}/api/auth/login", json={
                "role": "TEACHER", "username": "zuber.shaikh@zealeducation.com", "password": "11255"
            }, timeout=5).status_code == 401
            assert http.post(f"{base_url}/api/auth/login", json={
                "role": "TEACHER", "username": "zuber.shaikh@zealeducation.com", "password": "ZuberNew@2026"
            }, timeout=5).status_code == 200
            print("[OK] HTTP /api/auth/login & /api/auth/change-password verified.")

            # 4. Simulated Multi-Device Sync: Revoke teacher access on Device A -> reflected on Device B
            fac1_id = fac1["id"]
            v_before_t = http.get(f"{base_url}/api/sync/version", timeout=5).json()["versions"]["teachers"]["version"]
            r_rev = http.put(f"{base_url}/api/sync/teachers/{fac1_id}/access", json={"isAccessGranted": False}, timeout=5)
            assert r_rev.status_code == 200 and r_rev.json()["isAccessGranted"] is False

            v_after_t = http.get(f"{base_url}/api/sync/version", timeout=5).json()["versions"]["teachers"]["version"]
            assert v_after_t > v_before_t, "Teachers sync version did not increment!"

            # Device B heartbeat & login must immediately reflect revocation
            r_hb = http.get(f"{base_url}/api/sync/teachers/{fac1_id}/status", timeout=5)
            assert r_hb.status_code == 200 and r_hb.json()["isAccessGranted"] is False
            assert http.post(f"{base_url}/api/auth/login", json={
                "role": "TEACHER", "username": "khushal.gawali@zealeducation.com", "password": "11299"
            }, timeout=5).status_code == 403

            # Re-grant access & verify restored
            assert http.put(f"{base_url}/api/sync/teachers/{fac1_id}/access", json={"isAccessGranted": True}, timeout=5).status_code == 200
            assert http.post(f"{base_url}/api/auth/login", json={
                "role": "TEACHER", "username": "khushal.gawali@zealeducation.com", "password": "11299"
            }, timeout=5).status_code == 200
            print("[OK] Instant faculty access revoke/grant propagation & 403 block verified.")

            # 5. Simulated Multi-Device Student CRUD + Settings Sync without duplicates
            v_before_s = http.get(f"{base_url}/api/sync/version", timeout=5).json()["versions"]["students"]["version"]
            r_add = http.post(f"{base_url}/api/sync/students", json={
                "rollNumber": 999,
                "enrollmentNo": "99999999999",
                "name": "SYNC TEST STUDENT",
                "year": "SY",
                "division": "D",
                "contact": "9876543210",
                "parentContact": "9876543211",
                "motherContact": "9876543212"
            }, timeout=5)
            assert r_add.status_code == 200
            created_student = r_add.json()["data"]
            s_id = created_student["id"]

            # Update on Device A
            assert http.put(f"{base_url}/api/sync/students/{s_id}", json={
                "rollNumber": 999,
                "enrollmentNo": "99999999999",
                "name": "SYNC TEST STUDENT UPDATED",
                "year": "SY",
                "division": "D",
                "contact": "9876543210",
                "parentContact": "9876543211",
                "motherContact": "9998887776"
            }, timeout=5).status_code == 200

            # Update webhook URL in central settings
            assert http.put(f"{base_url}/api/sync/settings", json={"google_sheets_webhook_url": webhook_url}, timeout=5).status_code == 200

            v_after_s = http.get(f"{base_url}/api/sync/version", timeout=5).json()["versions"]["students"]["version"]
            assert v_after_s > v_before_s

            # Device B pulls full bundle
            bundle = http.get(f"{base_url}/api/sync/all", timeout=10).json()
            assert bundle["settings"]["google_sheets_webhook_url"] == webhook_url
            matching = [s for s in bundle["students"] if s.get("enrollment_no") == "99999999999"]
            assert len(matching) == 1, f"Duplicate students created: {matching}"
            assert matching[0]["name"] == "SYNC TEST STUDENT UPDATED"
            assert matching[0]["mother_contact"] == "9998887776"
            print("[OK] Device A -> Central DB -> Device B student & settings sync verified (zero duplicates).")

            # 6. Fast Attendance Submit + Idempotency + Outbox Retry & Flush
            MockWebhookState.fail_mode = True
            client_uuid = "e2e-session-uuid-12345"
            att_payload = {
                "year": "SY",
                "division": "D",
                "subject": "DMS",
                "date": "2026-12-01",
                "time_slot": "09:00 AM - 10:00 AM",
                "teacher_name": fac2["name"],
                "client_session_uuid": client_uuid,
                "sheets_webhook_url": webhook_url,
                "records": [
                    {"roll_number": 1, "name": "ALHAT SANKALPA SANDEEP", "enrollment_no": "25252270526", "is_present": True},
                    {"roll_number": 2, "name": "AMALE ISHWARI GANESH", "enrollment_no": "25252270527", "is_present": False},
                ]
            }
            sub1 = http.post(f"{base_url}/api/attendance/submit", json=att_payload, timeout=10)
            assert sub1.status_code == 200
            sub1_json = sub1.json()
            assert sub1_json["status"] == "success"
            assert sub1_json["records_saved"] == 2
            assert sub1_json["sheets_queued"] is True

            # Duplicate tap with same client_session_uuid must not duplicate session
            sub2 = http.post(f"{base_url}/api/attendance/submit", json=att_payload, timeout=10)
            assert sub2.status_code == 200
            assert sub2.json()["session_id"] == sub1_json["session_id"]

            # Allow FastAPI BackgroundTasks to finish attempting webhook
            time.sleep(1.0)
            outbox_mid = http.get(f"{base_url}/api/sync/sheets-outbox", timeout=5).json()
            pending_or_failed = outbox_mid["counts"].get("PENDING", 0) + outbox_mid["counts"].get("FAILED", 0)
            assert pending_or_failed >= 1, f"Expected queued/failed outbox item, got {outbox_mid}"

            # Now restore mock Google Sheets webhook and force immediate retry
            MockWebhookState.fail_mode = False
            retry_res = http.post(f"{base_url}/api/sync/sheets-outbox/retry", timeout=5)
            assert retry_res.status_code == 200

            # Poll briefly until background outbox flush delivers payload
            delivered = False
            for _ in range(30):
                if len(MockWebhookState.received_payloads) >= 1:
                    delivered = True
                    break
                time.sleep(0.2)
            assert delivered, "Webhook never received retried attendance!"
            assert MockWebhookState.received_payloads[0]["subject"] == "DMS"

            outbox_done = http.get(f"{base_url}/api/sync/sheets-outbox", timeout=5).json()
            assert outbox_done["counts"].get("SYNCED", 0) >= 1, f"Outbox should record SYNCED: {outbox_done}"
            print("[OK] Attendance DB-first save, idempotency, outbox retry on failure, and webhook delivery verified.")
        finally:
            server.should_exit = True
            api_thread.join(timeout=5)
            httpd.shutdown()
            httpd.server_close()

    print("\nALL E2E API, SYNC, AUTH, AND OUTBOX TESTS PASSED!")


if __name__ == "__main__":
    run_tests()
