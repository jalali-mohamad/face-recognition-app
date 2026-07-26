package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attendance_audit_logs",
    foreignKeys = [
        ForeignKey(
            entity = Attendance::class,
            parentColumns = ["id"],
            childColumns = ["attendanceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("attendanceId")]
)
data class AttendanceAuditLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val attendanceId: Long,
    val action: String = "MANUAL_EDIT",
    val oldCheckInTime: Long? = null,
    val oldCheckOutTime: Long? = null,
    val newCheckInTime: Long? = null,
    val newCheckOutTime: Long? = null,
    val editedAt: Long = System.currentTimeMillis()
)
