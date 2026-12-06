import io
import re
from typing import Tuple, Dict, Any, List, Optional
import pandas as pd
import numpy as np
from datetime import datetime

def normalize_status(val: Any) -> str:
    """Normalize attendance status to 'P', 'A', or 'L'"""
    if pd.isna(val):
        return "IGNORE"
    
    s = str(val).strip().upper()
    if s in ["1", "1.0", "P", "PRESENT", "Y", "YES", "TRUE"]:
        return "P"
    elif s in ["0", "0.0", "A", "ABSENT", "N", "NO", "FALSE"]:
        return "A"
    elif s in ["L", "LATE"]:
        return "L"
    elif s in ["E", "EXCUSED", "M", "MEDICAL"]:
        return "P"
    elif s in ["H", "HOLIDAY", "OFF", "-", "NA", "N/A", "", "HALF DAY", "HALF-DAY"]:
        return "IGNORE"
    
    if s.startswith("P"):
        return "P"
    if s.startswith("A"):
        return "A"
    return "IGNORE"

def parse_date_str(val: Any) -> Optional[str]:
    """Parse various date representations to YYYY-MM-DD"""
    if pd.isna(val):
        return None
    
    if isinstance(val, (datetime, pd.Timestamp)):
        return val.strftime("%Y-%m-%d")
    
    s = str(val).strip()
    if not s or s.lower() in ["nan", "none", "nat"]:
        return None

    # Try common formats
    for fmt in [
        "%d/%m/%Y", "%Y-%m-%d", "%d-%m-%Y", "%m/%d/%Y",
        "%Y/%m/%d", "%d.%m.%Y", "%Y-%m-%d %H:%M:%S",
        "%b %d, %Y", "%d %b %Y", "%B %d, %Y"
    ]:
        try:
            dt = datetime.strptime(s, fmt)
            return dt.strftime("%Y-%m-%d")
        except ValueError:
            pass
            
    # Try pandas date parser
    try:
        dt = pd.to_datetime(s, dayfirst=True, errors="coerce")
        if pd.notna(dt):
            return dt.strftime("%Y-%m-%d")
    except Exception:
        pass
        
    # Regex search for DD/MM/YYYY or YYYY-MM-DD
    m = re.search(r"(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})", s)
    if m:
        # Assume DD/MM/YYYY standard in colleges
        return f"{m.group(3)}-{int(m.group(2)):02d}-{int(m.group(1)):02d}"
    m2 = re.search(r"(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})", s)
    if m2:
        return f"{m2.group(1)}-{int(m2.group(2)):02d}-{int(m2.group(3)):02d}"
        
    return None

def parse_period_order(period_str: str) -> int:
    """Extract integer period order (e.g. '8:00 TO 9:00' -> 1, 'Period 3' -> 3)"""
    if not period_str:
        return 1
    s = str(period_str).strip()
    # Check for time range like 8:00 or 08:00
    m_time = re.search(r"(\d{1,2})[:.](\d{2})", s)
    if m_time:
        hr = int(m_time.group(1))
        # Handle afternoon hours 1.00 -> 13:00
        if hr < 7:
            hr += 12
        return hr
        
    m = re.search(r"(\d+)", s)
    if m:
        return int(m.group(1))
    return 1

def try_parse_college_multirow_format(df_raw: pd.DataFrame, source_name: str, sheet_title: str) -> Optional[Tuple[pd.DataFrame, Dict[str, Any]]]:
    """
    Detect and parse College Timetable multi-row header matrix:
    - Row with Dates (e.g. 03/09/2026, 04/09/2026) horizontally merged across lecture slots
    - Row with Time Slots (e.g. 8:00 TO 9:00, 10.15 TO 11:15, 1.00 TO 3.00)
    - Row with Subjects/Batches (e.g. SML D1/DMS D2, DTE, DMS, DSP)
    - Student columns: Roll No, Enrollment Number, Student Name, Contact Numbers
    - Attendance values: 1 (Present) and 0 (Absent)
    """
    if df_raw.shape[0] < 4 or df_raw.shape[1] < 4:
        return None

    # Scan the first 6 rows to locate header rows
    date_row_idx = None
    time_row_idx = None
    subj_row_idx = None
    
    roll_col_idx = None
    enroll_col_idx = None
    name_col_idx = None
    student_contact_col_idx = None
    parent_contact_col_idx = None

    for r_idx in range(min(6, len(df_raw))):
        row_vals = [str(x).strip() for x in df_raw.iloc[r_idx].values]
        
        # Check for dates
        date_count = 0
        for val in row_vals:
            if parse_date_str(val):
                date_count += 1
        if date_count >= 2 and date_row_idx is None:
            date_row_idx = r_idx

        # Check for time slots ('TO', 'AM', 'PM', '8:00', '10.15')
        time_slot_count = 0
        for val in row_vals:
            v_upper = val.upper()
            if " TO " in v_upper or ("AM" in v_upper and ":" in v_upper) or re.search(r"\d{1,2}[:.]\d{2}\s*TO", v_upper):
                time_slot_count += 1
        if time_slot_count >= 2 and time_row_idx is None:
            time_row_idx = r_idx

        # Check for student metadata columns
        for c_idx, val in enumerate(row_vals):
            v_clean = val.lower().replace(".", "").replace("_", " ")
            if "roll" in v_clean and roll_col_idx is None:
                roll_col_idx = c_idx
            elif "enrollment" in v_clean and enroll_col_idx is None:
                enroll_col_idx = c_idx
            elif "student name" in v_clean or (v_clean == "name") and name_col_idx is None:
                name_col_idx = c_idx
            elif "student contact" in v_clean and student_contact_col_idx is None:
                student_contact_col_idx = c_idx
            elif ("parent" in v_clean or "mother" in v_clean) and parent_contact_col_idx is None:
                parent_contact_col_idx = c_idx

    # If we found at least dates row or time row, this is college timetable format
    if date_row_idx is None and time_row_idx is None:
        return None

    # If date_row is found and time_row is found, subject row is often between or right after
    header_indices = [idx for idx in [date_row_idx, time_row_idx] if idx is not None]
    max_header_idx = max(header_indices)
    
    # Check if max_header_idx + 1 is subject row
    possible_subj_row = max_header_idx + 1
    if possible_subj_row < len(df_raw):
        row_str = " ".join([str(x).upper() for x in df_raw.iloc[possible_subj_row].values if pd.notna(x)])
        # Check if row looks like subject codes rather than student records
        if "TH" in row_str or "PR" in row_str or "TUT" in row_str or any(len(str(x).strip()) in [2, 3, 4, 5] for x in df_raw.iloc[possible_subj_row].values if pd.notna(x)):
            subj_row_idx = possible_subj_row
            data_start_row = possible_subj_row + 1
        else:
            data_start_row = max_header_idx + 1
    else:
        data_start_row = max_header_idx + 1

    # Find attendance columns (columns that start where timetable starts)
    # Typically student info columns are on the left (e.g. 0 to 5)
    first_att_col = max([x for x in [roll_col_idx, enroll_col_idx, name_col_idx, student_contact_col_idx, parent_contact_col_idx] if x is not None] or [2]) + 1

    # If roll_col_idx or name_col_idx not found, fall back to default column 0 and 2
    if roll_col_idx is None:
        roll_col_idx = 0
    if name_col_idx is None:
        # Check col 1 or 2
        name_col_idx = 2 if len(df_raw.columns) > 2 else 1

    # Build column header metadata for each attendance column
    # Horizontally forward-fill the date across merged columns!
    col_meta = {}
    current_date = None
    
    for c_idx in range(first_att_col, df_raw.shape[1]):
        # Extract date
        if date_row_idx is not None:
            raw_date_val = df_raw.iloc[date_row_idx, c_idx]
            parsed_d = parse_date_str(raw_date_val)
            if parsed_d:
                current_date = parsed_d
        
        # Extract time / period slot
        period_slot = "Period 1"
        if time_row_idx is not None:
            raw_time_val = df_raw.iloc[time_row_idx, c_idx]
            if pd.notna(raw_time_val) and str(raw_time_val).strip():
                period_slot = str(raw_time_val).strip()

        # Extract subject
        subject_name = "General"
        if subj_row_idx is not None:
            raw_subj_val = df_raw.iloc[subj_row_idx, c_idx]
            if pd.notna(raw_subj_val) and str(raw_subj_val).strip():
                s_clean = str(raw_subj_val).strip()
                if s_clean.upper() not in ["TH", "PR", "TUT", "TH / PR / TUT", "-"]:
                    # Clean subject name (e.g. 'SML D1/DMS D2' -> 'SML')
                    subject_name = s_clean

        if current_date:
            col_meta[c_idx] = {
                "date": current_date,
                "period": period_slot,
                "period_order": parse_period_order(period_slot),
                "subject": subject_name
            }

    if not col_meta:
        return None

    # Parse student rows
    records = []
    class_label = sheet_title if sheet_title and sheet_title != "Sheet1" else "SY AIML-D"

    for r_idx in range(data_start_row, len(df_raw)):
        row = df_raw.iloc[r_idx]
        
        # Roll No
        raw_roll = row.iloc[roll_col_idx] if roll_col_idx < len(row) else ""
        if pd.isna(raw_roll):
            continue
        roll_str = str(raw_roll).strip()
        # End of student list check
        if not roll_str or roll_str.lower() in ["total", "average", "defaulters", "present", "absent", "nan", "none"]:
            continue
        # Remove floating point like '1.0' -> '1'
        if roll_str.endswith(".0"):
            roll_str = roll_str[:-2]

        # Student Name
        raw_name = row.iloc[name_col_idx] if name_col_idx < len(row) else f"Student {roll_str}"
        name_str = str(raw_name).strip() if pd.notna(raw_name) else f"Student {roll_str}"
        if not name_str or name_str.lower() in ["nan", "none", ""]:
            continue

        # Enrollment Number
        enroll_str = ""
        if enroll_col_idx is not None and enroll_col_idx < len(row):
            raw_en = row.iloc[enroll_col_idx]
            if pd.notna(raw_en):
                enroll_str = str(raw_en).strip()
                if enroll_str.endswith(".0"):
                    enroll_str = enroll_str[:-2]

        # Contact numbers
        s_contact = ""
        if student_contact_col_idx is not None and student_contact_col_idx < len(row):
            raw_sc = row.iloc[student_contact_col_idx]
            if pd.notna(raw_sc):
                s_contact = str(raw_sc).strip().replace(".0", "")

        p_contact = ""
        if parent_contact_col_idx is not None and parent_contact_col_idx < len(row):
            raw_pc = row.iloc[parent_contact_col_idx]
            if pd.notna(raw_pc):
                p_contact = str(raw_pc).strip().replace(".0", "")

        # Read attendance for each valid attendance column
        for c_idx, meta in col_meta.items():
            if c_idx >= len(row):
                continue
            raw_status = row.iloc[c_idx]
            norm_st = normalize_status(raw_status)
            if norm_st == "IGNORE":
                continue

            records.append({
                "date": meta["date"],
                "student_id": roll_str,
                "enrollment_no": enroll_str or roll_str,
                "name": name_str,
                "grade_class": class_label,
                "student_contact": s_contact,
                "parent_contact": p_contact,
                "subject": meta["subject"],
                "period": meta["period"],
                "period_order": meta["period_order"],
                "status": norm_st
            })

    if not records:
        return None

    df_res = pd.DataFrame(records)
    metadata = {
        "source": source_name,
        "format_type": "College Timetable Matrix (Multi-Row Header)",
        "sheet_name": class_label,
        "total_records": len(df_res),
        "total_students": df_res["student_id"].nunique(),
        "total_subjects": df_res["subject"].nunique(),
        "total_periods": df_res["period"].nunique(),
        "start_date": df_res["date"].min(),
        "end_date": df_res["date"].max()
    }
    return df_res, metadata

def parse_attendance_file(file_bytes: bytes, filename: str, sheet_name: Optional[str] = None) -> Tuple[pd.DataFrame, Dict[str, Any]]:
    """
    Parse an Excel (.xlsx, .xls) or CSV file containing student attendance.
    Automatically detects format:
    1. College Timetable Matrix (Multi-Row Header: Dates + Time Slots + Subjects + Contacts)
    2. Standard Detailed Log (Date, Roll No, Name, Subject, Period, Status)
    3. Standard Timetable Matrix (Students x Date-Period headers)
    """
    available_sheets = []
    
    if filename.lower().endswith((".xlsx", ".xls")):
        excel_file = pd.ExcelFile(io.BytesIO(file_bytes))
        available_sheets = excel_file.sheet_names
        target_sheet = sheet_name if sheet_name and sheet_name in available_sheets else available_sheets[0]
        
        # Read raw dataframe without headers first to allow multi-row header inspection
        df_raw_noheader = pd.read_excel(excel_file, sheet_name=target_sheet, header=None)
        
        # Try college multi-row format
        college_res = try_parse_college_multirow_format(df_raw_noheader, filename, target_sheet)
        if college_res:
            df_norm, meta = college_res
            meta["available_sheets"] = available_sheets
            return df_norm, meta
            
        # Otherwise read with standard first row header
        df_raw = pd.read_excel(excel_file, sheet_name=target_sheet)
    else:
        # CSV
        try:
            df_raw_noheader = pd.read_csv(io.BytesIO(file_bytes), header=None, encoding="utf-8")
        except UnicodeDecodeError:
            df_raw_noheader = pd.read_csv(io.BytesIO(file_bytes), header=None, encoding="latin1")
            
        college_res = try_parse_college_multirow_format(df_raw_noheader, filename, "Main")
        if college_res:
            df_norm, meta = college_res
            meta["available_sheets"] = []
            return df_norm, meta

        try:
            df_raw = pd.read_csv(io.BytesIO(file_bytes), encoding="utf-8")
        except UnicodeDecodeError:
            df_raw = pd.read_csv(io.BytesIO(file_bytes), encoding="latin1")

    # Clean headers
    df_raw.columns = [str(c).strip() for c in df_raw.columns]
    df_norm, metadata = standardize_dataframe(df_raw, filename)
    metadata["available_sheets"] = available_sheets
    return df_norm, metadata

def standardize_dataframe(df: pd.DataFrame, source_name: str) -> Tuple[pd.DataFrame, Dict[str, Any]]:
    col_map = {}
    lower_cols = {str(c).lower().strip(): c for c in df.columns}
    
    # 1. Roll No / Student ID
    for cand in ["roll no", "roll_no", "rollno", "roll number", "roll no.", "student id", "student_id", "id", "admission no", "adm no"]:
        if cand in lower_cols:
            col_map["student_id"] = lower_cols[cand]
            break

    # 2. Enrollment Number
    for cand in ["enrollment number", "enrollment no", "enrollment_no", "enrollment", "reg no", "registration no"]:
        if cand in lower_cols:
            col_map["enrollment_no"] = lower_cols[cand]
            break
            
    # 3. Student Name
    for cand in ["student name", "name", "student_name", "full name", "student"]:
        if cand in lower_cols:
            col_map["name"] = lower_cols[cand]
            break

    # 4. Contact Numbers
    for cand in ["student contact", "student phone", "mobile no", "contact"]:
        if cand in lower_cols:
            col_map["student_contact"] = lower_cols[cand]
            break
            
    for cand in ["parents contact", "parent contact", "mother's contact", "mothers contact", "parent phone", "guardian contact"]:
        if cand in lower_cols:
            col_map["parent_contact"] = lower_cols[cand]
            break
            
    # 5. Date
    for cand in ["date", "class date", "attendance date", "day"]:
        if cand in lower_cols:
            col_map["date"] = lower_cols[cand]
            break

    # 6. Subject
    for cand in ["subject", "course", "subject name", "subject_name"]:
        if cand in lower_cols:
            col_map["subject"] = lower_cols[cand]
            break

    # 7. Period
    for cand in ["period", "hour", "slot", "lecture", "time", "time slot", "period_name"]:
        if cand in lower_cols:
            col_map["period"] = lower_cols[cand]
            break

    # 8. Class / Grade
    for cand in ["class", "grade", "section", "standard", "branch", "batch", "division", "div"]:
        if cand in lower_cols:
            col_map["grade_class"] = lower_cols[cand]
            break

    # 9. Status
    for cand in ["status", "attendance", "attendance status", "present/absent", "mark"]:
        if cand in lower_cols:
            col_map["status"] = lower_cols[cand]
            break

    is_detailed_log = "status" in col_map and ("student_id" in col_map or "name" in col_map) and "date" in col_map

    records = []

    if is_detailed_log:
        format_type = "Detailed Log"
        for _, row in df.iterrows():
            st = normalize_status(row[col_map["status"]])
            if st == "IGNORE":
                continue
                
            student_id = str(row[col_map["student_id"]]).strip() if "student_id" in col_map else str(row.get(col_map.get("name"), "Unknown")).strip()
            if student_id.endswith(".0"):
                student_id = student_id[:-2]
                
            name = str(row[col_map["name"]]).strip() if "name" in col_map else f"Student {student_id}"
            d_str = parse_date_str(row[col_map["date"]]) or datetime.now().strftime("%Y-%m-%d")
            subj = str(row[col_map["subject"]]).strip() if "subject" in col_map and pd.notna(row[col_map["subject"]]) else "General"
            prd = str(row[col_map["period"]]).strip() if "period" in col_map and pd.notna(row[col_map["period"]]) else "Period 1"
            cls = str(row[col_map["grade_class"]]).strip() if "grade_class" in col_map and pd.notna(row[col_map["grade_class"]]) else "Class A"
            
            en_no = str(row[col_map["enrollment_no"]]).strip() if "enrollment_no" in col_map and pd.notna(row[col_map["enrollment_no"]]) else student_id
            if en_no.endswith(".0"):
                en_no = en_no[:-2]
                
            s_ph = str(row[col_map["student_contact"]]).strip().replace(".0", "") if "student_contact" in col_map and pd.notna(row[col_map["student_contact"]]) else ""
            p_ph = str(row[col_map["parent_contact"]]).strip().replace(".0", "") if "parent_contact" in col_map and pd.notna(row[col_map["parent_contact"]]) else ""

            records.append({
                "date": d_str,
                "student_id": student_id,
                "enrollment_no": en_no,
                "name": name,
                "grade_class": cls,
                "student_contact": s_ph,
                "parent_contact": p_ph,
                "subject": subj,
                "period": prd,
                "period_order": parse_period_order(prd),
                "status": st
            })
    else:
        format_type = "Matrix / Timetable"
        
        id_col = col_map.get("student_id")
        name_col = col_map.get("name")
        cls_col = col_map.get("grade_class")
        enroll_col = col_map.get("enrollment_no")
        s_contact_col = col_map.get("student_contact")
        p_contact_col = col_map.get("parent_contact")
        
        ignored_meta_cols = [c for c in [id_col, name_col, cls_col, enroll_col, s_contact_col, p_contact_col] if c is not None]

        if not id_col and not name_col:
            id_col = df.columns[0]
            name_col = df.columns[1] if len(df.columns) > 1 else id_col
            data_cols = [c for c in df.columns[2:] if c not in ignored_meta_cols]
        else:
            if not id_col:
                id_col = name_col
            if not name_col:
                name_col = id_col
            data_cols = [c for c in df.columns if c not in ignored_meta_cols]

        for _, row in df.iterrows():
            s_id = str(row[id_col]).strip() if pd.notna(row[id_col]) else ""
            if not s_id or s_id.lower() in ["nan", "none", "total", "average"]:
                continue
            if s_id.endswith(".0"):
                s_id = s_id[:-2]
                
            s_name = str(row[name_col]).strip() if name_col and pd.notna(row[name_col]) else f"Student {s_id}"
            s_cls = str(row[cls_col]).strip() if cls_col and pd.notna(row[cls_col]) else "Class A"
            
            en_no = str(row[enroll_col]).strip() if enroll_col and pd.notna(row[enroll_col]) else s_id
            if en_no.endswith(".0"):
                en_no = en_no[:-2]
                
            s_ph = str(row[s_contact_col]).strip().replace(".0", "") if s_contact_col and pd.notna(row[s_contact_col]) else ""
            p_ph = str(row[p_contact_col]).strip().replace(".0", "") if p_contact_col and pd.notna(row[p_contact_col]) else ""

            for col in data_cols:
                raw_val = row[col]
                st = normalize_status(raw_val)
                if st == "IGNORE":
                    continue
                
                col_str = str(col).strip()
                d_str = parse_date_str(col_str) or datetime.now().strftime("%Y-%m-%d")
                
                subj_match = re.search(r"\(([^)]+)\)|\[([^]]+)\]|- ([A-Za-z\s]+)", col_str)
                subj = "General"
                if subj_match:
                    subj = (subj_match.group(1) or subj_match.group(2) or subj_match.group(3)).strip()
                
                prd_match = re.search(r"(Period\s*\d+|Hour\s*\d+|P\d+|Lecture\s*\d+|\d{1,2}[:.]\d{2}\s*TO\s*\d{1,2}[:.]\d{2})", col_str, re.IGNORECASE)
                prd = prd_match.group(1).strip() if prd_match else "Period 1"
                
                records.append({
                    "date": d_str,
                    "student_id": s_id,
                    "enrollment_no": en_no,
                    "name": s_name,
                    "grade_class": s_cls,
                    "student_contact": s_ph,
                    "parent_contact": p_ph,
                    "subject": subj,
                    "period": prd,
                    "period_order": parse_period_order(prd),
                    "status": st
                })

    df_result = pd.DataFrame(records)
    if df_result.empty:
        raise ValueError("No valid attendance records could be extracted from this sheet.")

    metadata = {
        "source": source_name,
        "format_type": format_type,
        "total_records": len(df_result),
        "total_students": df_result["student_id"].nunique(),
        "total_subjects": df_result["subject"].nunique(),
        "total_periods": df_result["period"].nunique(),
        "start_date": df_result["date"].min(),
        "end_date": df_result["date"].max()
    }
    
    return df_result, metadata
