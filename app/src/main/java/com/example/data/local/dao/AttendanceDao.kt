package com.example.data.local.dao

import androidx.room.*
import com.example.data.local.entity.Attendance
import com.example.domain.model.AttendanceWithEmployee
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendances WHERE date = :date ORDER BY checkInTime DESC")
    fun getAttendancesByDate(date: String): Flow<List<Attendance>>

    @Transaction
    @Query("SELECT * FROM attendances WHERE date = :date ORDER BY checkInTime DESC")
    fun getAttendanceWithEmployeeByDate(date: String): Flow<List<AttendanceWithEmployee>>

    @Transaction
    @Query("SELECT * FROM attendances ORDER BY checkInTime DESC")
    fun getAllAttendanceWithEmployee(): Flow<List<AttendanceWithEmployee>>

    @Transaction
    @Query("SELECT * FROM attendances WHERE date BETWEEN :startDate AND :endDate ORDER BY checkInTime DESC")
    fun getAttendanceWithEmployeeBetweenDates(startDate: String, endDate: String): Flow<List<AttendanceWithEmployee>>

    @Query("SELECT * FROM attendances WHERE employeeId = :employeeId ORDER BY checkInTime DESC")
    fun getAttendanceForEmployee(employeeId: Long): Flow<List<Attendance>>

    @Transaction
    @Query("SELECT * FROM attendances WHERE employeeId = :employeeId ORDER BY checkInTime DESC")
    fun getAttendanceWithEmployeeForEmployee(employeeId: Long): Flow<List<AttendanceWithEmployee>>

    @Query("SELECT * FROM attendances WHERE employeeId = :employeeId AND date = :date ORDER BY checkInTime DESC")
    suspend fun getAttendancesForEmployeeOnDate(employeeId: Long, date: String): List<Attendance>

    @Query("SELECT * FROM attendances WHERE employeeId = :employeeId AND date = :date AND checkOutTime IS NULL ORDER BY checkInTime DESC LIMIT 1")
    suspend fun getOpenAttendanceForEmployee(employeeId: Long, date: String): Attendance?

    @Query("SELECT * FROM attendances WHERE id = :id")
    suspend fun getAttendanceById(id: Long): Attendance?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: Attendance): Long

    @Update
    suspend fun updateAttendance(attendance: Attendance)

    @Delete
    suspend fun deleteAttendance(attendance: Attendance)

    @Query("DELETE FROM attendances WHERE id = :id")
    suspend fun deleteAttendanceById(id: Long)

    @Query("DELETE FROM attendances")
    suspend fun clearAllAttendances()

    @Query("SELECT COUNT(DISTINCT employeeId) FROM attendances WHERE date = :date")
    fun getPresentEmployeeCountForDate(date: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM attendances WHERE date = :date")
    fun getTodayCheckInCount(date: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM attendances WHERE date = :date AND checkOutTime IS NOT NULL")
    fun getTodayCheckOutCount(date: String): Flow<Int>

    @Query("SELECT SUM(totalDurationMinutes) FROM attendances WHERE date = :date AND totalDurationMinutes IS NOT NULL")
    fun getTodayTotalDurationMinutes(date: String): Flow<Long?>
}
