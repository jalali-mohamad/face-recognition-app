package com.example.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.AttendanceAuditLogDao
import com.example.data.local.dao.AttendanceDao
import com.example.data.local.dao.EmployeeDao
import com.example.data.local.dao.FaceEmbeddingDao
import com.example.data.local.entity.Attendance
import com.example.data.local.entity.AttendanceAuditLog
import com.example.data.local.entity.Employee
import com.example.data.local.entity.FaceEmbedding

@Database(
    entities = [
        Employee::class,
        FaceEmbedding::class,
        Attendance::class,
        AttendanceAuditLog::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun faceEmbeddingDao(): FaceEmbeddingDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun attendanceAuditLogDao(): AttendanceAuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "face_attendance_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
