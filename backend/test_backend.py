import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "app"))

from app.parser import parse_attendance_file
from app.analytics import compute_analytics, get_student_detail
from app.pdf_generator import generate_student_pdf, generate_batch_defaulters_zip

def test_system():
    base_dir = os.path.dirname(os.path.dirname(__file__))
    log_path = os.path.join(base_dir, "sample_data", "sample_attendance_detailed_log.xlsx")
    matrix_path = os.path.join(base_dir, "sample_data", "sample_attendance_matrix.xlsx")
    college_path = os.path.join(base_dir, "sample_data", "sample_college_format.xlsx")
    
    print("Testing Detailed Log Parser...")
    with open(log_path, "rb") as f:
        df_log, meta_log = parse_attendance_file(f.read(), "sample_log.xlsx")
    assert len(df_log) > 0, "Log parsing returned 0 rows"
    print(f"Log parser OK! Rows: {len(df_log)}, Students: {meta_log['total_students']}, Format: {meta_log['format_type']}")
    
    print("\nTesting Matrix Parser...")
    with open(matrix_path, "rb") as f:
        df_matrix, meta_matrix = parse_attendance_file(f.read(), "sample_matrix.xlsx")
    assert len(df_matrix) > 0, "Matrix parsing returned 0 rows"
    print(f"Matrix parser OK! Rows: {len(df_matrix)}, Students: {meta_matrix['total_students']}, Format: {meta_matrix['format_type']}")

    print("\nTesting College Multi-Row Timetable Format (User's Format)...")
    with open(college_path, "rb") as f:
        df_college, meta_college = parse_attendance_file(f.read(), "sample_college_format.xlsx", sheet_name="SY AIML-D")
    assert len(df_college) > 0, "College format parsing returned 0 rows"
    print(f"College parser OK! Rows: {len(df_college)}, Students: {meta_college['total_students']}, Format: {meta_college['format_type']}")
    print(f"Dates captured: {meta_college['start_date']} to {meta_college['end_date']}")
    print(f"Subjects captured: {df_college['subject'].unique().tolist()}")
    print(f"Time slots captured: {df_college['period'].unique().tolist()}")
    
    # Verify student contact & enrollment
    first_row = df_college.iloc[0]
    print(f"Sample Student: Roll #{first_row['student_id']}, Enroll #{first_row['enrollment_no']}, Name: {first_row['name']}, Parent Contact: {first_row['parent_contact']}")
    assert first_row['enrollment_no'] != "", "Enrollment number not captured"
    assert first_row['parent_contact'] != "", "Parent contact not captured"

    print("\nTesting Analytics Engine on College Format...")
    analytics = compute_analytics(df_college, threshold_pct=75.0)
    print(f"Total Students: {analytics.overview.total_students}")
    print(f"Overall Attendance: {analytics.overview.overall_attendance_pct}%")
    print(f"Defaulters Count (<75%): {analytics.overview.defaulters_count}")
    print(f"Subjects: {[s.subject for s in analytics.subjects]}")
    print(f"Peak Bunk Periods: {[p.period for p in analytics.period_patterns if p.is_peak_bunk_hour]}")

    print("\nTesting Parent PDF with College Data...")
    defaulter = analytics.defaulters[0]
    detail = get_student_detail(df_college, defaulter.student_id, threshold_pct=75.0)
    print(f"Defaulter: {detail.student.name} ({detail.student.attendance_pct}%) - Parent Phone: {detail.student.parent_contact}")
    pdf_bytes = generate_student_pdf(detail, institution_name="Government Polytechnic & Engineering College")
    assert len(pdf_bytes) > 1000, "PDF size too small"
    print(f"College Student PDF generated successfully! Size: {len(pdf_bytes)} bytes")

    print("\nALL BACKEND TESTS PASSED CLEANLY FOR ALL FORMATS!")

if __name__ == "__main__":
    test_system()
