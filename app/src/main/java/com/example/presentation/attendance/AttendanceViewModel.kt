package com.example.presentation.attendance

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.face.FaceRecognitionEngine
import com.example.repository.AttendanceRepository
import com.example.repository.RecognitionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import com.example.repository.AppSettings
import com.example.repository.SettingsRepository

data class LiveAttendanceUiState(
    val isScanning: Boolean = true,
    val isFaceDetected: Boolean = false,
    val faceCount: Int = 0,
    val lastResult: RecognitionResult? = null,
    val isProcessingFrame: Boolean = false,
    val currentPromptMessage: String = "به دوربین نگاه کنید"
)

class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val faceEngine: FaceRecognitionEngine,
    private val settingsRepository: SettingsRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveAttendanceUiState())
    val uiState: StateFlow<LiveAttendanceUiState> = _uiState.asStateFlow()

    private var lastProcessTimestamp = 0L
    private val processIntervalMillis = 600L

    fun onFrameCaptured(bitmap: Bitmap) {
        val now = System.currentTimeMillis()
        if (_uiState.value.isProcessingFrame || (now - lastProcessTimestamp < processIntervalMillis)) {
            return
        }

        lastProcessTimestamp = now
        _uiState.value = _uiState.value.copy(isProcessingFrame = true)

        viewModelScope.launch {
            try {
                val faces = withContext(Dispatchers.Default) {
                    faceEngine.detectFaces(bitmap)
                }

                if (faces.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isFaceDetected = false,
                        faceCount = 0,
                        isProcessingFrame = false,
                        currentPromptMessage = "به دوربین نگاه کنید"
                    )
                    return@launch
                }

                if (faces.size > 1) {
                    _uiState.value = _uiState.value.copy(
                        isFaceDetected = true,
                        faceCount = faces.size,
                        isProcessingFrame = false,
                        currentPromptMessage = "چند چهره همزمان مشاهده شد",
                        lastResult = RecognitionResult.Error("لطفاً فقط یک نفر در مقابل دوربین قرار گیرد")
                    )
                    return@launch
                }

                val detectedFace = faces.first()
                if (detectedFace.qualityScore < 0.35f) {
                    _uiState.value = _uiState.value.copy(
                        isFaceDetected = true,
                        faceCount = 1,
                        isProcessingFrame = false,
                        currentPromptMessage = "به دوربین مستقیم نگاه کنید"
                    )
                    return@launch
                }

                // Generate embedding
                val embedding = withContext(Dispatchers.Default) {
                    faceEngine.generateEmbedding(bitmap, detectedFace)
                }

                // Compare with active registered embeddings
                val registeredEmbeddings = repository.getAllActiveEmbeddings()
                if (registeredEmbeddings.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isFaceDetected = true,
                        faceCount = 1,
                        lastResult = RecognitionResult.Error("هیچ کارمندی با چهره ثبت نشده است"),
                        currentPromptMessage = "هیچ کارمندی ثبت نشده است",
                        isProcessingFrame = false
                    )
                    return@launch
                }

                val currentSettings = settingsRepository?.getSettings()
                val activeThreshold = currentSettings?.recognitionThreshold ?: 0.78f
                val activeCooldown = currentSettings?.cooldownSeconds ?: 10

                val matchedEmployeeId = withContext(Dispatchers.Default) {
                    faceEngine.identifyFace(embedding, registeredEmbeddings, threshold = activeThreshold)
                }

                if (matchedEmployeeId != null) {
                    // Small delay for recognition visual feedback
                    kotlinx.coroutines.delay(500L)
                    val result = repository.processFaceRecognition(matchedEmployeeId, cooldownSeconds = activeCooldown)
                    _uiState.value = _uiState.value.copy(
                        isFaceDetected = true,
                        faceCount = 1,
                        lastResult = result,
                        currentPromptMessage = when (result) {
                            is RecognitionResult.CheckInSuccess -> "ورود با موفقیت ثبت شد"
                            is RecognitionResult.CheckOutSuccess -> "خروج با موفقیت ثبت شد"
                            is RecognitionResult.CooldownIgnored -> "تردد قبلاً ثبت شده است"
                            is RecognitionResult.Error -> result.message
                        },
                        isProcessingFrame = false
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isFaceDetected = true,
                        faceCount = 1,
                        lastResult = RecognitionResult.Error("چهره شناسایی نشد"),
                        currentPromptMessage = "کاربر ثبت نشده است",
                        isProcessingFrame = false
                    )
                }

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessingFrame = false,
                    currentPromptMessage = "در حال بررسی..."
                )
            }
        }
    }

    fun getSettings(): AppSettings {
        return settingsRepository?.getSettings() ?: AppSettings()
    }

    fun resetMessage() {
        _uiState.value = _uiState.value.copy(lastResult = null, currentPromptMessage = "به دوربین نگاه کنید")
    }
}
