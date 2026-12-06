package com.attendi.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.attendi.app.ui.screens.AdminDashboardScreen
import com.attendi.app.ui.screens.AnalyticsDashboardScreen
import com.attendi.app.ui.screens.AttendanceHistoryScreen
import com.attendi.app.ui.screens.AttendanceSummaryScreen
import com.attendi.app.ui.screens.ClassSelectionScreen
import com.attendi.app.ui.screens.LoginScreen
import com.attendi.app.ui.screens.MisbehaviorLogScreen
import com.attendi.app.ui.screens.SplashScreen
import com.attendi.app.ui.screens.TakeAttendanceScreen
import com.attendi.app.ui.screens.TeacherDashboardScreen
import com.attendi.app.ui.viewmodel.AttendanceViewModel

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val TEACHER_DASHBOARD = "teacher_dashboard"
    const val CLASS_SELECTION = "class_selection"
    const val TAKE_ATTENDANCE = "take_attendance"
    const val ATTENDANCE_SUMMARY = "attendance_summary"
    const val ATTENDANCE_HISTORY = "attendance_history"
    const val ANALYTICS_DASHBOARD = "analytics_dashboard"
    const val MISBEHAVIOR_LOG = "misbehavior_log"
}

@Composable
fun AppNavigation(
    viewModel: AttendanceViewModel,
    navController: NavHostController = rememberNavController()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val serverUrl by viewModel.serverUrl.collectAsState()

    DisposableEffect(lifecycleOwner, serverUrl) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && serverUrl.isNotBlank()) {
                viewModel.syncWithCentralServer()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onAnimationComplete = {
                    val target = when (viewModel.loggedInUserType.value) {
                        "ADMIN" -> Routes.ADMIN_DASHBOARD
                        "TEACHER" -> Routes.TEACHER_DASHBOARD
                        else -> Routes.LOGIN
                    }
                    navController.navigate(target) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel = viewModel,
                onAdminLoginSuccess = {
                    navController.navigate(Routes.ADMIN_DASHBOARD) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onTeacherLoginSuccess = {
                    navController.navigate(Routes.TEACHER_DASHBOARD) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ADMIN_DASHBOARD) {
            AdminDashboardScreen(
                viewModel = viewModel,
                onLogout = {
                    viewModel.logout()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onViewAnalytics = {
                    navController.navigate(Routes.ANALYTICS_DASHBOARD)
                },
                onViewMisbehaviors = {
                    navController.navigate(Routes.MISBEHAVIOR_LOG)
                }
            )
        }

        composable(Routes.TEACHER_DASHBOARD) {
            TeacherDashboardScreen(
                viewModel = viewModel,
                onStartAttendance = {
                    navController.navigate(Routes.TAKE_ATTENDANCE)
                },
                onViewHistory = {
                    navController.navigate(Routes.ATTENDANCE_HISTORY)
                },
                onViewAnalytics = {
                    navController.navigate(Routes.ANALYTICS_DASHBOARD)
                },
                onViewMisbehavior = {
                    navController.navigate(Routes.MISBEHAVIOR_LOG)
                },
                onLogout = {
                    viewModel.logout()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.CLASS_SELECTION) {
            ClassSelectionScreen(
                viewModel = viewModel,
                onStartAttendance = {
                    navController.navigate(Routes.TAKE_ATTENDANCE)
                },
                onViewHistory = {
                    navController.navigate(Routes.ATTENDANCE_HISTORY)
                },
                onViewAnalytics = {
                    navController.navigate(Routes.ANALYTICS_DASHBOARD)
                },
                onViewMisbehavior = {
                    navController.navigate(Routes.MISBEHAVIOR_LOG)
                }
            )
        }

        composable(Routes.TAKE_ATTENDANCE) {
            TakeAttendanceScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToSummary = {
                    navController.navigate(Routes.ATTENDANCE_SUMMARY)
                }
            )
        }

        composable(Routes.ATTENDANCE_SUMMARY) {
            AttendanceSummaryScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onFinishAndGoHome = {
                    val target = if (viewModel.loggedInUserType.value == "ADMIN") {
                        Routes.ADMIN_DASHBOARD
                    } else {
                        Routes.TEACHER_DASHBOARD
                    }
                    navController.popBackStack(target, inclusive = false)
                }
            )
        }

        composable(Routes.ATTENDANCE_HISTORY) {
            AttendanceHistoryScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.ANALYTICS_DASHBOARD) {
            AnalyticsDashboardScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.MISBEHAVIOR_LOG) {
            MisbehaviorLogScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
