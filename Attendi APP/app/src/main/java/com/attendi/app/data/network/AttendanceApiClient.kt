package com.attendi.app.data.network

import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.MisbehaviorIncident
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import com.attendi.app.util.AvatarUtils
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class NetworkRecordItem(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("roll_number") val rollNumber: Int,
    @SerializedName("name") val name: String,
    @SerializedName("is_present") val isPresent: Boolean,
    @SerializedName("enrollment_no") val enrollmentNo: String? = null,
    @SerializedName("student_contact") val studentContact: String? = null,
    @SerializedName("parent_contact") val parentContact: String? = null,
    @SerializedName("mother_contact") val motherContact: String? = null
)

data class NetworkAttendancePayload(
    val year: String,
    val division: String,
    @SerializedName("tab_name") val tabName: String,
    val subject: String,
    val date: String,
    @SerializedName("time_slot") val timeSlot: String,
    val period: String = "Period 1",
    @SerializedName("teacher_name") val teacherName: String = "",
    @SerializedName("client_session_uuid") val clientSessionUuid: String = "",
    @SerializedName("sheets_webhook_url") val sheetsWebhookUrl: String? = null,
    val records: List<NetworkRecordItem>
)

data class AuthLoginResponse(
    val role: String,
    val username: String = "",
    val fullName: String = "",
    val teacher: Teacher? = null
)

object AttendanceApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private fun extractErrorDetail(body: String, fallback: String): String {
        return try {
            val obj = gson.fromJson(body, JsonObject::class.java)
            obj?.get("detail")?.asString ?: obj?.get("message")?.asString ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    // ==============================================================
    // Secure Authentication Endpoints (Hashed Verification on Server)
    // ==============================================================

    suspend fun loginRemote(
        serverUrl: String,
        role: String,
        username: String,
        password: String
    ): Result<AuthLoginResponse> = withContext(Dispatchers.IO) {
        try {
            if (serverUrl.isBlank()) {
                return@withContext Result.failure(Exception("Server URL is not configured."))
            }
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/auth/login"
            val json = gson.toJson(
                mapOf(
                    "role" to role.uppercase(),
                    "username" to username.trim(),
                    "password" to password.trim()
                )
            )
            val request = Request.Builder()
                .url(endpoint)
                .post(json.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val response = client.newCall(request).execute()
            val bodyStr = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                val msg = extractErrorDetail(bodyStr, "Invalid credentials (HTTP ${response.code})")
                return@withContext Result.failure(Exception(msg))
            }

            val obj = gson.fromJson(bodyStr, JsonObject::class.java)
            val respRole = obj.get("role")?.asString ?: role.uppercase()
            if (respRole == "ADMIN") {
                Result.success(
                    AuthLoginResponse(
                        role = "ADMIN",
                        username = obj.get("username")?.asString ?: username.trim(),
                        fullName = obj.get("full_name")?.asString ?: "College Administrator"
                    )
                )
            } else {
                val tObj = obj.getAsJsonObject("teacher")
                    ?: return@withContext Result.failure(Exception("Malformed teacher profile in server response"))
                val teacher = parseTeacherJson(tObj)
                Result.success(
                    AuthLoginResponse(
                        role = "TEACHER",
                        username = teacher.email,
                        fullName = teacher.name,
                        teacher = teacher
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(Exception("Server connection failed: ${e.localizedMessage ?: "Check network & server URL"}"))
        }
    }

    suspend fun changePasswordRemote(
        serverUrl: String,
        role: String,
        username: String,
        currentPassword: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/auth/change-password"
            val json = gson.toJson(
                mapOf(
                    "role" to role.uppercase(),
                    "username" to username.trim(),
                    "current_password" to currentPassword.trim(),
                    "new_password" to newPassword.trim()
                )
            )
            val request = Request.Builder()
                .url(endpoint)
                .post(json.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            val response = client.newCall(request).execute()
            val bodyStr = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception(extractErrorDetail(bodyStr, "Password update failed")))
            }
            val obj = gson.fromJson(bodyStr, JsonObject::class.java)
            Result.success(obj.get("message")?.asString ?: "Password updated successfully")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==============================================================
    // Fast Non-Blocking Attendance Submission (Central DB + Outbox)
    // ==============================================================

    suspend fun syncWithFastApi(
        serverUrl: String,
        session: AttendanceSession,
        records: List<AttendanceRecord>,
        students: List<Student> = emptyList(),
        teacherName: String = "",
        sheetsWebhookUrl: String? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/attendance/submit"
            val studentMap = students.associateBy { it.id }

            val networkRecords = records.map {
                val st = studentMap[it.studentId]
                val centralStuId = if (st != null && st.remoteId > 0) st.remoteId.toString() else it.studentRollNumber.toString()
                NetworkRecordItem(
                    studentId = centralStuId,
                    rollNumber = it.studentRollNumber,
                    name = it.studentName,
                    isPresent = it.isPresent,
                    enrollmentNo = st?.enrollmentNo,
                    studentContact = st?.contact,
                    parentContact = st?.parentContact,
                    motherContact = st?.motherContact
                )
            }

            val payload = NetworkAttendancePayload(
                year = session.year,
                division = session.division,
                tabName = "${session.year} AIML-${session.division}",
                subject = session.subject,
                date = session.date,
                timeSlot = session.timeSlot,
                period = session.timeSlot,
                teacherName = teacherName,
                clientSessionUuid = session.syncUuid,
                sheetsWebhookUrl = sheetsWebhookUrl?.takeIf { it.isNotBlank() },
                records = networkRecords
            )

            val jsonBody = gson.toJson(payload)
            val request = Request.Builder()
                .url(endpoint)
                .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val response = client.newCall(request).execute()
            val bodyStr = response.body?.string() ?: ""
            if (response.isSuccessful) {
                val obj = try { gson.fromJson(bodyStr, JsonObject::class.java) } catch (_: Exception) { null }
                val remoteSessionId = obj?.get("session_id")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
                Result.success(remoteSessionId)
            } else {
                Result.failure(Exception("Server returned HTTP ${response.code}: ${response.message}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncWithGoogleSheets(
        webhookUrl: String,
        session: AttendanceSession,
        records: List<AttendanceRecord>,
        students: List<Student> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (webhookUrl.isBlank()) {
                return@withContext Result.failure(Exception("Google Sheets Webhook URL is empty"))
            }

            val studentMap = students.associateBy { it.id }

            val networkRecords = records.map {
                val st = studentMap[it.studentId]
                NetworkRecordItem(
                    studentId = it.studentRollNumber.toString(),
                    rollNumber = it.studentRollNumber,
                    name = it.studentName,
                    isPresent = it.isPresent,
                    enrollmentNo = st?.enrollmentNo,
                    studentContact = st?.contact,
                    parentContact = st?.parentContact,
                    motherContact = st?.motherContact
                )
            }

            val payload = NetworkAttendancePayload(
                year = session.year,
                division = session.division,
                tabName = "${session.year} AIML-${session.division}",
                subject = session.subject,
                date = session.date,
                timeSlot = session.timeSlot,
                period = session.timeSlot,
                clientSessionUuid = session.syncUuid,
                records = networkRecords
            )

            val jsonBody = gson.toJson(payload)
            val request = Request.Builder()
                .url(webhookUrl)
                .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                Result.success("Synced to Google Sheets tab ${payload.tabName}!")
            } else {
                Result.failure(Exception("Google Sheets returned HTTP ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun testConnection(serverUrl: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/health"
            val request = Request.Builder().url(endpoint).get().build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                Result.success("Connected successfully to Attendi Central Server!")
            } else {
                Result.failure(Exception("Server responded with HTTP ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Could not connect to server"))
        }
    }

    // ==============================================================
    // Settings Sync (Central Google Sheet & Webhook URLs)
    // ==============================================================

    suspend fun fetchRemoteSettings(serverUrl: String): Result<Map<String, String>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val request = Request.Builder().url("$cleanUrl/api/sync/settings").get().build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
            val obj = gson.fromJson(response.body?.string() ?: "", JsonObject::class.java)
            val sObj = obj.getAsJsonObject("settings") ?: JsonObject()
            val map = mutableMapOf<String, String>()
            for (k in sObj.keySet()) {
                val v = sObj.get(k)
                if (v != null && !v.isJsonNull) map[k] = v.asString
            }
            Result.success(map)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushRemoteSettings(serverUrl: String, webhookUrl: String?, masterUrl: String?): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val map = mutableMapOf<String, String>()
            if (webhookUrl != null) map["google_sheets_webhook_url"] = webhookUrl.trim()
            if (masterUrl != null) map["master_spreadsheet_url"] = masterUrl.trim()
            val request = Request.Builder()
                .url("$cleanUrl/api/sync/settings")
                .put(gson.toJson(map).toRequestBody(JSON_MEDIA_TYPE))
                .build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==============================================================
    // Central Dynamic Real-Time Sync Methods (Students & Teachers)
    // ==============================================================

    suspend fun fetchRemoteStudents(serverUrl: String): Result<List<Student>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/students"
            val request = Request.Builder().url(endpoint).get().build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("HTTP ${response.code}"))
            }
            val body = response.body?.string() ?: ""
            val jsonObj = gson.fromJson(body, JsonObject::class.java)
            val studentsArr = jsonObj.getAsJsonArray("students") ?: JsonArray()

            val list = mutableListOf<Student>()
            for (elem in studentsArr) {
                val obj = elem.asJsonObject
                val rId = if (obj.has("id") && !obj.get("id").isJsonNull) obj.get("id").asLong else 0L
                list.add(
                    Student(
                        id = 0L,
                        remoteId = rId,
                        rollNumber = if (obj.has("roll_number") && !obj.get("roll_number").isJsonNull) obj.get("roll_number").asInt else 0,
                        name = if (obj.has("name") && !obj.get("name").isJsonNull) obj.get("name").asString else "",
                        enrollmentNo = if (obj.has("enrollment_no") && !obj.get("enrollment_no").isJsonNull) obj.get("enrollment_no").asString else null,
                        year = if (obj.has("year") && !obj.get("year").isJsonNull) obj.get("year").asString else "SY",
                        division = if (obj.has("division") && !obj.get("division").isJsonNull) obj.get("division").asString else "A",
                        gender = if (obj.has("gender") && !obj.get("gender").isJsonNull) obj.get("gender").asString else "M",
                        contact = if (obj.has("contact") && !obj.get("contact").isJsonNull) obj.get("contact").asString else null,
                        parentContact = if (obj.has("parent_contact") && !obj.get("parent_contact").isJsonNull) obj.get("parent_contact").asString else null,
                        motherContact = if (obj.has("mother_contact") && !obj.get("mother_contact").isJsonNull) obj.get("mother_contact").asString else null,
                        photoUri = if (obj.has("photo_uri") && !obj.get("photo_uri").isJsonNull) AvatarUtils.normalizePhotoUrl(obj.get("photo_uri").asString) else null
                    )
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushStudent(serverUrl: String, student: Student): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val targetRemoteId = student.remoteId
            val endpoint = if (targetRemoteId > 0) "$cleanUrl/api/sync/students/$targetRemoteId" else "$cleanUrl/api/sync/students"
            val map = mapOf(
                "id" to if (targetRemoteId > 0) targetRemoteId else null,
                "rollNumber" to student.rollNumber,
                "name" to student.name,
                "enrollmentNo" to student.enrollmentNo,
                "year" to student.year,
                "division" to student.division,
                "gender" to student.gender,
                "contact" to student.contact,
                "parentContact" to student.parentContact,
                "motherContact" to student.motherContact,
                "photoUri" to AvatarUtils.normalizePhotoUrl(student.photoUri)
            )
            val json = gson.toJson(map)
            val reqBuilder = Request.Builder().url(endpoint)
            val request = if (targetRemoteId > 0) {
                reqBuilder.put(json.toRequestBody(JSON_MEDIA_TYPE)).build()
            } else {
                reqBuilder.post(json.toRequestBody(JSON_MEDIA_TYPE)).build()
            }
            val response = client.newCall(request).execute()
            val bodyStr = response.body?.string() ?: ""
            if (response.isSuccessful) {
                val obj = try { gson.fromJson(bodyStr, JsonObject::class.java) } catch (_: Exception) { null }
                val savedId = obj?.getAsJsonObject("data")?.get("id")?.asLong ?: targetRemoteId
                Result.success(savedId)
            } else {
                Result.failure(Exception("HTTP ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStudentRemote(serverUrl: String, remoteStudentId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (remoteStudentId <= 0) return@withContext Result.success(Unit)
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/students/$remoteStudentId"
            val request = Request.Builder().url(endpoint).delete().build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseTeacherJson(obj: JsonObject): Teacher {
        val isGranted = if (obj.has("is_access_granted")) {
            val p = obj.get("is_access_granted")
            p.isJsonPrimitive && (p.asString == "1" || p.asString.equals("true", ignoreCase = true))
        } else true

        val isCt = if (obj.has("is_class_teacher")) {
            val p = obj.get("is_class_teacher")
            p.isJsonPrimitive && (p.asString == "1" || p.asString.equals("true", ignoreCase = true))
        } else false

        val rId = if (obj.has("id") && !obj.get("id").isJsonNull) obj.get("id").asLong else 0L
        return Teacher(
            id = 0L,
            remoteId = rId,
            name = if (obj.has("name") && !obj.get("name").isJsonNull) obj.get("name").asString else "",
            facultyId = if (obj.has("faculty_id") && !obj.get("faculty_id").isJsonNull) obj.get("faculty_id").asString else "",
            email = if (obj.has("email") && !obj.get("email").isJsonNull) obj.get("email").asString.lowercase() else "",
            password = "", // Passwords are never transmitted from server
            phone = if (obj.has("phone") && !obj.get("phone").isJsonNull) obj.get("phone").asString else "",
            department = if (obj.has("department") && !obj.get("department").isJsonNull) obj.get("department").asString else "Artificial Intelligence & Machine Learning",
            designation = if (obj.has("designation") && !obj.get("designation").isJsonNull) obj.get("designation").asString else "Assistant Professor",
            photoUri = if (obj.has("photo_uri") && !obj.get("photo_uri").isJsonNull) AvatarUtils.normalizePhotoUrl(obj.get("photo_uri").asString) else null,
            isAccessGranted = isGranted,
            isClassTeacher = isCt,
            assignedClassYear = if (obj.has("assigned_class_year") && !obj.get("assigned_class_year").isJsonNull) obj.get("assigned_class_year").asString else "SY",
            assignedClassDivision = if (obj.has("assigned_class_division") && !obj.get("assigned_class_division").isJsonNull) obj.get("assigned_class_division").asString else "A",
            assignedSubjectsRaw = if (obj.has("assigned_subjects_raw") && !obj.get("assigned_subjects_raw").isJsonNull) obj.get("assigned_subjects_raw").asString else ""
        )
    }

    suspend fun fetchRemoteTeachers(serverUrl: String): Result<List<Teacher>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/teachers"
            val request = Request.Builder().url(endpoint).get().build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("HTTP ${response.code}"))
            }
            val body = response.body?.string() ?: ""
            val jsonObj = gson.fromJson(body, JsonObject::class.java)
            val teachersArr = jsonObj.getAsJsonArray("teachers") ?: JsonArray()

            val list = mutableListOf<Teacher>()
            for (elem in teachersArr) {
                list.add(parseTeacherJson(elem.asJsonObject))
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushTeacher(serverUrl: String, teacher: Teacher): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val targetRemoteId = teacher.remoteId
            val endpoint = if (targetRemoteId > 0) "$cleanUrl/api/sync/teachers/$targetRemoteId" else "$cleanUrl/api/sync/teachers"
            val map = mapOf(
                "id" to if (targetRemoteId > 0) targetRemoteId else null,
                "name" to teacher.name,
                "facultyId" to teacher.facultyId,
                "email" to teacher.email,
                "password" to teacher.password,
                "phone" to teacher.phone,
                "department" to teacher.department,
                "designation" to teacher.designation,
                "photoUri" to AvatarUtils.normalizePhotoUrl(teacher.photoUri),
                "isAccessGranted" to teacher.isAccessGranted,
                "isClassTeacher" to teacher.isClassTeacher,
                "assignedClassYear" to teacher.assignedClassYear,
                "assignedClassDivision" to teacher.assignedClassDivision,
                "assignedSubjectsRaw" to teacher.assignedSubjectsRaw
            )
            val json = gson.toJson(map)
            val reqBuilder = Request.Builder().url(endpoint)
            val request = if (targetRemoteId > 0) {
                reqBuilder.put(json.toRequestBody(JSON_MEDIA_TYPE)).build()
            } else {
                reqBuilder.post(json.toRequestBody(JSON_MEDIA_TYPE)).build()
            }
            val response = client.newCall(request).execute()
            val bodyStr = response.body?.string() ?: ""
            if (response.isSuccessful) {
                val obj = try { gson.fromJson(bodyStr, JsonObject::class.java) } catch (_: Exception) { null }
                val savedId = obj?.getAsJsonObject("data")?.get("id")?.asLong ?: targetRemoteId
                Result.success(savedId)
            } else {
                Result.failure(Exception("HTTP ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTeacherAccessRemote(
        serverUrl: String,
        remoteTeacherId: Long,
        isGranted: Boolean,
        email: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/teachers/$remoteTeacherId/access"
            val json = gson.toJson(mapOf("isAccessGranted" to isGranted, "email" to email))
            val request = Request.Builder()
                .url(endpoint)
                .put(json.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTeacherRemote(serverUrl: String, remoteTeacherId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (remoteTeacherId <= 0) return@withContext Result.success(Unit)
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/teachers/$remoteTeacherId"
            val request = Request.Builder().url(endpoint).delete().build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkTeacherStatusRemote(serverUrl: String, remoteTeacherId: Long): Result<Pair<Boolean, Boolean>> = withContext(Dispatchers.IO) {
        try {
            if (remoteTeacherId <= 0) return@withContext Result.failure(Exception("No remote teacher id"))
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/teachers/$remoteTeacherId/status"
            val request = Request.Builder().url(endpoint).get().build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
            val body = response.body?.string() ?: ""
            val jsonObj = gson.fromJson(body, JsonObject::class.java)
            val isGranted = jsonObj.get("isAccessGranted")?.asBoolean ?: false
            val isCt = jsonObj.get("isClassTeacher")?.asBoolean ?: false
            Result.success(Pair(isGranted, isCt))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==============================================================
    // Centralized Versions, Attendance & Misbehavior Sync Methods
    // ==============================================================

    suspend fun fetchSyncVersions(serverUrl: String): Result<Map<String, Int>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/version"
            val request = Request.Builder().url(endpoint).get().build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
            val body = response.body?.string() ?: ""
            val jsonObj = gson.fromJson(body, JsonObject::class.java)
            val versionsObj = jsonObj.getAsJsonObject("versions") ?: JsonObject()
            val map = mutableMapOf<String, Int>()
            for (key in versionsObj.keySet()) {
                val sub = versionsObj.getAsJsonObject(key)
                if (sub != null && sub.has("version")) {
                    map[key] = sub.get("version").asInt
                }
            }
            Result.success(map)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteAttendance(
        serverUrl: String,
        year: String? = null,
        division: String? = null
    ): Result<List<Pair<AttendanceSession, List<AttendanceRecord>>>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            var endpoint = "$cleanUrl/api/sync/attendance"
            val queryParams = mutableListOf<String>()
            if (!year.isNullOrBlank()) queryParams.add("year=$year")
            if (!division.isNullOrBlank()) queryParams.add("division=$division")
            if (queryParams.isNotEmpty()) {
                endpoint += "?" + queryParams.joinToString("&")
            }

            val request = Request.Builder().url(endpoint).get().build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
            val body = response.body?.string() ?: ""
            val jsonObj = gson.fromJson(body, JsonObject::class.java)
            val sessionsArr = jsonObj.getAsJsonArray("sessions") ?: JsonArray()

            val list = mutableListOf<Pair<AttendanceSession, List<AttendanceRecord>>>()
            for (elem in sessionsArr) {
                val sObj = elem.asJsonObject
                val rSessId = if (sObj.has("id") && !sObj.get("id").isJsonNull) sObj.get("id").asLong else 0L
                val uuid = if (sObj.has("client_session_uuid") && !sObj.get("client_session_uuid").isJsonNull) {
                    sObj.get("client_session_uuid").asString
                } else ""
                val session = AttendanceSession(
                    id = 0L,
                    remoteId = rSessId,
                    syncUuid = uuid.ifBlank { "remote_$rSessId" },
                    year = if (sObj.has("year")) sObj.get("year").asString else "SY",
                    division = if (sObj.has("division")) sObj.get("division").asString else "A",
                    subject = if (sObj.has("subject")) sObj.get("subject").asString else "",
                    date = if (sObj.has("date")) sObj.get("date").asString else "",
                    timeSlot = if (sObj.has("time_slot")) sObj.get("time_slot").asString else "08:00 AM - 09:00 AM",
                    timestamp = if (sObj.has("timestamp")) sObj.get("timestamp").asLong else System.currentTimeMillis(),
                    totalStudents = if (sObj.has("total_students")) sObj.get("total_students").asInt else 0,
                    presentCount = if (sObj.has("present_count")) sObj.get("present_count").asInt else 0,
                    absentCount = if (sObj.has("absent_count")) sObj.get("absent_count").asInt else 0,
                    isSynced = true
                )

                val recordsArr = sObj.getAsJsonArray("records") ?: JsonArray()
                val recordsList = mutableListOf<AttendanceRecord>()
                for (rElem in recordsArr) {
                    val rObj = rElem.asJsonObject
                    recordsList.add(
                        AttendanceRecord(
                            id = 0L,
                            sessionId = 0L,
                            studentId = if (rObj.has("student_id") && !rObj.get("student_id").isJsonNull) rObj.get("student_id").asLong else 0L,
                            studentRollNumber = if (rObj.has("student_roll_number")) rObj.get("student_roll_number").asInt else 0,
                            studentName = if (rObj.has("student_name")) rObj.get("student_name").asString else "",
                            isPresent = if (rObj.has("is_present")) rObj.get("is_present").asInt == 1 else false
                        )
                    )
                }
                list.add(Pair(session, recordsList))
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteMisbehavior(
        serverUrl: String,
        year: String? = null,
        division: String? = null
    ): Result<List<MisbehaviorIncident>> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            var endpoint = "$cleanUrl/api/sync/misbehavior"
            val queryParams = mutableListOf<String>()
            if (!year.isNullOrBlank()) queryParams.add("year=$year")
            if (!division.isNullOrBlank()) queryParams.add("division=$division")
            if (queryParams.isNotEmpty()) {
                endpoint += "?" + queryParams.joinToString("&")
            }

            val request = Request.Builder().url(endpoint).get().build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
            val body = response.body?.string() ?: ""
            val jsonObj = gson.fromJson(body, JsonObject::class.java)
            val warningsArr = jsonObj.getAsJsonArray("warnings") ?: JsonArray()

            val list = mutableListOf<MisbehaviorIncident>()
            for (elem in warningsArr) {
                val obj = elem.asJsonObject
                val rId = if (obj.has("id") && !obj.get("id").isJsonNull) obj.get("id").asLong else 0L
                list.add(
                    MisbehaviorIncident(
                        id = 0L,
                        remoteId = rId,
                        studentId = if (obj.has("student_id")) obj.get("student_id").asLong else 0L,
                        studentName = if (obj.has("student_name")) obj.get("student_name").asString else "",
                        studentRollNumber = if (obj.has("student_roll_number")) obj.get("student_roll_number").asInt else 0,
                        zprn = if (obj.has("zprn") && !obj.get("zprn").isJsonNull) obj.get("zprn").asString else "",
                        year = if (obj.has("year")) obj.get("year").asString else "SY",
                        division = if (obj.has("division")) obj.get("division").asString else "A",
                        subject = if (obj.has("subject") && !obj.get("subject").isJsonNull) obj.get("subject").asString else "General Discipline",
                        date = if (obj.has("date")) obj.get("date").asString else "",
                        timeSlot = if (obj.has("time_slot")) obj.get("time_slot").asString else "",
                        incidentType = if (obj.has("incident_type")) obj.get("incident_type").asString else "Disruption",
                        severity = if (obj.has("severity")) obj.get("severity").asString else "MEDIUM",
                        remarks = if (obj.has("remarks")) obj.get("remarks").asString else "",
                        reportedBy = if (obj.has("reported_by")) obj.get("reported_by").asString else "Faculty",
                        warningCount = if (obj.has("warning_count")) obj.get("warning_count").asInt else 1,
                        timestamp = if (obj.has("timestamp")) obj.get("timestamp").asLong else System.currentTimeMillis()
                    )
                )
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushMisbehavior(serverUrl: String, incident: MisbehaviorIncident): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/misbehavior"
            val map = mapOf(
                "student_id" to incident.studentId,
                "student_name" to incident.studentName,
                "student_roll_number" to incident.studentRollNumber,
                "zprn" to incident.zprn,
                "year" to incident.year,
                "division" to incident.division,
                "incident_type" to incident.incidentType,
                "severity" to incident.severity,
                "remarks" to incident.remarks,
                "reported_by" to incident.reportedBy,
                "date" to incident.date,
                "time_slot" to incident.timeSlot
            )
            val json = gson.toJson(map)
            val request = Request.Builder()
                .url(endpoint)
                .post(json.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMisbehaviorRemote(serverUrl: String, remoteIncidentId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (remoteIncidentId <= 0) return@withContext Result.success(Unit)
            val cleanUrl = serverUrl.trimEnd('/')
            val endpoint = "$cleanUrl/api/sync/misbehavior/$remoteIncidentId"
            val request = Request.Builder().url(endpoint).delete().build()
            val response = client.newCall(request).execute()
            if (response.isSuccessful) Result.success(Unit) else Result.failure(Exception("HTTP ${response.code}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
