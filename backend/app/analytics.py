from typing import Dict, Any, List, Optional
import pandas as pd
import numpy as np
from datetime import datetime
from app.models import (
    StudentSummary, SubjectSummary, PeriodPattern, DayPattern,
    PartialDayBunk, WeeklySummary, MonthlySummary, ClassOverview,
    FullAnalyticsResponse, StudentDetailResponse
)

def compute_analytics(df: pd.DataFrame, threshold_pct: float = 75.0) -> FullAnalyticsResponse:
    """Compute comprehensive attendance analytics from standardized DataFrame"""
    if df.empty:
        raise ValueError("DataFrame is empty")
        
    df = df.copy()
    df["is_present"] = df["status"].isin(["P", "L"]).astype(int)
    df["is_absent"] = (df["status"] == "A").astype(int)
    df["is_late"] = (df["status"] == "L").astype(int)
    
    # Ensure date parsing
    df["dt"] = pd.to_datetime(df["date"], errors="coerce")
    df["day_name"] = df["dt"].dt.day_name()
    df["day_index"] = df["dt"].dt.dayofweek  # 0=Monday, 6=Sunday
    df["week_num"] = df["dt"].dt.isocalendar().week
    df["year"] = df["dt"].dt.year
    df["month_name"] = df["dt"].dt.strftime("%B %Y")
    df["month_key"] = df["dt"].dt.strftime("%Y-%m")

    # ------------------ 1. Student Summaries ------------------
    students_list: List[StudentSummary] = []
    
    # Calculate consecutive absence streak for each student
    student_streaks = {}
    for s_id, s_df in df.groupby("student_id"):
        day_agg = s_df.groupby("date").agg(
            total=("status", "count"),
            absents=("is_absent", "sum")
        ).reset_index().sort_values("date")
        
        streak = 0
        for _, d_row in day_agg.iloc[::-1].iterrows():
            if d_row["absents"] > 0:
                streak += 1
            else:
                break
        student_streaks[s_id] = streak

    # Group by student
    student_groups = df.groupby(["student_id", "name", "grade_class"])
    for (s_id, s_name, s_cls), s_df in student_groups:
        tot = len(s_df)
        att = int(s_df["is_present"].sum())
        ab = int(s_df["is_absent"].sum())
        lt = int(s_df["is_late"].sum())
        pct = round((att / tot * 100.0) if tot > 0 else 0.0, 1)
        
        # Risk level
        if pct < 65.0:
            risk = "Critical"
        elif pct < threshold_pct:
            risk = "Warning"
        else:
            risk = "Normal"
            
        # Top absent subject for this student
        ab_df = s_df[s_df["is_absent"] == 1]
        top_subj = ab_df["subject"].value_counts().index[0] if not ab_df.empty else None
        top_period = ab_df["period"].value_counts().index[0] if not ab_df.empty else None
        top_day = ab_df["day_name"].value_counts().index[0] if not ab_df.empty else None
        
        en_no = str(s_df["enrollment_no"].iloc[0]) if "enrollment_no" in s_df.columns and pd.notna(s_df["enrollment_no"].iloc[0]) else str(s_id)
        s_cnt = str(s_df["student_contact"].iloc[0]) if "student_contact" in s_df.columns and pd.notna(s_df["student_contact"].iloc[0]) and str(s_df["student_contact"].iloc[0]).strip() else None
        p_cnt = str(s_df["parent_contact"].iloc[0]) if "parent_contact" in s_df.columns and pd.notna(s_df["parent_contact"].iloc[0]) and str(s_df["parent_contact"].iloc[0]).strip() else None

        students_list.append(StudentSummary(
            student_id=str(s_id),
            enrollment_no=en_no,
            name=str(s_name),
            grade_class=str(s_cls),
            student_contact=s_cnt,
            parent_contact=p_cnt,
            total_sessions=tot,
            attended_sessions=att,
            absent_sessions=ab,
            late_sessions=lt,
            attendance_pct=pct,
            risk_level=risk,
            consecutive_absent_streak=student_streaks.get(s_id, 0),
            primary_absent_subject=top_subj,
            primary_absent_period=top_period,
            primary_absent_day=top_day
        ))

    # Sort students by attendance_pct ascending (worst first)
    students_list.sort(key=lambda s: (s.attendance_pct, -s.absent_sessions))
    defaulters = [s for s in students_list if s.attendance_pct < threshold_pct]

    # ------------------ 2. Class Overview ------------------
    total_records = len(df)
    total_students = len(students_list)
    total_sessions = df[["date", "period", "subject"]].drop_duplicates().shape[0] if total_records > 0 else 0
    overall_att = int(df["is_present"].sum())
    overall_pct = round((overall_att / total_records * 100.0) if total_records > 0 else 0.0, 1)
    
    crit_count = sum(1 for s in students_list if s.risk_level == "Critical")
    warn_count = sum(1 for s in students_list if s.risk_level == "Warning")
    norm_count = sum(1 for s in students_list if s.risk_level == "Normal")
    
    start_d = str(df["date"].min())
    end_d = str(df["date"].max())
    
    overview = ClassOverview(
        total_students=total_students,
        total_sessions=total_sessions,
        total_records=total_records,
        overall_attendance_pct=overall_pct,
        defaulters_count=len(defaulters),
        warning_count=warn_count,
        good_standing_count=norm_count,
        threshold_pct=threshold_pct,
        date_range_start=start_d,
        date_range_end=end_d,
        subjects_count=df["subject"].nunique()
    )

    # ------------------ 3. Subject Summaries ------------------
    subjects_list: List[SubjectSummary] = []
    for subj, s_df in df.groupby("subject"):
        tot = len(s_df)
        att = int(s_df["is_present"].sum())
        ab = int(s_df["is_absent"].sum())
        pct = round((att / tot * 100.0) if tot > 0 else 0.0, 1)
        subjects_list.append(SubjectSummary(
            subject=str(subj),
            total_sessions=tot,
            attended_sessions=att,
            absent_sessions=ab,
            attendance_pct=pct,
            is_critical=pct < threshold_pct
        ))
    subjects_list.sort(key=lambda s: s.attendance_pct)
    lowest_subjects = [s for s in subjects_list if s.is_critical or s.attendance_pct < 75.0]

    # ------------------ 4. Period Patterns (Leaving Hours) ------------------
    period_patterns: List[PeriodPattern] = []
    period_order_map = df.groupby("period")["period_order"].min().to_dict()
    
    for prd, p_df in df.groupby("period"):
        tot = len(p_df)
        ab = int(p_df["is_absent"].sum())
        rate = round((ab / tot * 100.0) if tot > 0 else 0.0, 1)
        period_patterns.append(PeriodPattern(
            period=str(prd),
            order=int(period_order_map.get(prd, 1)),
            total_sessions=tot,
            absent_sessions=ab,
            absent_rate_pct=rate
        ))
    period_patterns.sort(key=lambda p: p.order)
    if period_patterns:
        max_absent_rate = max(p.absent_rate_pct for p in period_patterns)
        for p in period_patterns:
            if p.absent_rate_pct >= max_absent_rate * 0.85 and p.absent_rate_pct > 15.0:
                p.is_peak_bunk_hour = True

    # ------------------ 5. Day of Week Patterns ------------------
    day_patterns: List[DayPattern] = []
    day_order = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"]
    for day_idx, d_name in enumerate(day_order):
        d_df = df[df["day_name"] == d_name]
        if d_df.empty:
            continue
        tot = len(d_df)
        ab = int(d_df["is_absent"].sum())
        rate = round((ab / tot * 100.0) if tot > 0 else 0.0, 1)
        day_patterns.append(DayPattern(
            day_name=d_name,
            day_index=day_idx,
            total_sessions=tot,
            absent_sessions=ab,
            absent_rate_pct=rate
        ))

    # ------------------ 6. Partial Day Bunking ------------------
    partial_bunks: List[PartialDayBunk] = []
    if df["period"].nunique() > 1:
        for (s_id, d_str), sd_df in df.groupby(["student_id", "date"]):
            sd_df = sd_df.sort_values("period_order")
            present_prds = sd_df[sd_df["is_present"] == 1]["period"].tolist()
            absent_prds = sd_df[sd_df["is_absent"] == 1]["period"].tolist()
            
            if present_prds and absent_prds:
                first_present_order = sd_df[sd_df["is_present"] == 1]["period_order"].min()
                last_absent_order = sd_df[sd_df["is_absent"] == 1]["period_order"].max()
                
                s_name = sd_df["name"].iloc[0]
                if last_absent_order > first_present_order:
                    desc = f"Left early: Attended {', '.join(present_prds[:2])} but missed {', '.join(absent_prds)}"
                else:
                    desc = f"Arrived late: Missed {', '.join(absent_prds)} but attended {', '.join(present_prds[:2])}"
                    
                partial_bunks.append(PartialDayBunk(
                    date=str(d_str),
                    student_id=str(s_id),
                    name=str(s_name),
                    attended_periods=present_prds,
                    bunked_periods=absent_prds,
                    description=desc
                ))
    partial_bunks.sort(key=lambda b: b.date, reverse=True)
    partial_bunks = partial_bunks[:50]

    # ------------------ 7. Weekly Reports ------------------
    weekly_reports: List[WeeklySummary] = []
    df["week_period"] = df["dt"].dt.to_period("W")
    for wp, w_df in df.groupby("week_period"):
        tot = len(w_df)
        att = int(w_df["is_present"].sum())
        ab = int(w_df["is_absent"].sum())
        pct = round((att / tot * 100.0) if tot > 0 else 0.0, 1)
        st = str(w_df["date"].min())
        ed = str(w_df["date"].max())
        label = f"Week {w_df['week_num'].iloc[0]} ({st} to {ed})"
        weekly_reports.append(WeeklySummary(
            week_label=label,
            start_date=st,
            end_date=ed,
            total_sessions=tot,
            attended_sessions=att,
            absent_sessions=ab,
            attendance_pct=pct
        ))
    weekly_reports.sort(key=lambda w: w.start_date)

    # ------------------ 8. Monthly Reports ------------------
    monthly_reports: List[MonthlySummary] = []
    for m_key, m_df in df.groupby("month_key"):
        tot = len(m_df)
        att = int(m_df["is_present"].sum())
        ab = int(m_df["is_absent"].sum())
        pct = round((att / tot * 100.0) if tot > 0 else 0.0, 1)
        m_label = m_df["month_name"].iloc[0]
        monthly_reports.append(MonthlySummary(
            month_label=m_label,
            total_sessions=tot,
            attended_sessions=att,
            absent_sessions=ab,
            attendance_pct=pct
        ))
    monthly_reports.sort(key=lambda m: m.month_label)

    return FullAnalyticsResponse(
        overview=overview,
        students=students_list,
        defaulters=defaulters,
        subjects=subjects_list,
        lowest_subjects=lowest_subjects,
        period_patterns=period_patterns,
        day_patterns=day_patterns,
        partial_day_bunks=partial_bunks,
        weekly_reports=weekly_reports,
        monthly_reports=monthly_reports,
        metadata={
            "generated_at": datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        }
    )

def get_student_detail(df: pd.DataFrame, student_id: str, threshold_pct: float = 75.0) -> StudentDetailResponse:
    """Extract in-depth single student analytics, observations, and recommendations"""
    s_df = df[df["student_id"] == str(student_id)].copy()
    if s_df.empty:
        raise ValueError(f"Student ID {student_id} not found")
        
    s_df["is_present"] = s_df["status"].isin(["P", "L"]).astype(int)
    s_df["is_absent"] = (s_df["status"] == "A").astype(int)
    s_df["is_late"] = (s_df["status"] == "L").astype(int)
    s_df["dt"] = pd.to_datetime(s_df["date"], errors="coerce")
    s_df["day_name"] = s_df["dt"].dt.day_name()
    s_df["day_index"] = s_df["dt"].dt.dayofweek

    tot = len(s_df)
    att = int(s_df["is_present"].sum())
    ab = int(s_df["is_absent"].sum())
    lt = int(s_df["is_late"].sum())
    pct = round((att / tot * 100.0) if tot > 0 else 0.0, 1)
    
    if pct < 65.0:
        risk = "Critical"
    elif pct < threshold_pct:
        risk = "Warning"
    else:
        risk = "Normal"

    # Consecutive absence streak
    day_agg = s_df.groupby("date").agg(
        total=("status", "count"),
        absents=("is_absent", "sum")
    ).reset_index().sort_values("date")
    streak = 0
    for _, d_row in day_agg.iloc[::-1].iterrows():
        if d_row["absents"] > 0:
            streak += 1
        else:
            break

    ab_df = s_df[s_df["is_absent"] == 1]
    top_subj = ab_df["subject"].value_counts().index[0] if not ab_df.empty else None
    top_period = ab_df["period"].value_counts().index[0] if not ab_df.empty else None
    top_day = ab_df["day_name"].value_counts().index[0] if not ab_df.empty else None

    en_no = str(s_df["enrollment_no"].iloc[0]) if "enrollment_no" in s_df.columns and pd.notna(s_df["enrollment_no"].iloc[0]) else str(student_id)
    s_cnt = str(s_df["student_contact"].iloc[0]) if "student_contact" in s_df.columns and pd.notna(s_df["student_contact"].iloc[0]) and str(s_df["student_contact"].iloc[0]).strip() else None
    p_cnt = str(s_df["parent_contact"].iloc[0]) if "parent_contact" in s_df.columns and pd.notna(s_df["parent_contact"].iloc[0]) and str(s_df["parent_contact"].iloc[0]).strip() else None

    student_summary = StudentSummary(
        student_id=str(student_id),
        enrollment_no=en_no,
        name=str(s_df["name"].iloc[0]),
        grade_class=str(s_df["grade_class"].iloc[0]),
        student_contact=s_cnt,
        parent_contact=p_cnt,
        total_sessions=tot,
        attended_sessions=att,
        absent_sessions=ab,
        late_sessions=lt,
        attendance_pct=pct,
        risk_level=risk,
        consecutive_absent_streak=streak,
        primary_absent_subject=top_subj,
        primary_absent_period=top_period,
        primary_absent_day=top_day
    )

    # Subject breakdown
    subj_list = []
    for s_name, sub_df in s_df.groupby("subject"):
        s_tot = len(sub_df)
        s_att = int(sub_df["is_present"].sum())
        s_ab = int(sub_df["is_absent"].sum())
        s_pct = round((s_att / s_tot * 100.0) if s_tot > 0 else 0.0, 1)
        subj_list.append(SubjectSummary(
            subject=str(s_name),
            total_sessions=s_tot,
            attended_sessions=s_att,
            absent_sessions=s_ab,
            attendance_pct=s_pct,
            is_critical=s_pct < threshold_pct
        ))
    subj_list.sort(key=lambda s: s.attendance_pct)

    # Day breakdown
    day_list = []
    day_order = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"]
    for d_idx, d_name in enumerate(day_order):
        d_sub = s_df[s_df["day_name"] == d_name]
        if d_sub.empty:
            continue
        d_tot = len(d_sub)
        d_ab = int(d_sub["is_absent"].sum())
        d_rate = round((d_ab / d_tot * 100.0) if d_tot > 0 else 0.0, 1)
        day_list.append(DayPattern(
            day_name=d_name,
            day_index=d_idx,
            total_sessions=d_tot,
            absent_sessions=d_ab,
            absent_rate_pct=d_rate
        ))

    # Period breakdown
    prd_list = []
    for p_name, p_sub in s_df.groupby("period"):
        p_tot = len(p_sub)
        p_ab = int(p_sub["is_absent"].sum())
        p_rate = round((p_ab / p_tot * 100.0) if p_tot > 0 else 0.0, 1)
        prd_list.append(PeriodPattern(
            period=str(p_name),
            order=int(p_sub["period_order"].iloc[0]),
            total_sessions=p_tot,
            absent_sessions=p_ab,
            absent_rate_pct=p_rate
        ))
    prd_list.sort(key=lambda p: p.order)

    # Absence dates
    absence_records = []
    for _, row in ab_df.sort_values("date", ascending=False).iterrows():
        absence_records.append({
            "date": str(row["date"]),
            "day": str(row["day_name"]),
            "subject": str(row["subject"]),
            "period": str(row["period"])
        })

    # Behavioral Observations
    observations = []
    if pct < threshold_pct:
        deficit_classes = int(np.ceil((threshold_pct * tot / 100.0) - att))
        observations.append(f"Attendance is below required {threshold_pct}%. Student needs to attend at least {max(1, deficit_classes)} upcoming consecutive sessions to reach compliance.")
    
    if streak >= 3:
        observations.append(f"Student has an active consecutive absence streak of {streak} class days.")
    
    if top_day and not ab_df.empty:
        day_abs_count = sum(ab_df["day_name"] == top_day)
        day_pct = round(day_abs_count / ab * 100.0, 0)
        if day_pct >= 40:
            observations.append(f"Disproportionate absences on {top_day}s ({int(day_pct)}% of total missed classes).")
            
    if top_period and not ab_df.empty:
        prd_abs_count = sum(ab_df["period"] == top_period)
        prd_pct = round(prd_abs_count / ab * 100.0, 0)
        if prd_pct >= 35:
            observations.append(f"Frequent absences during {top_period} ({int(prd_pct)}% of missed sessions).")

    if top_subj and not ab_df.empty:
        subj_abs_count = sum(ab_df["subject"] == top_subj)
        subj_pct = round(subj_abs_count / ab * 100.0, 0)
        if subj_pct >= 40:
            observations.append(f"Significant absence concentration in '{top_subj}' ({int(subj_pct)}% of absences).")

    if not observations:
        observations.append("Good attendance consistency across all subjects and class schedules.")

    # Recommended Actions
    actions = []
    if risk == "Critical":
        actions.append("Issue immediate official parent summons and attendance warning notice.")
        actions.append("Schedule one-on-one academic counseling to assess underlying challenges.")
        actions.append("Require verified medical or administrative justification for past absences.")
    elif risk == "Warning":
        actions.append("Send weekly attendance reminder notice to parents via official email/SMS.")
        actions.append("Monitor next 10 consecutive lectures for unexcused skips.")
        actions.append("Have class teacher interview student regarding timetable clashes or commute issues.")
    else:
        actions.append("Continue standard attendance monitoring.")
        actions.append("Commend student for maintaining healthy attendance standing.")

    return StudentDetailResponse(
        student=student_summary,
        subject_breakdown=subj_list,
        day_breakdown=day_list,
        period_breakdown=prd_list,
        absence_dates=absence_records,
        behavioral_observations=observations,
        recommended_actions=actions
    )
