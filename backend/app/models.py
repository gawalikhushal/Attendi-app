from pydantic import BaseModel, Field
from typing import List, Optional, Dict, Any

class StudentSummary(BaseModel):
    student_id: str
    enrollment_no: Optional[str] = None
    name: str
    grade_class: Optional[str] = "Class A"
    student_contact: Optional[str] = None
    parent_contact: Optional[str] = None
    total_sessions: int
    attended_sessions: int
    absent_sessions: int
    late_sessions: int = 0
    attendance_pct: float
    risk_level: str  # "Critical" (<65%), "Warning" (65-75%), "Normal" (>=75%)
    consecutive_absent_streak: int = 0
    primary_absent_subject: Optional[str] = None
    primary_absent_period: Optional[str] = None
    primary_absent_day: Optional[str] = None

class SubjectSummary(BaseModel):
    subject: str
    total_sessions: int
    attended_sessions: int
    absent_sessions: int
    attendance_pct: float
    is_critical: bool = False

class PeriodPattern(BaseModel):
    period: str
    order: int
    total_sessions: int
    absent_sessions: int
    absent_rate_pct: float
    is_peak_bunk_hour: bool = False

class DayPattern(BaseModel):
    day_name: str
    day_index: int
    total_sessions: int
    absent_sessions: int
    absent_rate_pct: float

class PartialDayBunk(BaseModel):
    date: str
    student_id: str
    name: str
    attended_periods: List[str]
    bunked_periods: List[str]
    description: str

class WeeklySummary(BaseModel):
    week_label: str
    start_date: str
    end_date: str
    total_sessions: int
    attended_sessions: int
    absent_sessions: int
    attendance_pct: float

class MonthlySummary(BaseModel):
    month_label: str
    total_sessions: int
    attended_sessions: int
    absent_sessions: int
    attendance_pct: float

class ClassOverview(BaseModel):
    total_students: int
    total_sessions: int
    total_records: int
    overall_attendance_pct: float
    defaulters_count: int
    warning_count: int
    good_standing_count: int
    threshold_pct: float
    date_range_start: str
    date_range_end: str
    subjects_count: int

class FullAnalyticsResponse(BaseModel):
    overview: ClassOverview
    students: List[StudentSummary]
    defaulters: List[StudentSummary]
    subjects: List[SubjectSummary]
    lowest_subjects: List[SubjectSummary]
    period_patterns: List[PeriodPattern]
    day_patterns: List[DayPattern]
    partial_day_bunks: List[PartialDayBunk]
    weekly_reports: List[WeeklySummary]
    monthly_reports: List[MonthlySummary]
    metadata: Dict[str, Any] = {}

class StudentDetailResponse(BaseModel):
    student: StudentSummary
    subject_breakdown: List[SubjectSummary]
    day_breakdown: List[DayPattern]
    period_breakdown: List[PeriodPattern]
    absence_dates: List[Dict[str, Any]]
    behavioral_observations: List[str]
    recommended_actions: List[str]

class GoogleSheetImportRequest(BaseModel):
    sheet_url: str
    sheet_name: Optional[str] = None

class AttendanceRecordItem(BaseModel):
    student_id: Optional[str] = None
    roll_number: int
    name: str
    is_present: bool
    enrollment_no: Optional[str] = None

class AttendanceSubmissionPayload(BaseModel):
    year: str
    division: str
    subject: str
    date: str
    period: Optional[str] = "Period 1"
    time_slot: Optional[str] = None
    teacher_name: Optional[str] = None
    client_session_uuid: Optional[str] = None
    sheets_webhook_url: Optional[str] = None
    records: List[AttendanceRecordItem]

class AuthLoginRequest(BaseModel):
    role: str  # "ADMIN" or "TEACHER"
    username: str
    password: str

class ChangePasswordRequest(BaseModel):
    role: str  # "ADMIN" or "TEACHER"
    username: str
    current_password: str
    new_password: str
