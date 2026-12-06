import os
import sys

# Add backend to path
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "app"))

from app.sample_data import generate_sample_excel_files

def main():
    out_dir = os.path.join(os.path.dirname(os.path.dirname(__file__)), "sample_data")
    os.makedirs(out_dir, exist_ok=True)
    
    log_bytes, matrix_bytes, college_bytes = generate_sample_excel_files()
    
    log_path = os.path.join(out_dir, "sample_attendance_detailed_log.xlsx")
    with open(log_path, "wb") as f:
        f.write(log_bytes)
        
    matrix_path = os.path.join(out_dir, "sample_attendance_matrix.xlsx")
    with open(matrix_path, "wb") as f:
        f.write(matrix_bytes)

    college_path = os.path.join(out_dir, "sample_college_format.xlsx")
    with open(college_path, "wb") as f:
        f.write(college_bytes)
        
    print(f"Sample files generated:\n1. {log_path}\n2. {matrix_path}\n3. {college_path}")

if __name__ == "__main__":
    main()
