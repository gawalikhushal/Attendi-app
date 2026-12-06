package com.attendi.app.data.db

import com.attendi.app.data.model.ClassSubject
import com.attendi.app.data.model.MisbehaviorIncident
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher

/**
 * Clean production initial state.
 * All official students (980), faculty (26), attendance sessions, and warnings
 * hydrate automatically from the central database on app startup / sync.
 * No hardcoded credentials, passwords, or dummy data are bundled in the APK.
 */
object InitialData {
    val sampleStudents = emptyList<Student>()
    val sampleTeachers = emptyList<Teacher>()
    val sampleSubjects = emptyList<ClassSubject>()
    val sampleMisbehaviors = emptyList<MisbehaviorIncident>()
}
