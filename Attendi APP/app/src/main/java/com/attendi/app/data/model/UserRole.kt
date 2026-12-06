package com.attendi.app.data.model

enum class UserRole(
    val title: String,
    val badge: String,
    val description: String
) {
    ADMIN(
        title = "Administrator",
        badge = "ADMIN",
        description = "Full master access to all years, divisions, subjects, students, and analytics."
    ),
    CLASS_TEACHER(
        title = "Class Teacher",
        badge = "CLASS TEACHER",
        description = "Manage students in class, 1-click WhatsApp alerts to parents, and view disciplinary records."
    ),
    HOD(
        title = "Head of Department (HoD)",
        badge = "HOD",
        description = "Manage division subjects, view departmental misbehavior logs, and review class analytics."
    ),
    SUBJECT_TEACHER(
        title = "Subject Teacher",
        badge = "SUBJECT TEACHER",
        description = "Take lecture attendance with time slots, record misbehavior incidents, and issue warnings."
    ),
    GFM_PRINCIPAL(
        title = "GFM Coordinator & Principal",
        badge = "GFM / PRINCIPAL",
        description = "Full executive analytics: lecture-wise absent students, today's counts, bunking patterns & reports."
    );

    val displayName: String
        get() = title

    val canManageStudents: Boolean
        get() = this == ADMIN || this == CLASS_TEACHER

    val canManageSubjects: Boolean
        get() = this == ADMIN || this == HOD

    val canTakeAttendance: Boolean
        get() = this == ADMIN || this == SUBJECT_TEACHER || this == CLASS_TEACHER

    val canReportMisbehavior: Boolean
        get() = this == ADMIN || this == SUBJECT_TEACHER || this == CLASS_TEACHER

    val canViewMisbehavior: Boolean
        get() = true // All roles can see students who misbehave per requirements

    val canViewAnalytics: Boolean
        get() = this == ADMIN || this == GFM_PRINCIPAL || this == HOD || this == CLASS_TEACHER

    val canViewFullAnalysis: Boolean
        get() = canViewAnalytics

    val canShareParentAlerts: Boolean
        get() = this == ADMIN || this == CLASS_TEACHER

    val canShareToWhatsAppGroup: Boolean
        get() = this == ADMIN || this == CLASS_TEACHER

    val canShareToWhatsAppIndividual: Boolean
        get() = this == ADMIN || this == CLASS_TEACHER

    val canGenerateStudentPdf: Boolean
        get() = this == ADMIN || this == CLASS_TEACHER || this == GFM_PRINCIPAL
}
