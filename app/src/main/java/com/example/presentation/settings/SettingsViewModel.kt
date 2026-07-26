package com.example.presentation.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.repository.AppSettings
import com.example.repository.AttendanceRepository
import com.example.repository.BackupInterval
import com.example.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val threshold: Float = 0.78f,
    val cooldownSeconds: Float = 10f,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val cameraFacingFront: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val backupInterval: BackupInterval = BackupInterval.EVERY_1_MONTH,
    val lastBackupTimestamp: Long = 0L,
    val isSavedSuccess: Boolean = false,
    val userMessage: String? = null
)

class SettingsViewModel(
    private val repository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadCurrentSettings()
    }

    private fun loadCurrentSettings() {
        val current = repository.getSettings()
        _uiState.value = SettingsUiState(
            threshold = current.recognitionThreshold,
            cooldownSeconds = current.cooldownSeconds.toFloat(),
            soundEnabled = current.soundEnabled,
            vibrationEnabled = current.vibrationEnabled,
            cameraFacingFront = current.cameraFacingFront,
            autoBackupEnabled = current.autoBackupEnabled,
            backupInterval = current.backupInterval,
            lastBackupTimestamp = current.lastBackupTimestamp
        )
    }

    private fun autoSave(state: SettingsUiState) {
        val newSettings = AppSettings(
            recognitionThreshold = state.threshold,
            cooldownSeconds = state.cooldownSeconds.toInt(),
            soundEnabled = state.soundEnabled,
            vibrationEnabled = state.vibrationEnabled,
            cameraFacingFront = state.cameraFacingFront,
            autoBackupEnabled = state.autoBackupEnabled,
            backupInterval = state.backupInterval,
            lastBackupTimestamp = state.lastBackupTimestamp
        )
        repository.saveSettings(newSettings)
    }

    fun updateThreshold(value: Float) {
        val newState = _uiState.value.copy(threshold = value, isSavedSuccess = false)
        _uiState.value = newState
        autoSave(newState)
    }

    fun updateCooldownSeconds(value: Float) {
        val newState = _uiState.value.copy(cooldownSeconds = value, isSavedSuccess = false)
        _uiState.value = newState
        autoSave(newState)
    }

    fun updateSoundEnabled(enabled: Boolean) {
        val newState = _uiState.value.copy(soundEnabled = enabled, isSavedSuccess = false)
        _uiState.value = newState
        autoSave(newState)
    }

    fun updateVibrationEnabled(enabled: Boolean) {
        val newState = _uiState.value.copy(vibrationEnabled = enabled, isSavedSuccess = false)
        _uiState.value = newState
        autoSave(newState)
    }

    fun updateCameraFacing(isFront: Boolean) {
        val newState = _uiState.value.copy(cameraFacingFront = isFront, isSavedSuccess = false)
        _uiState.value = newState
        autoSave(newState)
    }

    fun updateAutoBackupEnabled(enabled: Boolean) {
        val newState = _uiState.value.copy(autoBackupEnabled = enabled, isSavedSuccess = false)
        _uiState.value = newState
        autoSave(newState)
    }

    fun updateBackupInterval(interval: BackupInterval) {
        val newState = _uiState.value.copy(backupInterval = interval, isSavedSuccess = false)
        _uiState.value = newState
        autoSave(newState)
    }

    fun saveSettings() {
        val state = _uiState.value
        val newSettings = AppSettings(
            recognitionThreshold = state.threshold,
            cooldownSeconds = state.cooldownSeconds.toInt(),
            soundEnabled = state.soundEnabled,
            vibrationEnabled = state.vibrationEnabled,
            cameraFacingFront = state.cameraFacingFront,
            autoBackupEnabled = state.autoBackupEnabled,
            backupInterval = state.backupInterval,
            lastBackupTimestamp = state.lastBackupTimestamp
        )
        repository.saveSettings(newSettings)
        _uiState.value = state.copy(
            isSavedSuccess = true,
            userMessage = "تنظیمات با موفقیت ذخیره شدند"
        )
    }

    fun triggerManualBackupNow(context: Context, attendanceRepository: AttendanceRepository) {
        viewModelScope.launch {
            val resultMsg = repository.executeBackupAndCleanup(context, attendanceRepository)
            loadCurrentSettings()
            _uiState.value = _uiState.value.copy(
                userMessage = resultMsg
            )
        }
    }

    fun checkAutoBackupOnStart(context: Context, attendanceRepository: AttendanceRepository) {
        viewModelScope.launch {
            val msg = repository.checkAndRunAutoBackupIfDue(context, attendanceRepository)
            if (msg != null) {
                loadCurrentSettings()
                _uiState.value = _uiState.value.copy(userMessage = msg)
            }
        }
    }

    fun resetToDefaults() {
        repository.resetToDefaults()
        loadCurrentSettings()
        _uiState.value = _uiState.value.copy(
            isSavedSuccess = true,
            userMessage = "تنظیمات به حالت پیش‌فرض بازگردانده شدند"
        )
    }

    fun clearUserMessage() {
        _uiState.value = _uiState.value.copy(userMessage = null, isSavedSuccess = false)
    }
}
