package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.local.database.AppDatabase
import com.example.face.OnDeviceFaceRecognitionEngine
import com.example.navigation.MainAppNavigation
import com.example.presentation.attendance.AttendanceViewModel
import com.example.presentation.dashboard.DashboardViewModel
import com.example.presentation.employees.EmployeeViewModel
import com.example.presentation.face_registration.FaceRegistrationViewModel
import com.example.presentation.reports.ReportsViewModel
import com.example.presentation.settings.SettingsViewModel
import com.example.repository.AttendanceRepository
import com.example.repository.SettingsRepository
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = AppDatabase.getInstance(applicationContext)
        val repository = AttendanceRepository(
            employeeDao = db.employeeDao(),
            faceEmbeddingDao = db.faceEmbeddingDao(),
            attendanceDao = db.attendanceDao(),
            attendanceAuditLogDao = db.attendanceAuditLogDao()
        )
        val settingsRepository = SettingsRepository(applicationContext)
        val faceEngine = OnDeviceFaceRecognitionEngine()

        val dashboardViewModel = ViewModelProvider(
            this,
            GenericViewModelFactory { DashboardViewModel(repository) }
        )[DashboardViewModel::class.java]

        val employeeViewModel = ViewModelProvider(
            this,
            GenericViewModelFactory { EmployeeViewModel(repository) }
        )[EmployeeViewModel::class.java]

        val attendanceViewModel = ViewModelProvider(
            this,
            GenericViewModelFactory { AttendanceViewModel(repository, faceEngine, settingsRepository) }
        )[AttendanceViewModel::class.java]

        val faceRegistrationViewModel = ViewModelProvider(
            this,
            GenericViewModelFactory { FaceRegistrationViewModel(repository, faceEngine) }
        )[FaceRegistrationViewModel::class.java]

        val reportsViewModel = ViewModelProvider(
            this,
            GenericViewModelFactory { ReportsViewModel(repository) }
        )[ReportsViewModel::class.java]

        val settingsViewModel = ViewModelProvider(
            this,
            GenericViewModelFactory { SettingsViewModel(settingsRepository) }
        )[SettingsViewModel::class.java]

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainAppNavigation(
                        dashboardViewModel = dashboardViewModel,
                        employeeViewModel = employeeViewModel,
                        attendanceViewModel = attendanceViewModel,
                        faceRegistrationViewModel = faceRegistrationViewModel,
                        reportsViewModel = reportsViewModel,
                        settingsViewModel = settingsViewModel,
                        attendanceRepository = repository
                    )
                }
            }
        }
    }
}

class GenericViewModelFactory<T : ViewModel>(
    private val creator: () -> T
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return creator() as T
    }
}
