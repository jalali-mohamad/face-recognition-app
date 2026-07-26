package com.example.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.util.PdfExportUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

enum class BackupInterval(val label: String, val days: Int) {
    EVERY_1_WEEK("هر ۱ هفته", 7),
    EVERY_2_WEEKS("هر ۲ هفته", 14),
    EVERY_1_MONTH("هر ۱ ماه (۳۰ روز)", 30),
    EVERY_3_MONTHS("هر ۳ ماه (۹۰ روز)", 90),
    EVERY_6_MONTHS("هر ۶ ماه (۱۸۰ روز)", 180)
}

data class AppSettings(
    val recognitionThreshold: Float = 0.78f,
    val cooldownSeconds: Int = 10,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val cameraFacingFront: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val backupInterval: BackupInterval = BackupInterval.EVERY_1_MONTH,
    val lastBackupTimestamp: Long = 0L
)

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        val intervalDays = prefs.getInt(KEY_BACKUP_INTERVAL_DAYS, 30)
        val matchedInterval = BackupInterval.entries.find { it.days == intervalDays } ?: BackupInterval.EVERY_1_MONTH

        return AppSettings(
            recognitionThreshold = prefs.getFloat(KEY_THRESHOLD, 0.78f),
            cooldownSeconds = prefs.getInt(KEY_COOLDOWN, 10),
            soundEnabled = prefs.getBoolean(KEY_SOUND, true),
            vibrationEnabled = prefs.getBoolean(KEY_VIBRATION, true),
            cameraFacingFront = prefs.getBoolean(KEY_CAMERA_FACING, true),
            autoBackupEnabled = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, false),
            backupInterval = matchedInterval,
            lastBackupTimestamp = prefs.getLong(KEY_LAST_BACKUP_TIMESTAMP, 0L)
        )
    }

    fun getSettings(): AppSettings {
        return loadSettings()
    }

    fun saveSettings(newSettings: AppSettings) {
        prefs.edit()
            .putFloat(KEY_THRESHOLD, newSettings.recognitionThreshold)
            .putInt(KEY_COOLDOWN, newSettings.cooldownSeconds)
            .putBoolean(KEY_SOUND, newSettings.soundEnabled)
            .putBoolean(KEY_VIBRATION, newSettings.vibrationEnabled)
            .putBoolean(KEY_CAMERA_FACING, newSettings.cameraFacingFront)
            .putBoolean(KEY_AUTO_BACKUP_ENABLED, newSettings.autoBackupEnabled)
            .putInt(KEY_BACKUP_INTERVAL_DAYS, newSettings.backupInterval.days)
            .putLong(KEY_LAST_BACKUP_TIMESTAMP, newSettings.lastBackupTimestamp)
            .commit()

        _settings.value = newSettings
    }

    suspend fun executeBackupAndCleanup(
        context: Context,
        attendanceRepository: AttendanceRepository
    ): String {
        val records = attendanceRepository.getAllAttendanceWithEmployee().first()
        if (records.isEmpty()) {
            return "هیچ رکورد ترردی برای بک‌آپ وجود ندارد."
        }

        val pdfTitle = "بک‌آپ خودکار دوره ای (${_settings.value.backupInterval.label})"
        val fileName = "Auto_Backup_Attendance_${System.currentTimeMillis()}"
        val pdfFile = PdfExportUtils.exportAttendanceToPdf(context, records, pdfTitle, fileName)

        // Clear all attendance records from database
        attendanceRepository.clearAllAttendanceRecords()

        // Update last backup timestamp
        val updated = _settings.value.copy(lastBackupTimestamp = System.currentTimeMillis())
        saveSettings(updated)

        return "بک‌آپ خودکار با موفقیت انجام شد و در پوشه Downloads ذخیره گردید (${pdfFile.name}). سوابق تردد قبلی پاک‌سازی شدند."
    }

    suspend fun checkAndRunAutoBackupIfDue(
        context: Context,
        attendanceRepository: AttendanceRepository
    ): String? {
        val current = _settings.value
        if (!current.autoBackupEnabled) return null

        val intervalMillis = current.backupInterval.days * 24 * 60 * 60 * 1000L
        val now = System.currentTimeMillis()

        if (current.lastBackupTimestamp == 0L || (now - current.lastBackupTimestamp) >= intervalMillis) {
            return executeBackupAndCleanup(context, attendanceRepository)
        }
        return null
    }

    fun resetToDefaults() {
        val defaultSettings = AppSettings()
        saveSettings(defaultSettings)
    }

    companion object {
        private const val KEY_THRESHOLD = "key_recognition_threshold"
        private const val KEY_COOLDOWN = "key_cooldown_seconds"
        private const val KEY_SOUND = "key_sound_enabled"
        private const val KEY_VIBRATION = "key_vibration_enabled"
        private const val KEY_CAMERA_FACING = "key_camera_facing"
        private const val KEY_AUTO_BACKUP_ENABLED = "key_auto_backup_enabled"
        private const val KEY_BACKUP_INTERVAL_DAYS = "key_backup_interval_days"
        private const val KEY_LAST_BACKUP_TIMESTAMP = "key_last_backup_timestamp"
    }
}
