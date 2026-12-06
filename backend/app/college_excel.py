import os
import openpyxl
from openpyxl.styles import Font, PatternFill, Alignment, Border, Side
from typing import Dict, Any, List

HEADER_FILL_BLUE = PatternFill(start_color="00E0E0", end_color="00E0E0", fill_type="solid") # Cyan top bar
HEADER_FILL_PEACH = PatternFill(start_color="FDE4D0", end_color="FDE4D0", fill_type="solid") # Peach student headers
HEADER_FILL_GRAY = PatternFill(start_color="E7E6E6", end_color="E7E6E6", fill_type="solid") # Gray slots
PRESENT_FILL = PatternFill(start_color="00FF00", end_color="00FF00", fill_type="solid") # Bright green (1)
ABSENT_FILL = PatternFill(start_color="FF0000", end_color="FF0000", fill_type="solid") # Red (0)

FONT_BOLD = Font(name="Calibri", size=10, bold=True)
FONT_REGULAR = Font(name="Calibri", size=9)
ALIGN_CENTER = Alignment(horizontal="center", vertical="center", wrap_text=True)
ALIGN_LEFT = Alignment(horizontal="left", vertical="center")

THIN_BORDER = Border(
    left=Side(style='thin', color='D9D9D9'),
    right=Side(style='thin', color='D9D9D9'),
    top=Side(style='thin', color='D9D9D9'),
    bottom=Side(style='thin', color='D9D9D9')
)

DIVISION_TABS = [
    "FY AIML A", "FY AIML B", "FY AIML C", "FY AIML D", "FY AIML E", "FY AIML F",
    "SY AIML A", "SY AIML B", "SY AIML C", "SY AIML-D", "SY AIML E", "SY AIML-F",
    "TY AIML A", "TY AIML B", "TY AIML C"
]

def get_master_excel_path() -> str:
    base_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    sample_dir = os.path.join(os.path.dirname(base_dir), "sample_data")
    os.makedirs(sample_dir, exist_ok=True)
    return os.path.join(sample_dir, "AIML Attendance Odd sem 2026-27 .xlsx")

def normalize_tab_name(year: str, division: str) -> str:
    y = year.strip().upper()
    d = division.strip().upper()
    if y == "SY" and (d == "D" or d == "F"):
        return f"{y} AIML-{d}"
    return f"{y} AIML {d}"

def init_master_workbook(file_path: str, students_by_tab: Dict[str, List[Dict[str, Any]]]):
    wb = openpyxl.Workbook()
    # Remove default sheet
    default_sheet = wb.active
    
    for tab_name in DIVISION_TABS:
        ws = wb.create_sheet(title=tab_name)
        # Row 1 Cyan header
        for c in range(1, 7):
            cell = ws.cell(row=1, column=c, value="")
            cell.fill = HEADER_FILL_BLUE

        # Row 2 Peach student headers
        meta_headers = ["Roll No.", "ENROLLMENT NUMBER", "student name", "Student contact", "Parents contact", "Mother's Contact."]
        for idx, h in enumerate(meta_headers, start=1):
            cell = ws.cell(row=2, column=idx, value=h)
            cell.fill = HEADER_FILL_PEACH
            cell.font = FONT_BOLD
            cell.alignment = ALIGN_CENTER
            cell.border = THIN_BORDER

        # Row 3
        cell_c3 = ws.cell(row=3, column=3, value="TH / PR / TUT")
        cell_c3.fill = HEADER_FILL_GRAY
        cell_c3.font = FONT_BOLD
        cell_c3.alignment = ALIGN_CENTER

        # Fill student rows (Row 4+)
        students = students_by_tab.get(tab_name, [])
        for s_idx, st in enumerate(students, start=4):
            roll = st.get("roll_number", s_idx - 3)
            enroll = st.get("enrollment_no", "")
            name = st.get("name", "").upper()
            s_cnt = st.get("contact", "")
            p_cnt = st.get("parent_contact", "")
            m_cnt = st.get("mother_contact", "")

            for c_idx, val in enumerate([roll, enroll, name, s_cnt, p_cnt, m_cnt], start=1):
                c = ws.cell(row=s_idx, column=c_idx, value=val)
                c.font = FONT_REGULAR
                c.border = THIN_BORDER
                if c_idx in [1, 2, 4, 5, 6]:
                    c.alignment = ALIGN_CENTER
                else:
                    c.alignment = ALIGN_LEFT

        # Set column widths
        ws.column_dimensions['A'].width = 8
        ws.column_dimensions['B'].width = 18
        ws.column_dimensions['C'].width = 30
        ws.column_dimensions['D'].width = 15
        ws.column_dimensions['E'].width = 15
        ws.column_dimensions['F'].width = 15

    wb.remove(default_sheet)
    wb.save(file_path)

def update_college_master_excel(
    year: str,
    division: str,
    subject: str,
    date_str: str,
    time_slot: str,
    records: List[Dict[str, Any]],
    all_students_for_class: List[Dict[str, Any]]
) -> str:
    """
    Appends a new attendance column in the exact college format (cyan date header, slot, subject, 1s/0s).
    """
    file_path = get_master_excel_path()
    target_tab = normalize_tab_name(year, division)

    if not os.path.exists(file_path):
        students_map = {target_tab: all_students_for_class}
        init_master_workbook(file_path, students_map)

    wb = openpyxl.load_workbook(file_path)
    if target_tab in wb.sheetnames:
        ws = wb[target_tab]
    else:
        ws = wb.create_sheet(title=target_tab)

    # Idempotency check: reuse existing column if (date, time_slot, subject) already exists
    target_col = None
    for c_idx in range(7, ws.max_column + 1):
        c_date = str(ws.cell(row=1, column=c_idx).value or "").strip()
        c_slot = str(ws.cell(row=2, column=c_idx).value or "").strip()
        c_subj = str(ws.cell(row=3, column=c_idx).value or "").strip()
        if c_date == str(date_str).strip() and c_slot == str(time_slot).strip() and c_subj == str(subject).strip():
            target_col = c_idx
            break

    if target_col is None:
        target_col = max(7, ws.max_column + 1)
        if ws.max_column >= 7 and ws.cell(row=2, column=ws.max_column).value is None:
            target_col = ws.max_column

    next_col = target_col

    # Header Row 1: Date
    date_cell = ws.cell(row=1, column=next_col, value=date_str)
    date_cell.fill = HEADER_FILL_BLUE
    date_cell.font = FONT_BOLD
    date_cell.alignment = ALIGN_CENTER

    # Header Row 2: Time slot
    slot_cell = ws.cell(row=2, column=next_col, value=time_slot)
    slot_cell.fill = HEADER_FILL_GRAY
    slot_cell.font = FONT_BOLD
    slot_cell.alignment = ALIGN_CENTER
    slot_cell.border = THIN_BORDER

    # Header Row 3: Subject
    subj_cell = ws.cell(row=3, column=next_col, value=subject)
    subj_cell.fill = HEADER_FILL_GRAY
    subj_cell.font = FONT_BOLD
    subj_cell.alignment = ALIGN_CENTER
    subj_cell.border = THIN_BORDER

    # Build roll to status map
    roll_status_map = {}
    for r in records:
        roll = r.get("roll_number") or r.get("rollNumber") or r.get("student_id")
        try:
            roll_int = int(roll)
            is_p = r.get("is_present") or r.get("isPresent")
            roll_status_map[roll_int] = 1 if is_p else 0
        except Exception:
            pass

    # Populate rows 4 to max_row
    max_row = max(ws.max_row, len(records) + 3, len(all_students_for_class) + 3)
    for row_idx in range(4, max_row + 1):
        roll_val = ws.cell(row=row_idx, column=1).value
        if roll_val is None:
            continue
        try:
            roll_int = int(roll_val)
        except Exception:
            continue

        status_val = roll_status_map.get(roll_int, 0)
        c = ws.cell(row=row_idx, column=next_col, value=status_val)
        c.font = FONT_BOLD
        c.alignment = ALIGN_CENTER
        c.border = THIN_BORDER
        c.fill = PRESENT_FILL if status_val == 1 else ABSENT_FILL

    ws.column_dimensions[openpyxl.utils.get_column_letter(next_col)].width = 12

    wb.save(file_path)
    return file_path
