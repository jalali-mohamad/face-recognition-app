package com.example.presentation.face_registration

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.face.FaceRecognitionEngine
import com.example.repository.AttendanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RegistrationStep(val title: String, val instruction: String) {
    LOOK_CENTER("مرحله ۱ از ۵", "مستقیم به دوربین نگاه کنید"),
    TURN_LEFT("مرحله ۲ از ۵", "کمی سر خود را به چپ بچرخانید"),
    TURN_RIGHT("مرحله ۳ از ۵", "کمی سر خود را به راست بچرخانید"),
    LOOK_UP("مرحله ۴ از ۵", "کمی به بالا نگاه کنید"),
    LOOK_DOWN("مرحله ۵ از ۵", "کمی به پایین نگاه کنید"),
    PROCESSING("در حال ذخیره‌سازی", "در حال پردازش داده‌های چهره..."),
    SUCCESS("ثبت چهره موفق", "اطلاعات و چهره کارمند با موفقیت ثبت شد"),
    ERROR("خطا در ثبت", "ثبت چهره ناموفق بود")
}

data class FaceRegistrationUiState(
    val firstName: String = "",
    val lastName: String = "",
    val employeeIdToUpdate: Long? = null,
    val currentStep: RegistrationStep = RegistrationStep.LOOK_CENTER,
    val isCameraActive: Boolean = false,
    val samplesCaptured: Int = 0,
    val totalSamplesNeeded: Int = 5,
    val feedbackMessage: String = "",
    val errorMessage: String? = null,
    val isProcessing: Boolean = false,
    val registrationComplete: Boolean = false
)

class FaceRegistrationViewModel(
    private val repository: AttendanceRepository,
    private val faceEngine: FaceRecognitionEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(FaceRegistrationUiState())
    val uiState: StateFlow<FaceRegistrationUiState> = _uiState.asStateFlow()

    private val capturedEmbeddings = mutableListOf<ByteArray>()
    private var isAnalyzingFrame = false

    fun onFirstNameChange(name: String) {
        _uiState.value = _uiState.value.copy(firstName = name, errorMessage = null)
    }

    fun onLastNameChange(name: String) {
        _uiState.value = _uiState.value.copy(lastName = name, errorMessage = null)
    }

    fun initForExistingEmployee(employeeId: Long, firstName: String, lastName: String) {
        _uiState.value = FaceRegistrationUiState(
            firstName = firstName,
            lastName = lastName,
            employeeIdToUpdate = employeeId
        )
    }

    fun startFaceCapture() {
        val firstName = _uiState.value.firstName.trim()
        val lastName = _uiState.value.lastName.trim()

        if (firstName.isBlank() || lastName.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "لطفاً نام و نام خانوادگی را وارد کنید")
            return
        }

        capturedEmbeddings.clear()
        _uiState.value = _uiState.value.copy(
            isCameraActive = true,
            currentStep = RegistrationStep.LOOK_CENTER,
            samplesCaptured = 0,
            feedbackMessage = RegistrationStep.LOOK_CENTER.instruction,
            errorMessage = null
        )
    }

    fun onFrameCaptured(bitmap: Bitmap) {
        if (!uiState.value.isCameraActive || isAnalyzingFrame || uiState.value.isProcessing) return

        isAnalyzingFrame = true

        viewModelScope.launch {
            try {
                val faces = withContext(Dispatchers.Default) {
                    faceEngine.detectFaces(bitmap)
                }

                if (faces.isEmpty()) {
                    _uiState.value = _uiState.value.copy(feedbackMessage = "چهره‌ای در کادر یافت نشد")
                    isAnalyzingFrame = false
                    return@launch
                }

                if (faces.size > 1) {
                    _uiState.value = _uiState.value.copy(feedbackMessage = "چند چهره همزمان مشاهده شد. فقط یک نفر باشد")
                    isAnalyzingFrame = false
                    return@launch
                }

                val face = faces.first()
                if (face.qualityScore < 0.35f) {
                    _uiState.value = _uiState.value.copy(feedbackMessage = "نور محیط را بهتر کرده و نزدیک‌تر شوید")
                    isAnalyzingFrame = false
                    return@launch
                }

                val currentStep = _uiState.value.currentStep
                val isPoseValid = when (currentStep) {
                    RegistrationStep.LOOK_CENTER -> Math.abs(face.yaw) < 15 && Math.abs(face.pitch) < 15
                    RegistrationStep.TURN_LEFT -> face.yaw > 8
                    RegistrationStep.TURN_RIGHT -> face.yaw < -8
                    RegistrationStep.LOOK_UP -> face.pitch > 8
                    RegistrationStep.LOOK_DOWN -> face.pitch < -8
                    else -> true
                }

                if (isPoseValid) {
                    val embedding = withContext(Dispatchers.Default) {
                        faceEngine.generateEmbedding(bitmap, face)
                    }

                    // Perform immediate duplicate check on first captured face sample
                    val activeEmbeddings = repository.getAllActiveEmbeddings()
                    val existingEmployeeIdToUpdate = _uiState.value.employeeIdToUpdate
                    for ((empId, existingBytes) in activeEmbeddings) {
                        if (existingEmployeeIdToUpdate != null && empId == existingEmployeeIdToUpdate) {
                            continue
                        }
                        val similarity = faceEngine.compareFaces(embedding, existingBytes)
                        if (similarity >= 0.72f) {
                            val existingEmp = repository.getEmployeeById(empId)
                            val empName = existingEmp?.displayName ?: "دیگری"
                            _uiState.value = _uiState.value.copy(
                                isCameraActive = false,
                                isProcessing = false,
                                currentStep = RegistrationStep.ERROR,
                                errorMessage = "این چهره قبلاً برای کارمند «$empName» ثبت شده است!"
                            )
                            return@launch
                        }
                    }

                    kotlinx.coroutines.delay(350L)
                    capturedEmbeddings.add(embedding)

                    val newCount = capturedEmbeddings.size
                    val nextStep = when (newCount) {
                        1 -> RegistrationStep.TURN_LEFT
                        2 -> RegistrationStep.TURN_RIGHT
                        3 -> RegistrationStep.LOOK_UP
                        4 -> RegistrationStep.LOOK_DOWN
                        else -> RegistrationStep.PROCESSING
                    }

                    _uiState.value = _uiState.value.copy(
                        samplesCaptured = newCount,
                        currentStep = nextStep,
                        feedbackMessage = nextStep.instruction
                    )

                    if (newCount >= 5) {
                        completeFaceRegistration()
                    }
                } else {
                    _uiState.value = _uiState.value.copy(feedbackMessage = currentStep.instruction)
                }

            } catch (_: Exception) {
            } finally {
                isAnalyzingFrame = false
            }
        }
    }

    private suspend fun completeFaceRegistration() {
        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            currentStep = RegistrationStep.PROCESSING,
            feedbackMessage = "در حال ترکیب داده‌های چهره و ذخیره‌سازی..."
        )

        try {
            val representative = withContext(Dispatchers.Default) {
                averageEmbeddings(capturedEmbeddings)
            }

            val activeEmbeddings = repository.getAllActiveEmbeddings()
            val existingEmployeeIdToUpdate = _uiState.value.employeeIdToUpdate

            for ((empId, existingBytes) in activeEmbeddings) {
                if (existingEmployeeIdToUpdate != null && empId == existingEmployeeIdToUpdate) {
                    continue
                }
                val similarity = faceEngine.compareFaces(representative, existingBytes)
                if (similarity >= 0.72f) {
                    val existingEmp = repository.getEmployeeById(empId)
                    val empName = existingEmp?.displayName ?: "دیگری"
                    _uiState.value = _uiState.value.copy(
                        isProcessing = false,
                        isCameraActive = false,
                        currentStep = RegistrationStep.ERROR,
                        errorMessage = "این چهره قبلاً برای کارمند «$empName» ثبت شده است!"
                    )
                    return
                }
            }

            val targetEmployeeId = existingEmployeeIdToUpdate ?: repository.insertEmployee(
                firstName = _uiState.value.firstName,
                lastName = _uiState.value.lastName
            )

            if (existingEmployeeIdToUpdate != null) {
                val emp = repository.getEmployeeById(existingEmployeeIdToUpdate)
                if (emp != null) {
                    repository.updateEmployee(
                        emp.copy(
                            firstName = _uiState.value.firstName.trim(),
                            lastName = _uiState.value.lastName.trim()
                        )
                    )
                }
            }

            repository.saveFaceEmbedding(targetEmployeeId, representative)

            _uiState.value = _uiState.value.copy(
                isProcessing = false,
                isCameraActive = false,
                registrationComplete = true,
                currentStep = RegistrationStep.SUCCESS,
                feedbackMessage = "ثبت کارمند و چهره با موفقیت انجام شد"
            )

        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                isProcessing = false,
                isCameraActive = false,
                currentStep = RegistrationStep.ERROR,
                errorMessage = "خطا در ذخیره‌سازی: ${e.message}"
            )
        }
    }

    private fun averageEmbeddings(list: List<ByteArray>): ByteArray {
        if (list.isEmpty()) return ByteArray(0)
        val numFloats = list.first().size / 4
        val sums = FloatArray(numFloats)

        for (bytes in list) {
            val buffer = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until numFloats) {
                sums[i] += buffer.float
            }
        }

        val avg = FloatArray(numFloats) { i -> sums[i] / list.size }

        var normSum = 0f
        for (f in avg) normSum += f * f
        val norm = kotlin.math.sqrt(normSum).coerceAtLeast(1e-6f)
        for (i in avg.indices) avg[i] /= norm

        val resultBuffer = java.nio.ByteBuffer.allocate(numFloats * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for (f in avg) resultBuffer.putFloat(f)

        return resultBuffer.array()
    }

    fun resetRegistration() {
        _uiState.value = FaceRegistrationUiState()
        capturedEmbeddings.clear()
    }
}
