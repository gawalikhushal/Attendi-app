import os

initial_data_path = r"d:\Projects\Attendi -Student Attendance Analysis system\Attendi APP\app\src\main\java\com\attendi\app\data\db\InitialData.kt"
teachers_txt_path = r"d:\Projects\Attendi -Student Attendance Analysis system\Attendi APP\kotlin_teachers.txt"

with open(initial_data_path, "r", encoding="utf-8") as f:
    content = f.read()

with open(teachers_txt_path, "r", encoding="utf-8") as f:
    teachers_code = f.read()

# Find start of sampleStudents and start of sampleSubjects
start_idx = content.find("    val sampleStudents = listOf(")
end_idx = content.find("    val sampleSubjects = listOf(")

if start_idx == -1 or end_idx == -1:
    print("Error: Could not locate markers!")
    exit(1)

new_middle = "    val sampleStudents = emptyList<Student>()\n\n" + teachers_code + "\n"

updated_content = content[:start_idx] + new_middle + content[end_idx:]

with open(initial_data_path, "w", encoding="utf-8") as f:
    f.write(updated_content)

print("Updated InitialData.kt successfully!")
