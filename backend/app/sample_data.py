import io
import random
from datetime import datetime, timedelta
import pandas as pd
import openpyxl
from openpyxl.styles import Font, PatternFill, Alignment, Border, Side

def generate_sample_attendance_df() -> pd.DataFrame:
    """Generate realistic attendance dataset with realistic student patterns"""
    random.seed(42)
    
    students = [
        {"id": "1", "en": "25252270526", "name": "ALHAT SANKALPA SANDEEP", "class": "SY AIML-D", "s_cnt": "9850665310", "p_cnt": "9850665310", "type": "stellar"},
        {"id": "2", "en": "25252270357", "name": "AMALE ISHWARI GANESH", "class": "SY AIML-D", "s_cnt": "8888450505", "p_cnt": "8888450505", "type": "regular"},
        {"id": "3", "en": "25252270350", "name": "ATTAR ALFIYA GAFFAR", "class": "SY AIML-D", "s_cnt": "8600818341", "p_cnt": "9067331255", "type": "stellar"},
        {"id": "4", "en": "25252270358", "name": "BANGALE SWAMINI YOGESH", "class": "SY AIML-D", "s_cnt": "7972429374", "p_cnt": "8483844516", "type": "regular"},
        {"id": "5", "en": "25252270534", "name": "BHAGAT SIDDHARTH SANJAY", "class": "SY AIML-D", "s_cnt": "9850792520", "p_cnt": "7741002910", "type": "morning_sleeper"},
        {"id": "6", "en": "25252270444", "name": "ASTHA YOGESH BHALERAO", "class": "SY AIML-D", "s_cnt": "9673365655", "p_cnt": "8888851798", "type": "regular"},
        {"id": "7", "en": "25252270559", "name": "BHARGUDE SIDDHESH NITIN", "class": "SY AIML-D", "s_cnt": "7558793042", "p_cnt": "9552685201", "type": "stellar"},
        {"id": "8", "en": "25252270549", "name": "BHILARE ANUSHKA AJAY", "class": "SY AIML-D", "s_cnt": "8767777366", "p_cnt": "9881679870", "type": "chronic_defaulter"},
        {"id": "9", "en": "25252270391", "name": "BHOSALE SWAYAM BHAGWAT", "class": "SY AIML-D", "s_cnt": "9371716505", "p_cnt": "9371716505", "type": "regular"},
        {"id": "10", "en": "25252270576", "name": "BIRAJDAR KUNAL RAJENDRA", "class": "SY AIML-D", "s_cnt": "9609850534", "p_cnt": "8787640042", "type": "stellar"},
        {"id": "11", "en": "25252270562", "name": "RUPNER RUTVIK RANGNATH", "class": "SY AIML-D", "s_cnt": "9623043346", "p_cnt": "9881047335", "type": "regular"},
        {"id": "12", "en": "25252270439", "name": "BORKAR DHIRAJ SANJAY", "class": "SY AIML-D", "s_cnt": "8010440329", "p_cnt": "9850147335", "type": "regular"},
        {"id": "13", "en": "25252270469", "name": "CHEDE MAYANK MAHADEV", "class": "SY AIML-D", "s_cnt": "8530001089", "p_cnt": "9511155599", "type": "stellar"},
        {"id": "14", "en": "25252270455", "name": "AVDHUT DATTA DESHMUKH", "class": "SY AIML-D", "s_cnt": "8767879066", "p_cnt": "9226188952", "type": "regular"},
        {"id": "15", "en": "25252270633", "name": "DESHPANDE OMKAR SWAPNIL", "class": "SY AIML-D", "s_cnt": "8448533127", "p_cnt": "8830350188", "type": "chronic_defaulter"},
        {"id": "16", "en": "25252270513", "name": "DESHPANDE SARVESH SHANKAR", "class": "SY AIML-D", "s_cnt": "9588497858", "p_cnt": "9011072929", "type": "afternoon_leaver"},
        {"id": "17", "en": "25252270650", "name": "DHADE SHLOK NITIN", "class": "SY AIML-D", "s_cnt": "9022364765", "p_cnt": "9359452558", "type": "friday_bunker"},
        {"id": "18", "en": "25252270651", "name": "GAWALI ADITYA ANIL", "class": "SY AIML-D", "s_cnt": "9822334455", "p_cnt": "9822334455", "type": "regular"},
        {"id": "19", "en": "25252270652", "name": "INAMDAR REHAN SHABBIR", "class": "SY AIML-D", "s_cnt": "9422001122", "p_cnt": "9422001122", "type": "active_streak_absent"},
        {"id": "20", "en": "25252270653", "name": "JADHAV PRIYANKA RAJESH", "class": "SY AIML-D", "s_cnt": "9158002233", "p_cnt": "9158002233", "type": "stellar"}
    ]

    subjects = ["DMS", "DSP", "SML", "DTE"]
    periods = [
        ("8:00 TO 9:00", 8),
        ("9:00 TO 10:00", 9),
        ("10.15 TO 11:15", 10),
        ("11:15 TO 12.15", 11),
        ("1.00 TO 3.00", 13)
    ]

    start_date = datetime(2026, 9, 3)
    school_dates = []
    curr = start_date
    while len(school_dates) < 15:
        if curr.weekday() < 6:  # Monday to Saturday
            school_dates.append(curr)
        curr += timedelta(days=1)

    records = []
    
    for dt_idx, dt in enumerate(school_dates):
        date_str = dt.strftime("%Y-%m-%d")
        day_name = dt.strftime("%A")
        is_friday = (day_name == "Friday")
        is_last_3_days = (dt_idx >= len(school_dates) - 3)

        for p_name, p_order in periods:
            subj_idx = (dt.weekday() + p_order) % len(subjects)
            subj = subjects[subj_idx]

            for s in students:
                st_type = s["type"]
                status = "P"

                if st_type == "stellar":
                    status = "A" if random.random() < 0.04 else "P"
                elif st_type == "regular":
                    status = "A" if random.random() < 0.14 else "P"
                elif st_type == "friday_bunker":
                    if is_friday and p_order >= 11:
                        status = "A" if random.random() < 0.85 else "P"
                    else:
                        status = "A" if random.random() < 0.15 else "P"
                elif st_type == "morning_sleeper":
                    if p_order == 8:
                        status = "A" if random.random() < 0.75 else "P"
                    else:
                        status = "A" if random.random() < 0.15 else "P"
                elif st_type == "afternoon_leaver":
                    if p_order >= 11:
                        status = "A" if random.random() < 0.80 else "P"
                    else:
                        status = "A" if random.random() < 0.10 else "P"
                elif st_type == "chronic_defaulter":
                    status = "A" if random.random() < 0.55 else "P"
                elif st_type == "active_streak_absent":
                    if is_last_3_days:
                        status = "A"
                    else:
                        status = "A" if random.random() < 0.10 else "P"

                records.append({
                    "date": date_str,
                    "student_id": s["id"],
                    "enrollment_no": s["en"],
                    "name": s["name"],
                    "grade_class": s["class"],
                    "student_contact": s["s_cnt"],
                    "parent_contact": s["p_cnt"],
                    "subject": subj,
                    "period": p_name,
                    "period_order": p_order,
                    "status": status
                })

    df = pd.DataFrame(records)
    return df

def generate_college_format_workbook_bytes() -> bytes:
    """Generate the exact College Multi-Row Timetable Workbook matching the user screenshot"""
    wb = openpyxl.Workbook()
    ws = wb.active
    ws.title = "SY AIML-D"

    # Define styles
    header_fill_blue = PatternFill(start_color="00E0E0", end_color="00E0E0", fill_type="solid") # Cyan/Turquoise top bar
    header_fill_peach = PatternFill(start_color="FDE4D0", end_color="FDE4D0", fill_type="solid") # Peach student headers
    header_fill_gray = PatternFill(start_color="E7E6E6", end_color="E7E6E6", fill_type="solid") # Gray slots
    present_fill = PatternFill(start_color="00FF00", end_color="00FF00", fill_type="solid") # Bright green
    absent_fill = PatternFill(start_color="FF0000", end_color="FF0000", fill_type="solid") # Red
    
    font_bold = Font(name="Calibri", size=10, bold=True)
    font_regular = Font(name="Calibri", size=9)
    align_center = Alignment(horizontal="center", vertical="center", wrap_text=True)
    align_left = Alignment(horizontal="left", vertical="center")
    
    thin_border = Border(
        left=Side(style='thin', color='D9D9D9'),
        right=Side(style='thin', color='D9D9D9'),
        top=Side(style='thin', color='D9D9D9'),
        bottom=Side(style='thin', color='D9D9D9')
    )

    # Dates configuration
    day_slots = [
        {
            "date": "03/09/2026",
            "slots": [
                ("8:00 TO 9:00", "SML D1/DMS D2"),
                ("9:00 TO 10:00", "SML D1/DMS D2"),
                ("10.15 TO 11:15", "DTE"),
                ("11:15 TO 12.15", "DTE"),
                ("1.00 TO 3.00", "DTE D1/DSP D2"),
                ("1.00 TO 3.00", "DTE D1/DSP D2")
            ]
        },
        {
            "date": "04/09/2026",
            "slots": [
                ("8:00 TO 9:00", "DMS"),
                ("9:00 TO 10:00", "DSP"),
                ("10.15 TO 11:15", "DMS"),
                ("11:16 TO 12.15", "SML"),
                ("HALF DAY", "")
            ]
        },
        {
            "date": "05/09/2026",
            "slots": [
                ("8:00 TO 9:00", "DMS"),
                ("9:00 TO 10:00", "SML"),
                ("10.15 TO 11:15", "DMS"),
                ("11:15 TO 12.15", "SML"),
                ("HALF DAY", "")
            ]
        }
    ]

    # Row 1 (Cyan header for dates)
    for c in range(1, 7):
        cell = ws.cell(row=1, column=c, value="")
        cell.fill = header_fill_blue

    col_cursor = 7
    for day in day_slots:
        start_col = col_cursor
        end_col = col_cursor + len(day["slots"]) - 1
        
        # Merge date header
        ws.merge_cells(start_row=1, start_column=start_col, end_row=1, end_column=end_col)
        cell = ws.cell(row=1, column=start_col, value=day["date"])
        cell.fill = header_fill_blue
        cell.font = font_bold
        cell.alignment = align_center

        col_cursor = end_col + 1

    # Row 2 (Student headers & Time slots)
    meta_headers = ["Roll No.", "ENROLLMENT NUMBER", "student name", "Student contact", "Parents contact", "Mother's Contact"]
    for idx, h in enumerate(meta_headers, start=1):
        cell = ws.cell(row=2, column=idx, value=h)
        cell.fill = header_fill_peach
        cell.font = font_bold
        cell.alignment = align_center
        cell.border = thin_border

    col_cursor = 7
    for day in day_slots:
        for time_slot, _ in day["slots"]:
            cell = ws.cell(row=2, column=col_cursor, value=time_slot)
            cell.fill = header_fill_gray
            cell.font = font_bold
            cell.alignment = align_center
            cell.border = thin_border
            col_cursor += 1

    # Row 3 (Subjects / Batches)
    ws.cell(row=3, column=1, value="")
    ws.cell(row=3, column=2, value="")
    cell_th = ws.cell(row=3, column=3, value="TH / PR / TUT")
    cell_th.font = font_bold
    cell_th.alignment = align_center
    cell_th.fill = header_fill_peach
    ws.cell(row=3, column=4, value="")
    ws.cell(row=3, column=5, value="")
    ws.cell(row=3, column=6, value="")

    col_cursor = 7
    for day in day_slots:
        for _, subj in day["slots"]:
            cell = ws.cell(row=3, column=col_cursor, value=subj)
            cell.fill = header_fill_gray
            cell.font = font_bold
            cell.alignment = align_center
            cell.border = thin_border
            col_cursor += 1

    # Student rows (from screenshot)
    student_records = [
        ("1", "25252270526", "ALHAT SANKALPA SANDEEP", "9850665310", "9850665310", "7263812282", "all_p"),
        ("2", "25252270357", "AMALE ISHWARI GANESH", "8888450505", "8888450505", "7499746311", "all_p"),
        ("3", "25252270350", "ATTAR ALFIYA GAFFAR", "8600818341", "9067331255", "8766740874", "all_p"),
        ("4", "25252270358", "BANGALE SWAMINI YOGESH", "7972429374", "8483844516", "8483844516", "all_p"),
        ("5", "25252270534", "BHAGAT SIDDHARTH SANJAY", "9850792520", "7741002910", "9325419136", "day1_absent"),
        ("6", "25252270444", "ASTHA YOGESH BHALERAO", "9673365655", "8888851798", "7378699522", "day1_absent"),
        ("7", "25252270559", "BHARGUDE SIDDHESH NITIN", "7558793042", "9552685201", "7350074229", "all_p"),
        ("8", "25252270549", "BHILARE ANUSHKA AJAY", "8767777366", "9881679870", "9623367730", "all_absent"),
        ("9", "25252270391", "BHOSALE SWAYAM BHAGWAT", "9371716505", "9371716505", "8669276505", "all_p"),
        ("10", "25252270576", "BIRAJDAR KUNAL RAJENDRA", "9609850534", "8787640042", "9609850534", "all_p"),
        ("11", "25252270562", "RUPNER RUTVIK RANGNATH", "9623043346", "9881047335", "7447849347", "all_p"),
        ("12", "25252270439", "BORKAR DHIRAJ SANJAY", "8010440329", "9850147335", "9359665572", "all_p"),
        ("13", "25252270469", "CHEDE MAYANK MAHADEV", "8530001089", "9511155599", "8668453494", "all_p"),
        ("14", "25252270455", "AVDHUT DATTA DESHMUKH", "8767879066", "9226188952", "9273882647", "all_p"),
        ("15", "25252270633", "DESHPANDE OMKAR SWAPNIL", "8448533127", "8830350188", "8830350188", "all_absent"),
        ("16", "25252270513", "DESHPANDE SARVESH SHANKAR", "9588497858", "9011072929", "9284521906", "day2_absent"),
        ("17", "25252270650", "DHADE SHLOK NITIN", "9022364765", "9359452558", "9359452558", "day2_absent")
    ]

    for row_idx, s in enumerate(student_records, start=4):
        roll, en, name, s_cnt, p_cnt, m_cnt, pattern = s
        
        ws.cell(row=row_idx, column=1, value=int(roll)).alignment = align_center
        ws.cell(row=row_idx, column=2, value=en).alignment = align_center
        ws.cell(row=row_idx, column=3, value=name).alignment = align_left
        ws.cell(row=row_idx, column=4, value=s_cnt).alignment = align_center
        ws.cell(row=row_idx, column=5, value=p_cnt).alignment = align_center
        ws.cell(row=row_idx, column=6, value=m_cnt).alignment = align_center

        for c in range(1, 7):
            ws.cell(row=row_idx, column=c).border = thin_border
            ws.cell(row=row_idx, column=c).font = font_regular

        # Populate attendance values
        col_cursor = 7
        for d_idx, day in enumerate(day_slots):
            for t_idx, (t_slot, subj) in enumerate(day["slots"]):
                if t_slot == "HALF DAY":
                    val = ""
                    fill = None
                else:
                    if pattern == "all_p":
                        val = 1
                    elif pattern == "all_absent":
                        val = 0
                    elif pattern == "day1_absent":
                        val = 0 if d_idx == 0 else 1
                    elif pattern == "day2_absent":
                        val = 0 if d_idx == 1 else 1
                    else:
                        val = 1
                    fill = present_fill if val == 1 else absent_fill

                cell = ws.cell(row=row_idx, column=col_cursor, value=val)
                cell.alignment = align_center
                cell.font = font_bold
                cell.border = thin_border
                if fill:
                    cell.fill = fill
                col_cursor += 1

    # Set column widths
    ws.column_dimensions['A'].width = 8
    ws.column_dimensions['B'].width = 16
    ws.column_dimensions['C'].width = 28
    ws.column_dimensions['D'].width = 14
    ws.column_dimensions['E'].width = 14
    ws.column_dimensions['F'].width = 14
    for c in range(7, col_cursor):
        col_letter = openpyxl.utils.get_column_letter(c)
        ws.column_dimensions[col_letter].width = 10

    # Also add a second tab (Division SY AIML-A) to test multi-division workbooks!
    ws2 = wb.create_sheet(title="SY AIML-A")
    ws2.cell(row=1, column=1, value="Division SY AIML-A Attendance")

    buffer = io.BytesIO()
    wb.save(buffer)
    buffer.seek(0)
    return buffer.getvalue()

def generate_sample_excel_files():
    """Create sample Excel files in memory and return their bytes"""
    df = generate_sample_attendance_df()
    
    # 1. Detailed Log Excel
    buffer_log = io.BytesIO()
    with pd.ExcelWriter(buffer_log, engine="openpyxl") as writer:
        df_export = df[["date", "student_id", "enrollment_no", "name", "grade_class", "student_contact", "parent_contact", "subject", "period", "status"]].rename(columns={
            "date": "Date",
            "student_id": "Roll No",
            "enrollment_no": "Enrollment Number",
            "name": "Student Name",
            "grade_class": "Class",
            "student_contact": "Student Contact",
            "parent_contact": "Parents Contact",
            "subject": "Subject",
            "period": "Period",
            "status": "Attendance Status"
        })
        df_export.to_excel(writer, sheet_name="Attendance_Log", index=False)
    buffer_log.seek(0)
    log_bytes = buffer_log.getvalue()

    # 2. Matrix Format Excel
    df_subset = df[df["date"] <= "2026-09-06"].copy()
    df_subset["col_header"] = df_subset["date"] + " " + df_subset["period"] + " (" + df_subset["subject"] + ")"
    
    matrix_df = df_subset.pivot(
        index=["student_id", "enrollment_no", "name", "grade_class", "parent_contact"],
        columns="col_header",
        values="status"
    ).reset_index().rename(columns={
        "student_id": "Roll No",
        "enrollment_no": "Enrollment Number",
        "name": "Student Name",
        "grade_class": "Class",
        "parent_contact": "Parents Contact"
    })

    buffer_matrix = io.BytesIO()
    with pd.ExcelWriter(buffer_matrix, engine="openpyxl") as writer:
        matrix_df.to_excel(writer, sheet_name="Timetable_Matrix", index=False)
    buffer_matrix.seek(0)
    matrix_bytes = buffer_matrix.getvalue()

    # 3. Exact College Timetable Workbook
    college_bytes = generate_college_format_workbook_bytes()

    return log_bytes, matrix_bytes, college_bytes
