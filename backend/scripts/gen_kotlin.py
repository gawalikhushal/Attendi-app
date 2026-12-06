import sys
import os
backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, backend_dir)

from app.central_db import get_all_sync_bundle
bundle = get_all_sync_bundle()

with open("kotlin_teachers.txt", "w", encoding="utf-8") as f:
    f.write("    val sampleTeachers = listOf(\n")
    for t in bundle["teachers"]:
        assigned_year = f'"{t["assigned_class_year"]}"' if t["is_class_teacher"] else "null"
        assigned_div = f'"{t["assigned_class_division"]}"' if t["is_class_teacher"] else "null"
        sub_raw = t["assigned_subjects_raw"].replace('"', '\\"')
        name = t["name"].replace('"', '\\"')
        f.write("        Teacher(\n")
        f.write(f'            name = "{name}",\n')
        f.write(f'            email = "{t["email"]}",\n')
        f.write('            password = "teacher123",\n')
        f.write(f'            phone = "{t["phone"]}",\n')
        f.write('            isAccessGranted = true,\n')
        f.write(f'            isClassTeacher = {"true" if t["is_class_teacher"] else "false"},\n')
        f.write(f'            assignedClassYear = {assigned_year},\n')
        f.write(f'            assignedClassDivision = {assigned_div},\n')
        f.write(f'            assignedSubjectsRaw = "{sub_raw}"\n')
        f.write("        ),\n")
    f.write("    )\n")

print("Generated kotlin_teachers.txt successfully")
