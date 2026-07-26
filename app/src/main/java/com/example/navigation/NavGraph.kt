package com.example.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.presentation.attendance.AttendanceScreen
import com.example.presentation.attendance.AttendanceViewModel
import com.example.presentation.dashboard.DashboardScreen
import com.example.presentation.dashboard.DashboardViewModel
import com.example.presentation.employees.EmployeeListScreen
import com.example.presentation.employees.EmployeeViewModel
import com.example.presentation.face_registration.FaceRegistrationScreen
import com.example.presentation.face_registration.FaceRegistrationViewModel
import com.example.presentation.reports.ReportsScreen
import com.example.presentation.reports.ReportsViewModel
import com.example.presentation.settings.SettingsScreen
import com.example.presentation.settings.SettingsViewModel
import com.example.repository.AttendanceRepository

@Composable
fun MainAppNavigation(
    dashboardViewModel: DashboardViewModel,
    employeeViewModel: EmployeeViewModel,
    attendanceViewModel: AttendanceViewModel,
    faceRegistrationViewModel: FaceRegistrationViewModel,
    reportsViewModel: ReportsViewModel,
    settingsViewModel: SettingsViewModel,
    attendanceRepository: AttendanceRepository,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomNavItems = listOf(
        Screen.Dashboard,
        Screen.Employees,
        Screen.Attendance,
        Screen.Reports,
        Screen.Settings
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            bottomBar = {
                if (currentRoute in bottomNavItems.map { it.route }) {
                    NavigationBar {
                        bottomNavItems.forEach { screen ->
                            NavigationBarItem(
                                icon = { Icon(screen.icon, contentDescription = screen.title) },
                                label = { Text(screen.title) },
                                selected = currentRoute == screen.route,
                                onClick = {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Dashboard.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(Screen.Dashboard.route) {
                    DashboardScreen(
                        viewModel = dashboardViewModel,
                        onNavigateToAttendanceCamera = {
                            navController.navigate(Screen.Attendance.route)
                        },
                        onNavigateToEmployeeRegistration = {
                            faceRegistrationViewModel.resetRegistration()
                            navController.navigate(Screen.FaceRegistration.route)
                        }
                    )
                }

                composable(Screen.Employees.route) {
                    EmployeeListScreen(
                        viewModel = employeeViewModel,
                        onNavigateToAddEmployee = {
                            faceRegistrationViewModel.resetRegistration()
                            navController.navigate(Screen.FaceRegistration.route)
                        },
                        onNavigateToReRegisterFace = { empId, firstName, lastName ->
                            faceRegistrationViewModel.initForExistingEmployee(empId, firstName, lastName)
                            navController.navigate("${Screen.FaceRegistration.route}?empId=$empId")
                        }
                    )
                }

                composable(Screen.Attendance.route) {
                    AttendanceScreen(
                        viewModel = attendanceViewModel,
                        onNavigateToEmployeeRegistration = {
                            faceRegistrationViewModel.resetRegistration()
                            navController.navigate(Screen.FaceRegistration.route)
                        }
                    )
                }

                composable(Screen.Reports.route) {
                    ReportsScreen(
                        viewModel = reportsViewModel
                    )
                }

                composable(Screen.Settings.route) {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        attendanceRepository = attendanceRepository
                    )
                }

                composable(
                    route = "${Screen.FaceRegistration.route}?empId={empId}",
                    arguments = listOf(navArgument("empId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    })
                ) {
                    FaceRegistrationScreen(
                        viewModel = faceRegistrationViewModel,
                        onNavigateBack = {
                            navController.popBackStack()
                        }
                    )
                }
            }
        }
    }
}
