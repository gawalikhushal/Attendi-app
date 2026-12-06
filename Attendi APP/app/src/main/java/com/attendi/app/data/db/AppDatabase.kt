package com.attendi.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.attendi.app.data.model.AttendanceRecord
import com.attendi.app.data.model.AttendanceSession
import com.attendi.app.data.model.ClassSubject
import com.attendi.app.data.model.MisbehaviorIncident
import com.attendi.app.data.model.Student
import com.attendi.app.data.model.Teacher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        Student::class,
        AttendanceSession::class,
        AttendanceRecord::class,
        MisbehaviorIncident::class,
        ClassSubject::class,
        Teacher::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun attendanceDao(): AttendanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "attendi_database"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(DatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialData(database.attendanceDao())
                    }
                }
            }

            suspend fun populateInitialData(dao: AttendanceDao) {
                dao.insertStudents(InitialData.sampleStudents)
                dao.insertSubjects(InitialData.sampleSubjects)
                dao.insertTeachers(InitialData.sampleTeachers)
                for (incident in InitialData.sampleMisbehaviors) {
                    dao.insertMisbehavior(incident)
                }
            }
        }
    }
}
