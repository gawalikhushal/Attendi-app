import os
import asyncio
from contextlib import asynccontextmanager
from typing import Optional
import pandas as pd
from fastapi import FastAPI, UploadFile, File, Form, HTTPException, Query, Response, BackgroundTasks
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import StreamingResponse, FileResponse
from fastapi.staticfiles import StaticFiles

from app.models import (
    FullAnalyticsResponse, StudentDetailResponse, GoogleSheetImportRequest,
    AttendanceSubmissionPayload, AuthLoginRequest, ChangePasswordRequest
)
from app.parser import parse_attendance_file
from app.analytics import compute_analytics, get_student_detail
from app.pdf_generator import generate_student_pdf, generate_batch_defaulters_zip
from app.sample_data import generate_sample_attendance_df, generate_sample_excel_files
from app.google_sheets import fetch_google_sheet
from app.central_db import (
    init_central_db, get_sync_versions, get_all_students,
    upsert_student, delete_student, bulk_upsert_students,
    get_all_teachers, upsert_teacher, update_teacher_access,
    delete_teacher, get_teacher_status,
    save_central_attendance_session, get_central_attendance_sessions,
    get_all_misbehaviors, upsert_misbehavior, delete_misbehavior,
    get_all_sync_bundle, authenticate_user, change_user_password,
    get_app_settings, update_app_settings,
    enqueue_sheets_outbox, process_sheets_outbox_batch,
    get_sheets_outbox_summary, retry_failed_sheets_outbox, is_postgres
)
from app.college_excel import update_college_master_excel, get_master_excel_path


async def _sheets_outbox_worker():
    """Background worker that retries pending/failed Google Sheets outbox items automatically."""
    while True:
        try:
            await asyncio.to_thread(process_sheets_outbox_batch, 10)
        except Exception as exc:
            print(f"Outbox worker error: {exc}")
        await asyncio.sleep(5)


@asynccontextmanager
async def lifespan(app: FastAPI):
    init_central_db()
    worker_task = asyncio.create_task(_sheets_outbox_worker())
    try:
        yield
    finally:
        worker_task.cancel()


app = FastAPI(
    title="Attendi - Student Attendance Analysis System API",
    version="2.0.0",
    description="Comprehensive Attendance Analytics, Defaulter Tracking, Bunking Patterns, and Parent PDF Generator",
    lifespan=lifespan
)

# Enable CORS for frontend development
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Global in-memory dataset store
DATA_STORE = {
    "df": None,
    "metadata": {},
    "threshold_pct": 75.0,
    "institution_name": "Government Polytechnic & Engineering College"
}

def init_default_data():
    """Pre-seed system with realistic college sample data on first start"""
    if DATA_STORE["df"] is None:
        df_sample = generate_sample_attendance_df()
        DATA_STORE["df"] = df_sample
        DATA_STORE["metadata"] = {
            "source": "College Attendance Matrix (SY AIML-D)",
            "format_type": "College Timetable Matrix (Multi-Row Header)",
            "total_records": len(df_sample),
            "total_students": df_sample["student_id"].nunique(),
            "total_subjects": df_sample["subject"].nunique(),
            "total_periods": df_sample["period"].nunique(),
            "start_date": df_sample["date"].min(),
            "end_date": df_sample["date"].max(),
            "available_sheets": ["SY AIML-D", "SY AIML-A", "SY AIML-B"]
        }

init_default_data()
init_central_db()

@app.get("/api/health")
def health_check():
    return {
        "status": "healthy",
        "db_backend": "postgresql" if is_postgres() else "sqlite",
        "has_data": DATA_STORE["df"] is not None,
        "metadata": DATA_STORE.get("metadata", {}),
        "sync_versions": get_sync_versions()
    }

# ==============================================================
# Authentication Endpoints (Secure PBKDF2 Hashed Credentials)
# ==============================================================

@app.post("/api/auth/login")
def login_endpoint(payload: AuthLoginRequest):
    """Authenticate Admin (ZealPoly@2026) or Faculty (email + ZPRN / password)."""
    res = authenticate_user(payload.role, payload.username, payload.password)
    if not res.get("authenticated"):
        raise HTTPException(status_code=res.get("status_code", 401), detail=res.get("error", "Authentication failed"))
    return {"status": "success", **res}

@app.post("/api/auth/change-password")
def change_password_endpoint(payload: ChangePasswordRequest):
    """Secure password change for Admin or Faculty."""
    res = change_user_password(payload.role, payload.username, payload.current_password, payload.new_password)
    if not res.get("success"):
        raise HTTPException(status_code=res.get("status_code", 400), detail=res.get("error", "Password update failed"))
    return {"status": "success", "message": res.get("message")}

# ==============================================================
# Centralized App Settings & Outbox Monitoring Endpoints
# ==============================================================

@app.get("/api/sync/settings")
def fetch_app_settings():
    return {"status": "success", "settings": get_app_settings()}

@app.put("/api/sync/settings")
def save_app_settings(payload: dict):
    updated = update_app_settings(payload)
    return {"status": "success", "settings": updated}

@app.get("/api/sync/sheets-outbox")
def get_sheets_outbox_status():
    return {"status": "success", **get_sheets_outbox_summary()}

@app.post("/api/sync/sheets-outbox/retry")
def trigger_outbox_retry(background_tasks: BackgroundTasks):
    requeued = retry_failed_sheets_outbox()
    background_tasks.add_task(process_sheets_outbox_batch, 25)
    return {"status": "success", "requeued": requeued}

# ==============================================================
# Centralized Real-Time Dynamic Sync Endpoints (Students, Faculty, Attendance, Warnings)
# ==============================================================

@app.get("/api/sync/all")
def fetch_all_sync_bundle():
    """Returns complete snapshot of students, teachers, attendance, and warnings for instant hydration"""
    return get_all_sync_bundle()

@app.get("/api/sync/version")
def get_version_info():
    """Poll version info across all installed client apps"""
    return {
        "status": "success",
        "versions": get_sync_versions()
    }

@app.get("/api/sync/students")
def fetch_students(year: Optional[str] = None, division: Optional[str] = None):
    """Retrieve dynamic student roster from central database"""
    students = get_all_students(year, division)
    return {
        "status": "success",
        "count": len(students),
        "students": students,
        "version": get_sync_versions().get("students", {}).get("version", 1)
    }

@app.post("/api/sync/students")
def create_student(payload: dict):
    """Admin adds a new student centrally"""
    result = upsert_student(payload)
    return {"status": "success", "message": "Student created successfully", "data": result}

@app.put("/api/sync/students/{student_id}")
def update_student_record(student_id: int, payload: dict):
    """Admin or Class Teacher updates student centrally"""
    payload["id"] = student_id
    result = upsert_student(payload)
    return {"status": "success", "message": "Student updated successfully", "data": result}

@app.delete("/api/sync/students/{student_id}")
def remove_student_record(student_id: int):
    """Admin removes student centrally"""
    delete_student(student_id)
    return {"status": "success", "message": f"Student {student_id} deactivated"}

@app.post("/api/sync/students/bulk")
def bulk_import_students_central(payload: dict):
    """Admin bulk imports students centrally"""
    students_list = payload.get("students", [])
    count = bulk_upsert_students(students_list)
    return {"status": "success", "message": f"Successfully synchronized {count} students centrally"}

@app.get("/api/sync/teachers")
def fetch_teachers():
    """Retrieve all teachers with access statuses and assignments"""
    teachers = get_all_teachers()
    return {
        "status": "success",
        "count": len(teachers),
        "teachers": teachers,
        "version": get_sync_versions().get("teachers", {}).get("version", 1)
    }

@app.post("/api/sync/teachers")
def create_teacher(payload: dict):
    """Admin adds a new teacher centrally"""
    result = upsert_teacher(payload)
    return {"status": "success", "message": "Teacher created successfully", "data": result}

@app.put("/api/sync/teachers/{teacher_id}")
def update_teacher_record(teacher_id: int, payload: dict):
    """Admin modifies teacher assignments or details"""
    payload["id"] = teacher_id
    result = upsert_teacher(payload)
    return {"status": "success", "message": "Teacher updated successfully", "data": result}

@app.put("/api/sync/teachers/{teacher_id}/access")
def toggle_teacher_access_endpoint(teacher_id: int, payload: dict):
    """Admin grants or revokes access for a teacher"""
    is_granted = payload.get("isAccessGranted", True)
    email = payload.get("email")
    update_teacher_access(teacher_id, is_granted, email=email)
    return {
        "status": "success",
        "message": f"Teacher access {'granted' if is_granted else 'revoked'}",
        "isAccessGranted": is_granted
    }

@app.delete("/api/sync/teachers/{teacher_id}")
def remove_teacher_record(teacher_id: int):
    """Admin deletes a teacher centrally"""
    delete_teacher(teacher_id)
    return {"status": "success", "message": f"Teacher {teacher_id} removed centrally"}

@app.get("/api/sync/teachers/{teacher_id}/status")
def check_teacher_status(teacher_id: int):
    """Lightweight session heartbeat: Check if logged-in teacher's access is still valid"""
    status = get_teacher_status(teacher_id)
    if not status:
        return {"status": "not_found", "isAccessGranted": False}
    return {
        "status": "success",
        "isAccessGranted": bool(status["is_access_granted"]),
        "isClassTeacher": bool(status["is_class_teacher"]),
        "assignedYear": status["assigned_class_year"],
        "assignedDivision": status["assigned_class_division"]
    }

# ==================== ATTENDANCE SYNC ENDPOINTS ====================

@app.get("/api/sync/attendance")
def fetch_central_attendance(
    year: Optional[str] = None,
    division: Optional[str] = None,
    date: Optional[str] = None
):
    """Retrieve central attendance sessions with records across all devices"""
    sessions = get_central_attendance_sessions(year, division, date)
    return {
        "status": "success",
        "count": len(sessions),
        "sessions": sessions,
        "version": get_sync_versions().get("attendance", {}).get("version", 1)
    }

# ==================== MISBEHAVIOR SYNC ENDPOINTS ====================

@app.get("/api/sync/misbehavior")
def fetch_all_misbehavior_warnings(
    year: Optional[str] = None,
    division: Optional[str] = None
):
    """Retrieve disciplinary warnings across all devices"""
    warnings = get_all_misbehaviors(year, division)
    return {
        "status": "success",
        "count": len(warnings),
        "warnings": warnings,
        "version": get_sync_versions().get("misbehavior", {}).get("version", 1)
    }

@app.post("/api/sync/misbehavior")
def record_student_misbehavior(payload: dict):
    """Faculty or Class Teacher records / increments a warning centrally"""
    result = upsert_misbehavior(payload)
    return {
        "status": "success",
        "message": f"Warning recorded. Total warnings for student: {result.get('warning_count', 1)}",
        "data": result
    }

@app.delete("/api/sync/misbehavior/{incident_id}")
def remove_student_misbehavior(incident_id: int):
    """Admin or Class Teacher removes a resolved warning"""
    delete_misbehavior(incident_id)
    return {"status": "success", "message": f"Warning {incident_id} removed"}


@app.post("/api/upload")
async def upload_attendance_file(
    file: UploadFile = File(...),
    threshold_pct: float = Form(75.0),
    institution_name: Optional[str] = Form("Government Polytechnic & Engineering College"),
    sheet_name: Optional[str] = Form(None)
):
    """Upload Excel (.xlsx, .xls) or CSV attendance sheet with optional sheet_name"""
    contents = await file.read()
    filename = file.filename or "uploaded_sheet.xlsx"
    
    try:
        df, meta = parse_attendance_file(contents, filename, sheet_name=sheet_name)
        DATA_STORE["df"] = df
        DATA_STORE["metadata"] = meta
        DATA_STORE["threshold_pct"] = threshold_pct
        if institution_name:
            DATA_STORE["institution_name"] = institution_name
            
        analytics = compute_analytics(df, threshold_pct)
        return {
            "message": "File parsed and loaded successfully!",
            "metadata": meta,
            "analytics": analytics
        }
    except Exception as e:
        raise HTTPException(status_code=400, detail=f"Parsing error: {str(e)}")

@app.post("/api/load-sample")
def load_sample_dataset(threshold_pct: float = Query(75.0)):
    """Reset to realistic college sample dataset"""
    df_sample = generate_sample_attendance_df()
    DATA_STORE["df"] = df_sample
    DATA_STORE["threshold_pct"] = threshold_pct
    DATA_STORE["metadata"] = {
        "source": "College Attendance Matrix (SY AIML-D)",
        "format_type": "College Timetable Matrix (Multi-Row Header)",
        "total_records": len(df_sample),
        "total_students": df_sample["student_id"].nunique(),
        "total_subjects": df_sample["subject"].nunique(),
        "total_periods": df_sample["period"].nunique(),
        "start_date": df_sample["date"].min(),
        "end_date": df_sample["date"].max(),
        "available_sheets": ["SY AIML-D", "SY AIML-A", "SY AIML-B"]
    }
    analytics = compute_analytics(df_sample, threshold_pct)
    return {
        "message": "College dataset loaded successfully!",
        "metadata": DATA_STORE["metadata"],
        "analytics": analytics
    }

@app.get("/api/analytics", response_model=FullAnalyticsResponse)
def get_analytics(threshold_pct: Optional[float] = None):
    """Get active dataset analytics"""
    if DATA_STORE["df"] is None:
        raise HTTPException(status_code=404, detail="No attendance data uploaded yet.")
    
    th = threshold_pct if threshold_pct is not None else DATA_STORE.get("threshold_pct", 75.0)
    DATA_STORE["threshold_pct"] = th
    return compute_analytics(DATA_STORE["df"], th)

@app.get("/api/student/{student_id}", response_model=StudentDetailResponse)
def get_student_analytics(student_id: str, threshold_pct: Optional[float] = None):
    """Get drilldown for an individual student"""
    if DATA_STORE["df"] is None:
        raise HTTPException(status_code=404, detail="No attendance data uploaded yet.")
    
    th = threshold_pct if threshold_pct is not None else DATA_STORE.get("threshold_pct", 75.0)
    try:
        return get_student_detail(DATA_STORE["df"], student_id, th)
    except ValueError as e:
        raise HTTPException(status_code=404, detail=str(e))

@app.get("/api/student/{student_id}/pdf")
def download_student_pdf(
    student_id: str,
    threshold_pct: Optional[float] = None,
    institution_name: Optional[str] = None
):
    """Generate and stream PDF Parent Notice for a specific student"""
    if DATA_STORE["df"] is None:
        raise HTTPException(status_code=404, detail="No attendance data uploaded yet.")
        
    th = threshold_pct if threshold_pct is not None else DATA_STORE.get("threshold_pct", 75.0)
    inst = institution_name or DATA_STORE.get("institution_name", "Academic Institute Attendance Cell")
    
    try:
        detail = get_student_detail(DATA_STORE["df"], student_id, th)
        pdf_bytes = generate_student_pdf(detail, inst)
        
        filename = f"Attendance_Notice_Roll_{detail.student.student_id}.pdf"
        return Response(
            content=pdf_bytes,
            media_type="application/pdf",
            headers={"Content-Disposition": f'attachment; filename="{filename}"'}
        )
    except ValueError as e:
        raise HTTPException(status_code=404, detail=str(e))

@app.get("/api/defaulters/pdf-zip")
def download_defaulters_zip(
    threshold_pct: Optional[float] = None,
    institution_name: Optional[str] = None
):
    """Generate and stream a ZIP archive of all parent notices for defaulter students"""
    if DATA_STORE["df"] is None:
        raise HTTPException(status_code=404, detail="No attendance data uploaded yet.")
        
    th = threshold_pct if threshold_pct is not None else DATA_STORE.get("threshold_pct", 75.0)
    inst = institution_name or DATA_STORE.get("institution_name", "Academic Institute Attendance Cell")
    
    zip_bytes = generate_batch_defaulters_zip(DATA_STORE["df"], th, inst)
    filename = f"Defaulters_Parent_Notices_Threshold_{int(th)}pct.zip"
    
    return Response(
        content=zip_bytes,
        media_type="application/zip",
        headers={"Content-Disposition": f'attachment; filename="{filename}"'}
    )

@app.post("/api/google-sheets/import")
def import_from_google_sheet(payload: GoogleSheetImportRequest, threshold_pct: float = Query(75.0)):
    """Import attendance data directly from a Google Sheet URL"""
    try:
        df, meta = fetch_google_sheet(payload.sheet_url)
        DATA_STORE["df"] = df
        DATA_STORE["metadata"] = meta
        DATA_STORE["threshold_pct"] = threshold_pct
        
        analytics = compute_analytics(df, threshold_pct)
        return {
            "message": "Google Sheet successfully synced and analyzed!",
            "metadata": meta,
            "analytics": analytics
        }
    except Exception as e:
        raise HTTPException(status_code=400, detail=str(e))

def _sync_excel_and_sheets_background(
    payload_dict: dict,
    records_dict_list: list,
    new_df: pd.DataFrame,
    class_label: str
):
    """Runs local Excel export updates and Google Sheets outbox flush off the request thread."""
    try:
        class_students = get_all_students(payload_dict["year"], payload_dict["division"])
        update_college_master_excel(
            year=payload_dict["year"],
            division=payload_dict["division"],
            subject=payload_dict["subject"],
            date_str=payload_dict["date"],
            time_slot=payload_dict["time_slot"],
            records=records_dict_list,
            all_students_for_class=class_students
        )
    except Exception as exc:
        print(f"Notice: could not update multi-tab college excel: {exc}")

    try:
        base_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
        sample_dir = os.path.join(os.path.dirname(base_dir), "sample_data")
        os.makedirs(sample_dir, exist_ok=True)
        live_excel_path = os.path.join(sample_dir, "live_attendance_master.xlsx")
        live_csv_path = os.path.join(sample_dir, "live_attendance_master.csv")

        if os.path.exists(live_csv_path):
            try:
                existing_df = pd.read_csv(live_csv_path)
                # Deduplicate same (date, class, subject, period, student_id)
                mask = (
                    (existing_df["date"].astype(str) == str(payload_dict["date"])) &
                    (existing_df["class"].astype(str) == class_label) &
                    (existing_df["subject"].astype(str) == str(payload_dict["subject"])) &
                    (existing_df["period"].astype(str) == str(payload_dict["period"]))
                )
                combined_csv_df = pd.concat([existing_df[~mask], new_df], ignore_index=True)
            except Exception:
                combined_csv_df = new_df
        else:
            combined_csv_df = new_df

        combined_csv_df.to_csv(live_csv_path, index=False)
        combined_csv_df.to_excel(live_excel_path, index=False)
    except Exception as exc:
        print(f"Notice: could not update live csv/excel: {exc}")

    # Flush queued Google Sheets outbox without delaying UI
    try:
        process_sheets_outbox_batch(10)
    except Exception as exc:
        print(f"Outbox immediate flush notice: {exc}")


@app.post("/api/attendance/submit")
def submit_attendance_session(payload: AttendanceSubmissionPayload, background_tasks: BackgroundTasks):
    """
    Fast, reliable attendance submission:
    1. Saves idempotently to central database (returns immediately once persisted).
    2. Enqueues Google Sheets sync into persistent transactional outbox.
    3. Triggers background Excel matrix update & non-blocking Google Sheets outbox delivery.
    """
    rows = []
    class_label = f"{payload.year} {payload.division}".strip()
    resolved_slot = (payload.time_slot or payload.period or "Period 1").strip()
    for rec in payload.records:
        status_char = "P" if rec.is_present else "A"
        rows.append({
            "date": payload.date,
            "student_id": str(rec.roll_number),
            "name": rec.name,
            "class": class_label,
            "subject": payload.subject,
            "period": resolved_slot,
            "status": status_char,
            "enrollment_no": rec.enrollment_no or ""
        })

    new_df = pd.DataFrame(rows)

    records_dict_list = [
        {
            "student_id": rec.student_id or str(rec.roll_number),
            "roll_number": rec.roll_number,
            "name": rec.name,
            "enrollment_no": rec.enrollment_no,
            "is_present": rec.is_present
        } for rec in payload.records
    ]

    # 1. Persist safely and idempotently in central SQLite database FIRST
    session_payload = {
        "client_session_uuid": payload.client_session_uuid,
        "year": payload.year,
        "division": payload.division,
        "subject": payload.subject,
        "date": payload.date,
        "time_slot": resolved_slot,
        "period": resolved_slot,
        "teacher_name": payload.teacher_name or "",
        "records": records_dict_list
    }
    central_res = save_central_attendance_session(session_payload)
    session_id = central_res.get("session_id")
    idempotency_key = central_res.get("idempotency_key")

    # 2. Enqueue transactional Google Sheets outbox entry in primary DB
    sheets_payload = {
        "year": payload.year,
        "division": payload.division,
        "tab_name": f"{payload.year} AIML-{payload.division}",
        "subject": payload.subject,
        "date": payload.date,
        "time_slot": resolved_slot,
        "period": resolved_slot,
        "idempotency_key": idempotency_key,
        "records": records_dict_list
    }
    outbox_res = enqueue_sheets_outbox(
        session_id=session_id,
        idempotency_key=idempotency_key,
        payload=sheets_payload,
        webhook_url=payload.sheets_webhook_url
    )

    # 3. Update in-memory analytics store
    if DATA_STORE["df"] is not None:
        DATA_STORE["df"] = pd.concat([DATA_STORE["df"], new_df], ignore_index=True)
    else:
        DATA_STORE["df"] = new_df

    DATA_STORE["metadata"] = {
        "source": f"Live Teacher App ({class_label})",
        "format_type": "Live Detailed Log",
        "total_records": len(DATA_STORE["df"]),
        "total_students": DATA_STORE["df"]["student_id"].nunique(),
        "total_subjects": DATA_STORE["df"]["subject"].nunique(),
        "total_periods": DATA_STORE["df"]["period"].nunique(),
        "start_date": str(DATA_STORE["df"]["date"].min()),
        "end_date": str(DATA_STORE["df"]["date"].max()),
        "available_sheets": [class_label]
    }

    # 4. Run Excel export and Google Sheets outbox delivery asynchronously so UI never lags
    background_tasks.add_task(
        _sync_excel_and_sheets_background,
        {
            "year": payload.year,
            "division": payload.division,
            "subject": payload.subject,
            "date": payload.date,
            "time_slot": resolved_slot,
            "period": resolved_slot
        },
        records_dict_list,
        new_df,
        class_label
    )

    return {
        "status": "success",
        "message": f"Saved {len(new_df)} attendance records for {class_label} - {payload.subject}. Google Sheets queued automatically.",
        "records_saved": len(new_df),
        "session_id": session_id,
        "idempotency_key": idempotency_key,
        "sheets_queued": outbox_res.get("queued", True),
        "excel_file": "AIML Attendance Odd sem 2026-27 .xlsx",
        "total_records_in_system": len(DATA_STORE["df"])
    }

@app.get("/api/attendance/export-college-excel")
def export_college_format_live_excel():
    """Download the official multi-tab College Attendance workbook (AIML Attendance Odd sem 2026-27 .xlsx)"""
    file_path = get_master_excel_path()
    if not os.path.exists(file_path):
        # Initialize if not created yet
        students = get_all_students("SY", "D")
        update_college_master_excel("SY", "D", "RIS -SML", "16/10/2026", "8:00 TO 9:00", [], students)
        
    return FileResponse(
        path=file_path,
        filename="AIML Attendance Odd sem 2026-27 .xlsx",
        media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    )


@app.get("/api/attendance/export-live-excel")
def export_live_excel():
    """Download the live master Excel spreadsheet updated by teachers"""
    base_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    sample_dir = os.path.join(os.path.dirname(base_dir), "sample_data")
    live_excel_path = os.path.join(sample_dir, "live_attendance_master.xlsx")
    
    if not os.path.exists(live_excel_path):
        if DATA_STORE["df"] is not None:
            DATA_STORE["df"].to_excel(live_excel_path, index=False)
        else:
            raise HTTPException(status_code=404, detail="No live attendance records found.")
            
    return FileResponse(
        path=live_excel_path,
        filename="live_attendance_master.xlsx",
        media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    )

@app.get("/api/templates/college-format")
def download_college_format_template():
    """Download clean Excel sample template for College Multi-Row Timetable format (SY AIML-D style)"""
    _, _, college_bytes = generate_sample_excel_files()
    return Response(
        content=college_bytes,
        media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        headers={"Content-Disposition": 'attachment; filename="Attendi_Sample_College_Timetable_Format.xlsx"'}
    )

@app.get("/api/templates/detailed-log")
def download_detailed_log_template():
    """Download clean Excel sample template for Detailed Log format"""
    log_bytes, _, _ = generate_sample_excel_files()
    return Response(
        content=log_bytes,
        media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        headers={"Content-Disposition": 'attachment; filename="Attendi_Sample_Detailed_Log.xlsx"'}
    )

@app.get("/api/templates/matrix")
def download_matrix_template():
    """Download clean Excel sample template for Matrix/Timetable format"""
    _, matrix_bytes, _ = generate_sample_excel_files()
    return Response(
        content=matrix_bytes,
        media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        headers={"Content-Disposition": 'attachment; filename="Attendi_Sample_Timetable_Matrix.xlsx"'}
    )

# Static frontend files mounting if built
backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
root_dir = os.path.dirname(backend_dir)
dist_path = os.path.join(root_dir, "frontend", "dist")
if os.path.isdir(dist_path):
    app.mount("/", StaticFiles(directory=dist_path, html=True), name="static")
