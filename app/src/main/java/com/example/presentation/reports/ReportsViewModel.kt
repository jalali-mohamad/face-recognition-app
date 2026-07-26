package com.example.presentation.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AttendanceWithEmployee
import com.example.repository.AttendanceRepository
import com.example.util.CsvExportUtils
import com.example.util.PdfExportUtils
import com.example.util.PersianUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

enum class ReportFilter(val label: String) {
    TODAY("امروز"),
    THIS_WEEK("این هفته"),
    THIS_MONTH("این ماه"),
    ALL("همه")
}

data class ReportsUiState(
    val selectedFilter: ReportFilter = ReportFilter.TODAY,
    val selectedAttendanceForEdit: AttendanceWithEmployee? = null,
    val isEditDialogVisible: Boolean = false,
    val selectedAttendanceForDelete: AttendanceWithEmployee? = null,
    val isDeleteDialogVisible: Boolean = false,
    val exportedFile: File? = null,
    val exportMessage: String? = null
)

data class EmployeeWorkSummary(
    val employeeName: String,
    val totalWorkMinutes: Long,
    val sessionCount: Int
)

class ReportsViewModel(
    private val repository: AttendanceRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(ReportFilter.TODAY)
    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState: StateFlow<ReportsUiState> = _uiState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val attendanceList: StateFlow<List<AttendanceWithEmployee>> = _filter
        .flatMapLatest { filter ->
            when (filter) {
                ReportFilter.TODAY -> repository.getTodayAttendanceWithEmployee()
                ReportFilter.THIS_WEEK -> {
                    val (start, end) = getWeekDateRange()
                    repository.getAttendanceWithEmployeeBetweenDates(start, end)
                }
                ReportFilter.THIS_MONTH -> {
                    val (start, end) = getMonthDateRange()
                    repository.getAttendanceWithEmployeeBetweenDates(start, end)
                }
                ReportFilter.ALL -> repository.getAllAttendanceWithEmployee()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val employeeWorkSummaries: StateFlow<List<EmployeeWorkSummary>> = attendanceList
        .map { list ->
            list.groupBy { it.employee.id }
                .map { (_, items) ->
                    val name = items.first().employee.displayName
                    val totalMins = items.mapNotNull { it.attendance.totalDurationMinutes }.sum()
                    EmployeeWorkSummary(
                        employeeName = name,
                        totalWorkMinutes = totalMins,
                        sessionCount = items.size
                    )
                }
                .sortedByDescending { it.totalWorkMinutes }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setFilter(filter: ReportFilter) {
        _filter.value = filter
        _uiState.value = _uiState.value.copy(selectedFilter = filter)
    }

    fun showEditDialog(item: AttendanceWithEmployee) {
        _uiState.value = _uiState.value.copy(
            selectedAttendanceForEdit = item,
            isEditDialogVisible = true
        )
    }

    fun hideEditDialog() {
        _uiState.value = _uiState.value.copy(
            selectedAttendanceForEdit = null,
            isEditDialogVisible = false
        )
    }

    fun showDeleteDialog(item: AttendanceWithEmployee) {
        _uiState.value = _uiState.value.copy(
            selectedAttendanceForDelete = item,
            isDeleteDialogVisible = true
        )
    }

    fun hideDeleteDialog() {
        _uiState.value = _uiState.value.copy(
            selectedAttendanceForDelete = null,
            isDeleteDialogVisible = false
        )
    }

    fun deleteAttendanceRecord() {
        val item = _uiState.value.selectedAttendanceForDelete ?: return
        viewModelScope.launch {
            try {
                repository.deleteAttendanceRecord(item.attendance.id)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(exportMessage = "خطا در حذف رکورد: ${e.localizedMessage}")
            } finally {
                hideDeleteDialog()
            }
        }
    }

    fun saveEditedAttendance(newCheckInMs: Long, newCheckOutMs: Long?, date: String) {
        val item = _uiState.value.selectedAttendanceForEdit ?: return
        viewModelScope.launch {
            repository.editAttendanceRecord(
                attendanceId = item.attendance.id,
                newCheckInTime = newCheckInMs,
                newCheckOutTime = newCheckOutMs,
                newDate = date
            )
            hideEditDialog()
        }
    }

    fun exportToCsv(context: Context) {
        val list = attendanceList.value
        if (list.isEmpty()) {
            _uiState.value = _uiState.value.copy(exportMessage = "داده‌ای برای خروجی وجود ندارد")
            return
        }
        val file = CsvExportUtils.exportAttendanceToCsv(context, list, "Attendance_Report_${System.currentTimeMillis()}")
        _uiState.value = _uiState.value.copy(
            exportedFile = file,
            exportMessage = "فایل CSV به صورت آفلاین تولید شد: ${file.name}"
        )
    }

    fun exportToPdf(context: Context) {
        val list = attendanceList.value
        if (list.isEmpty()) {
            _uiState.value = _uiState.value.copy(exportMessage = "داده‌ای برای خروجی وجود ندارد")
            return
        }
        val title = _filter.value.label
        val file = PdfExportUtils.exportAttendanceToPdf(context, list, title, "Attendance_Report_${System.currentTimeMillis()}")
        _uiState.value = _uiState.value.copy(
            exportedFile = file,
            exportMessage = "فایل PDF به صورت آفلاین تولید شد: ${file.name}"
        )
    }

    fun clearExportMessage() {
        _uiState.value = _uiState.value.copy(exportMessage = null, exportedFile = null)
    }

    private fun getWeekDateRange(): Pair<String, String> {
        val cal = Calendar.getInstance()
        val end = PersianUtils.getCurrentDateString()
        cal.add(Calendar.DAY_OF_YEAR, -7)
        val startSdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val start = startSdf.format(cal.time)
        return Pair(start, end)
    }

    private fun getMonthDateRange(): Pair<String, String> {
        val cal = Calendar.getInstance()
        val end = PersianUtils.getCurrentDateString()
        cal.add(Calendar.DAY_OF_YEAR, -30)
        val startSdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val start = startSdf.format(cal.time)
        return Pair(start, end)
    }
}
