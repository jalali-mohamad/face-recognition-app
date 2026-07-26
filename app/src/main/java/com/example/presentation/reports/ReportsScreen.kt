package com.example.presentation.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AttendanceWithEmployee
import com.example.util.PersianUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val attendances by viewModel.attendanceList.collectAsState()
    val summaries by viewModel.employeeWorkSummaries.collectAsState()
    val context = LocalContext.current

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("گزارش‌های حضور و غیاب") },
                    actions = {
                        IconButton(onClick = { viewModel.exportToCsv(context) }) {
                            Icon(Icons.Default.TableChart, contentDescription = "خروجی CSV")
                        }
                        IconButton(onClick = { viewModel.exportToPdf(context) }) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "خروجی PDF")
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            ) {
                // Filter Chips Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    items(ReportFilter.entries.toTypedArray()) { filter ->
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { viewModel.setFilter(filter) },
                            label = { Text(filter.label) },
                            leadingIcon = if (uiState.selectedFilter == filter) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }

                // Export Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { viewModel.exportToCsv(context) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خروجی CSV")
                    }

                    Button(
                        onClick = { viewModel.exportToPdf(context) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("خروجی PDF")
                    }
                }

                if (attendances.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("هیچ رکوردی برای بازه زمانی انتخاب شده یافت نشد.")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        // Work Duration Summary Section
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "مجموع کارکرد کارکنان (${uiState.selectedFilter.label})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    summaries.forEach { summary ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = summary.employeeName,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = PersianUtils.formatDuration(summary.totalWorkMinutes),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = Color.LightGray.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "جزئیات ترددها",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        items(attendances, key = { it.attendance.id }) { item ->
                            ReportAttendanceCard(
                                item = item,
                                onEdit = { viewModel.showEditDialog(item) },
                                onDelete = { viewModel.showDeleteDialog(item) }
                            )
                        }
                    }
                }
            }

            // Export Message Snackbar / Dialog
            if (uiState.exportMessage != null) {
                AlertDialog(
                    onDismissRequest = { viewModel.clearExportMessage() },
                    title = { Text("خروجی گزارش") },
                    text = { Text(uiState.exportMessage!!) },
                    confirmButton = {
                        Button(onClick = { viewModel.clearExportMessage() }) {
                            Text("تأیید")
                        }
                    }
                )
            }

            // Edit Attendance Dialog
            if (uiState.isEditDialogVisible && uiState.selectedAttendanceForEdit != null) {
                val item = uiState.selectedAttendanceForEdit!!
                val att = item.attendance
                val emp = item.employee

                var checkInStr by remember { mutableStateOf(PersianUtils.formatTime(att.checkInTime)) }
                var checkOutStr by remember { mutableStateOf(att.checkOutTime?.let { PersianUtils.formatTime(it) } ?: "17:00") }
                var dateStr by remember { mutableStateOf(att.date) }

                AlertDialog(
                    onDismissRequest = { viewModel.hideEditDialog() },
                    title = { Text("ویرایش تردد ${emp.displayName}") },
                    text = {
                        Column {
                            Text("امکان اصلاح دستی ساعت ورود و خروج برای مراجعات فراموش شده.")
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = dateStr,
                                onValueChange = { dateStr = it },
                                label = { Text("تاریخ (YYYY-MM-DD)") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = checkInStr,
                                onValueChange = { checkInStr = it },
                                label = { Text("ساعت ورود (HH:mm)") },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = checkOutStr,
                                onValueChange = { checkOutStr = it },
                                label = { Text("ساعت خروج (HH:mm)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val newCheckInMs = parseTime(dateStr, checkInStr) ?: att.checkInTime
                            val newCheckOutMs = parseTime(dateStr, checkOutStr)
                            viewModel.saveEditedAttendance(newCheckInMs, newCheckOutMs, dateStr)
                        }) {
                            Text("ذخیره و محاسبه مجدد")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.hideEditDialog() }) {
                            Text("انصراف")
                        }
                    }
                )
            }

            // Delete Attendance Dialog
            if (uiState.isDeleteDialogVisible && uiState.selectedAttendanceForDelete != null) {
                val item = uiState.selectedAttendanceForDelete!!
                val emp = item.employee
                val att = item.attendance

                AlertDialog(
                    onDismissRequest = { viewModel.hideDeleteDialog() },
                    title = { Text("حذف رکورد تردد") },
                    text = {
                        Text("آیا از حذف این رکورد تردد برای ${emp.displayName} در تاریخ ${att.date} اطمینان دارید؟ این عمل غیرقابل بازگشت است.")
                    },
                    confirmButton = {
                        Button(
                            onClick = { viewModel.deleteAttendanceRecord() },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("حذف رکورد")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.hideDeleteDialog() }) {
                            Text("انصراف")
                        }
                    }
                )
            }
        }
    }
}

private fun parseTime(dateStr: String, timeStr: String): Long? {
    return try {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
        sdf.parse("$dateStr $timeStr")?.time
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun ReportAttendanceCard(
    item: AttendanceWithEmployee,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val att = item.attendance
    val emp = item.employee

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = emp.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تاریخ: ${att.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "ویرایش دستی", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف رکورد", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column {
                        Text("ورود", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        Text(PersianUtils.formatTime(att.checkInTime), fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("خروج", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        Text(att.checkOutTime?.let { PersianUtils.formatTime(it) } ?: "-", fontWeight = FontWeight.Bold)
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("مدت کارکرد", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = PersianUtils.formatDuration(att.totalDurationMinutes),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (att.manuallyEdited) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ویرایش شده دستی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }
}
