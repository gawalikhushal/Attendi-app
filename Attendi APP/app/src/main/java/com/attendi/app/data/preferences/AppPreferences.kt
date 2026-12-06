package com.attendi.app.data.preferences

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("attendi_cloud_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_SHEETS_URL = "sheets_url"
        private const val KEY_MASTER_SPREADSHEET_URL = "master_spreadsheet_url"
        private const val KEY_AUTO_SYNC = "auto_sync"
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8000"

        // Auth Session Keys (Zero hardcoded credentials)
        private const val KEY_USER_TYPE = "user_type" // "NONE", "ADMIN", "TEACHER"
        private const val KEY_TEACHER_ID = "teacher_id"
        private const val KEY_TEACHER_REMOTE_ID = "teacher_remote_id"
        private const val KEY_TEACHER_EMAIL = "teacher_email"
        private const val KEY_ADMIN_USERNAME = "admin_username"

        // Sync Version Keys
        private const val KEY_VER_STUDENTS = "ver_students"
        private const val KEY_VER_TEACHERS = "ver_teachers"
        private const val KEY_VER_ATTENDANCE = "ver_attendance"
        private const val KEY_VER_MISBEHAVIOR = "ver_misbehavior"
        private const val KEY_VER_SETTINGS = "ver_settings"
    }

    var studentsVersion: Int
        get() = prefs.getInt(KEY_VER_STUDENTS, 0)
        set(value) = prefs.edit().putInt(KEY_VER_STUDENTS, value).apply()

    var teachersVersion: Int
        get() = prefs.getInt(KEY_VER_TEACHERS, 0)
        set(value) = prefs.edit().putInt(KEY_VER_TEACHERS, value).apply()

    var attendanceVersion: Int
        get() = prefs.getInt(KEY_VER_ATTENDANCE, 0)
        set(value) = prefs.edit().putInt(KEY_VER_ATTENDANCE, value).apply()

    var misbehaviorVersion: Int
        get() = prefs.getInt(KEY_VER_MISBEHAVIOR, 0)
        set(value) = prefs.edit().putInt(KEY_VER_MISBEHAVIOR, value).apply()

    var settingsVersion: Int
        get() = prefs.getInt(KEY_VER_SETTINGS, 0)
        set(value) = prefs.edit().putInt(KEY_VER_SETTINGS, value).apply()

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
        set(value) = prefs.edit().putString(KEY_SERVER_URL, value.trim()).apply()

    var googleSheetWebhookUrl: String
        get() = prefs.getString(KEY_SHEETS_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SHEETS_URL, value.trim()).apply()

    var masterSpreadsheetUrl: String
        get() = prefs.getString(KEY_MASTER_SPREADSHEET_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_MASTER_SPREADSHEET_URL, value.trim()).apply()

    var autoSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SYNC, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SYNC, value).apply()

    var currentUserType: String
        get() = prefs.getString(KEY_USER_TYPE, "NONE") ?: "NONE"
        set(value) = prefs.edit().putString(KEY_USER_TYPE, value).apply()

    var currentTeacherId: Long
        get() = prefs.getLong(KEY_TEACHER_ID, -1L)
        set(value) = prefs.edit().putLong(KEY_TEACHER_ID, value).apply()

    var currentTeacherRemoteId: Long
        get() = prefs.getLong(KEY_TEACHER_REMOTE_ID, -1L)
        set(value) = prefs.edit().putLong(KEY_TEACHER_REMOTE_ID, value).apply()

    var currentTeacherEmail: String
        get() = prefs.getString(KEY_TEACHER_EMAIL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TEACHER_EMAIL, value).apply()

    var adminUsername: String
        get() = prefs.getString(KEY_ADMIN_USERNAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ADMIN_USERNAME, value).apply()

    fun logout() {
        prefs.edit()
            .putString(KEY_USER_TYPE, "NONE")
            .putLong(KEY_TEACHER_ID, -1L)
            .putLong(KEY_TEACHER_REMOTE_ID, -1L)
            .putString(KEY_TEACHER_EMAIL, "")
            .putString(KEY_ADMIN_USERNAME, "")
            .apply()
    }
}
