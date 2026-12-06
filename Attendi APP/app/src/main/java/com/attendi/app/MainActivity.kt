package com.attendi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.attendi.app.ui.navigation.AppNavigation
import com.attendi.app.ui.theme.AttendiTheme
import com.attendi.app.ui.viewmodel.AttendanceViewModel
import com.attendi.app.ui.viewmodel.AttendanceViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as AttendiApplication
        val repository = app.repository
        val preferences = app.preferences

        setContent {
            AttendiTheme {
                val viewModel: AttendanceViewModel = viewModel(
                    factory = AttendanceViewModelFactory(repository, preferences)
                )
                AppNavigation(viewModel = viewModel)
            }
        }
    }
}
