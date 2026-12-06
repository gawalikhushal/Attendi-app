package com.attendi.app

import android.app.Application
import com.attendi.app.data.db.AppDatabase
import com.attendi.app.data.preferences.AppPreferences
import com.attendi.app.data.repository.AttendanceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AttendiApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val database by lazy { AppDatabase.getDatabase(this, applicationScope) }
    val preferences by lazy { AppPreferences(this) }
    val repository by lazy { AttendanceRepository(database.attendanceDao(), preferences) }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch(Dispatchers.IO) {
            repository.checkAndSeedInitialData()
        }
    }
}
