package com.example.domain.model

import androidx.room.Embedded
import androidx.room.Relation
import com.example.data.local.entity.Attendance
import com.example.data.local.entity.Employee

data class AttendanceWithEmployee(
    @Embedded val attendance: Attendance,
    @Relation(
        parentColumn = "employeeId",
        entityColumn = "id"
    )
    val employee: Employee
)
