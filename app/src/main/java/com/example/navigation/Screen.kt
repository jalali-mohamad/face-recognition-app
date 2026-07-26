package com.example.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Dashboard : Screen("dashboard", "داشبورد", Icons.Default.Dashboard)
    object Employees : Screen("employees", "کارکنان", Icons.Default.People)
    object Attendance : Screen("attendance", "حضور و غیاب", Icons.Default.CameraAlt)
    object Reports : Screen("reports", "گزارش‌ها", Icons.Default.Assessment)
    object Settings : Screen("settings", "تنظیمات", Icons.Default.Settings)
    object FaceRegistration : Screen("face_registration", "ثبت چهره", Icons.Default.PersonAdd)
}
