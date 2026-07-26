package com.example.data.local.dao

import androidx.room.*
import com.example.data.local.entity.AttendanceAuditLog
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceAuditLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AttendanceAuditLog): Long

    @Query("SELECT * FROM attendance_audit_logs WHERE attendanceId = :attendanceId ORDER BY editedAt DESC")
    fun getAuditLogsForAttendance(attendanceId: Long): Flow<List<AttendanceAuditLog>>

    @Query("SELECT * FROM attendance_audit_logs ORDER BY editedAt DESC")
    fun getAllAuditLogs(): Flow<List<AttendanceAuditLog>>
}
