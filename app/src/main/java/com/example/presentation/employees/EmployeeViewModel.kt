package com.example.presentation.employees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.Employee
import com.example.domain.model.AttendanceWithEmployee
import com.example.repository.AttendanceRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class EmployeeListUiState(
    val searchQuery: String = "",
    val selectedEmployeeForHistory: Employee? = null,
    val selectedEmployeeForEdit: Employee? = null,
    val isEditDialogVisible: Boolean = false
)

class EmployeeViewModel(
    private val repository: AttendanceRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _uiState = MutableStateFlow(EmployeeListUiState())
    val uiState: StateFlow<EmployeeListUiState> = _uiState.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val employees: StateFlow<List<Employee>> = _searchQuery
        .flatMapLatest { query ->
            if (query.isBlank()) {
                repository.allEmployees
            } else {
                repository.searchEmployees(query)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedEmployeeAttendanceHistory: StateFlow<List<AttendanceWithEmployee>> = _uiState
        .map { it.selectedEmployeeForHistory }
        .flatMapLatest { employee ->
            if (employee == null) {
                flowOf(emptyList())
            } else {
                repository.getAttendanceForEmployee(employee.id)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun toggleActiveStatus(employee: Employee) {
        viewModelScope.launch {
            repository.setEmployeeActiveStatus(employee.id, !employee.isActive)
        }
    }

    fun deleteEmployee(employee: Employee) {
        viewModelScope.launch {
            repository.deleteEmployee(employee)
        }
    }

    fun deleteFaceData(employeeId: Long) {
        viewModelScope.launch {
            repository.deleteFaceEmbeddings(employeeId)
        }
    }

    fun showEditDialog(employee: Employee) {
        _uiState.value = _uiState.value.copy(
            selectedEmployeeForEdit = employee,
            isEditDialogVisible = true
        )
    }

    fun hideEditDialog() {
        _uiState.value = _uiState.value.copy(
            selectedEmployeeForEdit = null,
            isEditDialogVisible = false
        )
    }

    fun saveEmployeeEdit(firstName: String, lastName: String) {
        val emp = _uiState.value.selectedEmployeeForEdit ?: return
        viewModelScope.launch {
            repository.updateEmployee(
                emp.copy(
                    firstName = firstName.trim(),
                    lastName = lastName.trim()
                )
            )
            hideEditDialog()
        }
    }

    fun showAttendanceHistory(employee: Employee) {
        _uiState.value = _uiState.value.copy(selectedEmployeeForHistory = employee)
    }

    fun clearAttendanceHistorySelection() {
        _uiState.value = _uiState.value.copy(selectedEmployeeForHistory = null)
    }
}
