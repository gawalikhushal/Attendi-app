import sys
import os
backend_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, backend_dir)

from app.central_db import get_all_sync_bundle

bundle = get_all_sync_bundle()
print("Status:", bundle["status"])
print("Versions:", bundle["versions"])
print("Total Teachers:", len(bundle["teachers"]))
for t in bundle["teachers"]:
    print(f"[{t['id']}] {t['name']} | ID:{t['faculty_id']} | Email:{t['email']} | ClassTeacher:{t['is_class_teacher']} ({t['assigned_class_year']} {t['assigned_class_division']}) | Subs:{t['assigned_subjects_raw']}")

print("\nTotal Students:", len(bundle["students"]))
classes = {}
for s in bundle["students"]:
    k = f"{s['year']} {s['division']}"
    classes[k] = classes.get(k, 0) + 1

for k, v in sorted(classes.items()):
    print(f"Class {k}: {v} students")

# Check sample student contacts
sample_s = bundle["students"][0]
print("\nSample Student:", sample_s["name"], "Roll:", sample_s["roll_number"], "ZPRN:", sample_s["enrollment_no"])
print("Contacts -> Student:", sample_s["contact"], "| Father:", sample_s["parent_contact"], "| Mother:", sample_s["mother_contact"])
