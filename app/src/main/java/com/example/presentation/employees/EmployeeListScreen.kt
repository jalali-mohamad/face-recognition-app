package com.example.presentation.employees

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.Employee
import com.example.util.PersianUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeListScreen(
    viewModel: EmployeeViewModel,
    onNavigateToAddEmployee: () -> Unit,
    onNavigateToReRegisterFace: (Long, String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val employees by viewModel.employees.collectAsState()
    val historyList by viewModel.selectedEmployeeAttendanceHistory.collectAsState()

    var showDeleteConfirmDialog by remember { mutableStateOf<Employee?>(null) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("مدیریت کارکنان") },
                    actions = {
                        IconButton(onClick = onNavigateToAddEmployee) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "افزودن کارمند")
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = onNavigateToAddEmployee) {
                    Icon(Icons.Default.Add, contentDescription = "افزودن کارمند جدید")
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            ) {
                // Search Field
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChange(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    placeholder = { Text("جستجو بر اساس نام یا نام خانوادگی...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "پاک کردن")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                if (employees.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.PeopleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "هیچ کارمندی یافت نشد",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        items(employees, key = { it.id }) { employee ->
                            EmployeeCard(
                                employee = employee,
                                onToggleActive = { viewModel.toggleActiveStatus(employee) },
                                onEdit = { viewModel.showEditDialog(employee) },
                                onDelete = { showDeleteConfirmDialog = employee },
                                onReRegisterFace = {
                                    onNavigateToReRegisterFace(employee.id, employee.firstName, employee.lastName)
                                },
                                onViewHistory = { viewModel.showAttendanceHistory(employee) }
                            )
                        }
                    }
                }
            }

            // Edit Employee Name Dialog
            if (uiState.isEditDialogVisible && uiState.selectedEmployeeForEdit != null) {
                val emp = uiState.selectedEmployeeForEdit!!
                var firstName by remember { mutableStateOf(emp.firstName) }
                var lastName by remember { mutableStateOf(emp.lastName) }

                AlertDialog(
                    onDismissRequest = { viewModel.hideEditDialog() },
                    title = { Text("ویرایش کارمند") },
                    text = {
                        Column {
                            OutlinedTextField(
                                value = firstName,
                                onValueChange = { firstName = it },
                                label = { Text("نام") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = lastName,
                                onValueChange = { lastName = it },
                                label = { Text("نام خانوادگی") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = { viewModel.saveEmployeeEdit(firstName, lastName) },
                            enabled = firstName.isNotBlank() && lastName.isNotBlank()
                        ) {
                            Text("ذخیره")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.hideEditDialog() }) {
                            Text("انصراف")
                        }
                    }
                )
            }

            // Delete Confirmation Dialog
            if (showDeleteConfirmDialog != null) {
                val emp = showDeleteConfirmDialog!!
                AlertDialog(
                    onDismissRequest = { showDeleteConfirmDialog = null },
                    title = { Text("حذف کارمند") },
                    text = { Text("آیا از حذف کارمند ${emp.displayName} و تمامی داده‌های چهره و تردد مربوطه اطمینان دارید؟") },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.deleteEmployee(emp)
                                showDeleteConfirmDialog = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("حذف شود")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirmDialog = null }) {
                            Text("انصراف")
                        }
                    }
                )
            }

            // Individual Attendance History BottomSheet / Dialog
            if (uiState.selectedEmployeeForHistory != null) {
                val emp = uiState.selectedEmployeeForHistory!!
                AlertDialog(
                    onDismissRequest = { viewModel.clearAttendanceHistorySelection() },
                    title = { Text("تاریخچه تردد ${emp.displayName}") },
                    text = {
                        if (historyList.isEmpty()) {
                            Text("هیچ رکورد ترُددی برای این کارمند ثبت نشده است.")
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 300.dp)
                            ) {
                                items(historyList) { item ->
                                    val att = item.attendance
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("تاریخ: ${att.date}", fontWeight = FontWeight.Bold)
                                                Text("ورود: ${PersianUtils.formatTime(att.checkInTime)}")
                                                Text("خروج: ${att.checkOutTime?.let { PersianUtils.formatTime(it) } ?: "در حال کار"}")
                                            }
                                            Text(
                                                text = PersianUtils.formatDuration(att.totalDurationMinutes),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { viewModel.clearAttendanceHistorySelection() }) {
                            Text("بستن")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun EmployeeCard(
    employee: Employee,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReRegisterFace: () -> Unit,
    onViewHistory: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (employee.isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (employee.isActive) MaterialTheme.colorScheme.primaryContainer else Color.Gray.copy(alpha = 0.2f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = employee.firstName.take(1) + employee.lastName.take(1),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (employee.isActive) MaterialTheme.colorScheme.onPrimaryContainer else Color.Gray
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = employee.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Badge(
                                containerColor = if (employee.isActive) Color(0xFF2E7D32) else Color.Gray
                            ) {
                                Text(
                                    text = if (employee.isActive) "فعال" else "غیرفعال",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Action Menu
                Row {
                    IconButton(onClick = onViewHistory) {
                        Icon(Icons.Default.History, contentDescription = "تاریخچه تردد", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onReRegisterFace) {
                        Icon(Icons.Default.Face, contentDescription = "ثبت مجدد چهره", tint = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onToggleActive) {
                    Text(if (employee.isActive) "غیرفعال‌سازی" else "فعال‌سازی")
                }
            }
        }
    }
}
