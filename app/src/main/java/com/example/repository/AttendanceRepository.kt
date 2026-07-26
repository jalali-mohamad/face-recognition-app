package com.example.repository

import com.example.data.local.dao.AttendanceAuditLogDao
import com.example.data.local.dao.AttendanceDao
import com.example.data.local.dao.EmployeeDao
import com.example.data.local.dao.FaceEmbeddingDao
import com.example.data.local.entity.Attendance
import com.example.data.local.entity.AttendanceAuditLog
import com.example.data.local.entity.Employee
import com.example.data.local.entity.FaceEmbedding
import com.example.domain.model.AttendanceWithEmployee
import com.example.util.PersianUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.concurrent.ConcurrentHashMap

sealed class RecognitionResult {
    data class CheckInSuccess(
        val employeeName: String,
        val time: String
    ) : RecognitionResult()

    data class CheckOutSuccess(
        val employeeName: String,
        val time: String,
        val durationFormatted: String
    ) : RecognitionResult()

    data class CooldownIgnored(
        val employeeName: String
    ) : RecognitionResult()

    data class Error(val message: String) : RecognitionResult()
}

data class DashboardStats(
    val totalEmployees: Int = 0,
    val activeEmployees: Int = 0,
    val presentToday: Int = 0,
    val todayCheckIns: Int = 0,
    val todayCheckOuts: Int = 0,
    val totalWorkDurationMinutes: Long = 0
)

class AttendanceRepository(
    private val employeeDao: EmployeeDao,
    private val faceEmbeddingDao: FaceEmbeddingDao,
    private val attendanceDao: AttendanceDao,
    private val attendanceAuditLogDao: AttendanceAuditLogDao
) {
    // In-memory cooldown tracker (employeeId -> lastRecognizedTimestampMillis)
    private val lastRecognizedMap = ConcurrentHashMap<Long, Long>()
    private val cooldownDurationMillis = 10000L // 10 seconds cooldown

    val allEmployees: Flow<List<Employee>> = employeeDao.getAllEmployees()
    val activeEmployees: Flow<List<Employee>> = employeeDao.getActiveEmployees()

    fun searchEmployees(query: String): Flow<List<Employee>> = employeeDao.searchEmployees(query)

    suspend fun getEmployeeById(id: Long): Employee? = employeeDao.getEmployeeById(id)

    suspend fun insertEmployee(firstName: String, lastName: String): Long {
        val employee = Employee(
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            isActive = true
        )
        return employeeDao.insertEmployee(employee)
    }

    suspend fun updateEmployee(employee: Employee) {
        employeeDao.updateEmployee(employee.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteEmployee(employee: Employee) {
        employeeDao.deleteEmployee(employee)
    }

    suspend fun setEmployeeActiveStatus(employeeId: Long, isActive: Boolean) {
        val emp = employeeDao.getEmployeeById(employeeId) ?: return
        employeeDao.updateEmployee(emp.copy(isActive = isActive, updatedAt = System.currentTimeMillis()))
    }

    // Face Embeddings
    suspend fun saveFaceEmbedding(employeeId: Long, embeddingData: ByteArray): Long {
        // Delete old face embeddings for this employee
        faceEmbeddingDao.deleteEmbeddingsForEmployee(employeeId)
        val embedding = FaceEmbedding(
            employeeId = employeeId,
            embeddingData = embeddingData
        )
        return faceEmbeddingDao.insertEmbedding(embedding)
    }

    suspend fun deleteFaceEmbeddings(employeeId: Long) {
        faceEmbeddingDao.deleteEmbeddingsForEmployee(employeeId)
    }

    suspend fun getAllActiveEmbeddings(): List<Pair<Long, ByteArray>> {
        val list = faceEmbeddingDao.getAllActiveEmbeddingsList()
        return list.map { Pair(it.employeeId, it.embeddingData) }
    }

    // Process Attendance Check-in / Check-out with Cooldown Protection
    suspend fun processFaceRecognition(employeeId: Long, cooldownSeconds: Int = 10): RecognitionResult {
        val employee = employeeDao.getEmployeeById(employeeId)
            ?: return RecognitionResult.Error("کارمند یافت نشد")

        if (!employee.isActive) {
            return RecognitionResult.Error("حساب کارمند غیرفعال است")
        }

        val currentTime = System.currentTimeMillis()
        val lastTime = lastRecognizedMap[employeeId] ?: 0L
        val activeCooldownMillis = (cooldownSeconds * 1000L).coerceAtLeast(1000L)

        if (currentTime - lastTime < activeCooldownMillis) {
            return RecognitionResult.CooldownIgnored(employee.displayName)
        }

        // Update cooldown timestamp
        lastRecognizedMap[employeeId] = currentTime

        val currentDate = PersianUtils.getCurrentDateString()
        val openSession = attendanceDao.getOpenAttendanceForEmployee(employeeId, currentDate)

        return if (openSession == null) {
            // Check-in
            val newAttendance = Attendance(
                employeeId = employeeId,
                date = currentDate,
                checkInTime = currentTime,
                checkOutTime = null,
                totalDurationMinutes = null,
                status = "CHECKED_IN"
            )
            attendanceDao.insertAttendance(newAttendance)

            RecognitionResult.CheckInSuccess(
                employeeName = employee.displayName,
                time = PersianUtils.formatTime(currentTime)
            )
        } else {
            // Check-out
            val checkOutTime = currentTime
            val durationMs = checkOutTime - openSession.checkInTime
            val durationMinutes = (durationMs / (1000 * 60)).coerceAtLeast(0)

            val updatedAttendance = openSession.copy(
                checkOutTime = checkOutTime,
                totalDurationMinutes = durationMinutes,
                status = "CHECKED_OUT",
                updatedAt = currentTime
            )
            attendanceDao.updateAttendance(updatedAttendance)

            RecognitionResult.CheckOutSuccess(
                employeeName = employee.displayName,
                time = PersianUtils.formatTime(checkOutTime),
                durationFormatted = PersianUtils.formatDuration(durationMinutes)
            )
        }
    }

    // Attendance History & Reports
    fun getTodayAttendanceWithEmployee(): Flow<List<AttendanceWithEmployee>> {
        val today = PersianUtils.getCurrentDateString()
        return attendanceDao.getAttendanceWithEmployeeByDate(today)
    }

    fun getAllAttendanceWithEmployee(): Flow<List<AttendanceWithEmployee>> {
        return attendanceDao.getAllAttendanceWithEmployee()
    }

    fun getAttendanceWithEmployeeBetweenDates(startDate: String, endDate: String): Flow<List<AttendanceWithEmployee>> {
        return attendanceDao.getAttendanceWithEmployeeBetweenDates(startDate, endDate)
    }

    fun getAttendanceForEmployee(employeeId: Long): Flow<List<AttendanceWithEmployee>> {
        return attendanceDao.getAttendanceWithEmployeeForEmployee(employeeId)
    }

    suspend fun deleteAttendanceRecord(attendanceId: Long) {
        val existing = attendanceDao.getAttendanceById(attendanceId) ?: return
        attendanceDao.deleteAttendance(existing)
    }

    suspend fun clearAllAttendanceRecords() {
        attendanceDao.clearAllAttendances()
    }

    // Manual Editing & Audit Log
    suspend fun editAttendanceRecord(
        attendanceId: Long,
        newCheckInTime: Long,
        newCheckOutTime: Long?,
        newDate: String
    ) {
        val existing = attendanceDao.getAttendanceById(attendanceId) ?: return

        val durationMinutes = if (newCheckOutTime != null && newCheckOutTime > newCheckInTime) {
            (newCheckOutTime - newCheckInTime) / (1000 * 60)
        } else null

        val newStatus = if (newCheckOutTime != null) "CHECKED_OUT" else "CHECKED_IN"

        val updatedAttendance = existing.copy(
            date = newDate,
            checkInTime = newCheckInTime,
            checkOutTime = newCheckOutTime,
            totalDurationMinutes = durationMinutes,
            status = newStatus,
            manuallyEdited = true,
            updatedAt = System.currentTimeMillis()
        )

        attendanceDao.updateAttendance(updatedAttendance)

        // Record Audit Log
        val auditLog = AttendanceAuditLog(
            attendanceId = attendanceId,
            action = "MANUAL_EDIT",
            oldCheckInTime = existing.checkInTime,
            oldCheckOutTime = existing.checkOutTime,
            newCheckInTime = newCheckInTime,
            newCheckOutTime = newCheckOutTime,
            editedAt = System.currentTimeMillis()
        )
        attendanceAuditLogDao.insertAuditLog(auditLog)
    }

    fun getAuditLogsForAttendance(attendanceId: Long): Flow<List<AttendanceAuditLog>> {
        return attendanceAuditLogDao.getAuditLogsForAttendance(attendanceId)
    }

    // Dashboard Statistics
    fun getDashboardStats(): Flow<DashboardStats> {
        val today = PersianUtils.getCurrentDateString()

        return combine(
            employeeDao.getTotalEmployeeCount(),
            employeeDao.getActiveEmployeeCount(),
            attendanceDao.getPresentEmployeeCountForDate(today),
            attendanceDao.getTodayCheckInCount(today),
            attendanceDao.getTodayCheckOutCount(today),
            attendanceDao.getTodayTotalDurationMinutes(today)
        ) { arr ->
            DashboardStats(
                totalEmployees = arr[0] as Int,
                activeEmployees = arr[1] as Int,
                presentToday = arr[2] as Int,
                todayCheckIns = arr[3] as Int,
                todayCheckOuts = arr[4] as Int,
                totalWorkDurationMinutes = (arr[5] as? Long) ?: 0L
            )
        }
    }
}
