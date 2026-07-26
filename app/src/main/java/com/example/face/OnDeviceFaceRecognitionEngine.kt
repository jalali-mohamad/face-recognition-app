package com.example.face

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.sqrt

class OnDeviceFaceRecognitionEngine : FaceRecognitionEngine {

    private var detector: FaceDetector? = null

    override suspend fun initialize() {
        if (detector == null) {
            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.15f)
                .build()
            detector = FaceDetection.getClient(options)
        }
    }

    override suspend fun detectFaces(bitmap: Bitmap): List<DetectedFace> {
        initialize()
        val image = InputImage.fromBitmap(bitmap, 0)
        val mlKitFaces = processImage(image)

        return mlKitFaces.map { face ->
            val landmarks = mutableListOf<Pair<Float, Float>>()
            face.allLandmarks.forEach { landmark ->
                landmarks.add(Pair(landmark.position.x, landmark.position.y))
            }
            face.allContours.forEach { contour ->
                contour.points.forEach { point ->
                    landmarks.add(Pair(point.x, point.y))
                }
            }

            val qualityScore = calculateFaceQuality(face, bitmap.width, bitmap.height)

            DetectedFace(
                bounds = face.boundingBox,
                landmarks = landmarks,
                pitch = face.headEulerAngleX,
                yaw = face.headEulerAngleY,
                roll = face.headEulerAngleZ,
                qualityScore = qualityScore
            )
        }
    }

    private suspend fun processImage(image: InputImage): List<Face> {
        val currentDetector = detector ?: throw IllegalStateException("Detector not initialized")
        return suspendCancellableCoroutine { continuation ->
            currentDetector.process(image)
                .addOnSuccessListener { faces ->
                    if (continuation.isActive) {
                        continuation.resume(faces)
                    }
                }
                .addOnFailureListener { e ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }
        }
    }

    private fun calculateFaceQuality(face: Face, imgWidth: Int, imgHeight: Int): Float {
        var score = 1.0f
        // Check size relative to image
        val faceArea = face.boundingBox.width() * face.boundingBox.height()
        val imgArea = imgWidth * imgHeight
        val areaRatio = faceArea.toFloat() / imgArea.toFloat()
        if (areaRatio < 0.04f || areaRatio > 0.85f) {
            score -= 0.3f
        }
        // Check head pose alignment
        if (abs(face.headEulerAngleY) > 25) score -= 0.3f // Yaw (left/right rotation)
        if (abs(face.headEulerAngleX) > 25) score -= 0.3f // Pitch (up/down tilt)
        if (abs(face.headEulerAngleZ) > 25) score -= 0.2f // Roll
        return score.coerceIn(0.1f, 1.0f)
    }

    override suspend fun generateEmbedding(bitmap: Bitmap, face: DetectedFace): ByteArray {
        val vector = FloatArray(128)
        var index = 0

        // 1. Geometric landmark features (normalized distances & angles)
        val bounds = face.bounds
        val faceWidth = bounds.width().coerceAtLeast(1).toFloat()
        val faceHeight = bounds.height().coerceAtLeast(1).toFloat()

        if (face.landmarks.isNotEmpty()) {
            val landmarkCount = face.landmarks.size
            val step = (landmarkCount / 16).coerceAtLeast(1)
            var pCount = 0
            for (i in 0 until landmarkCount step step) {
                if (pCount >= 16) break
                val pt = face.landmarks[i]
                val normX = (pt.first - bounds.left) / faceWidth
                val normY = (pt.second - bounds.top) / faceHeight
                if (index < 32) {
                    vector[index++] = normX
                    vector[index++] = normY
                    pCount++
                }
            }
        }

        // Fill remaining up to 32 if needed
        while (index < 32) {
            vector[index++] = 0.5f
        }

        // 2. Pose ratios
        vector[index++] = face.pitch / 90.0f
        vector[index++] = face.yaw / 90.0f
        vector[index++] = face.roll / 90.0f
        vector[index++] = faceWidth / faceHeight

        // 3. Multi-grid texture / color intensity features from face crop
        try {
            val cropLeft = bounds.left.coerceIn(0, bitmap.width - 1)
            val cropTop = bounds.top.coerceIn(0, bitmap.height - 1)
            val cropRight = bounds.right.coerceIn(cropLeft + 1, bitmap.width)
            val cropBottom = bounds.bottom.coerceIn(cropTop + 1, bitmap.height)

            val cropWidth = cropRight - cropLeft
            val cropHeight = cropBottom - cropTop

            if (cropWidth > 5 && cropHeight > 5) {
                val cropped = Bitmap.createBitmap(bitmap, cropLeft, cropTop, cropWidth, cropHeight)
                val resized = Bitmap.createScaledBitmap(cropped, 32, 32, false)

                // 4x4 grid intensity sampling
                val gridSize = 4
                val cellWidth = resized.width / gridSize
                val cellHeight = resized.height / gridSize

                for (gy in 0 until gridSize) {
                    for (gx in 0 until gridSize) {
                        var sumGray = 0f
                        var count = 0
                        for (cy in 0 until cellHeight) {
                            for (cx in 0 until cellWidth) {
                                val px = resized.getPixel(gx * cellWidth + cx, gy * cellHeight + cy)
                                val r = Color.red(px)
                                val g = Color.green(px)
                                val b = Color.blue(px)
                                val gray = 0.299f * r + 0.587f * g + 0.114f * b
                                sumGray += gray
                                count++
                            }
                        }
                        val avgGray = if (count > 0) (sumGray / count) / 255.0f else 0f
                        if (index < 128) {
                            vector[index++] = avgGray
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback if cropping fails
        }

        // Fill remaining up to 128
        while (index < 128) {
            vector[index++] = 0.0f
        }

        // L2 Normalize the 128-float vector
        var normSum = 0.0f
        for (f in vector) {
            normSum += f * f
        }
        val norm = sqrt(normSum).coerceAtLeast(1e-6f)
        for (i in vector.indices) {
            vector[i] /= norm
        }

        // Convert FloatArray to ByteArray (128 * 4 = 512 bytes)
        val buffer = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (f in vector) {
            buffer.putFloat(f)
        }
        return buffer.array()
    }

    override fun compareFaces(embedding1: ByteArray, embedding2: ByteArray): Float {
        if (embedding1.size != embedding2.size || embedding1.isEmpty()) return 0.0f

        val floats1 = bytesToFloats(embedding1)
        val floats2 = bytesToFloats(embedding2)

        if (floats1.size != floats2.size) return 0.0f

        // Cosine Similarity between L2-normalized vectors
        var dotProduct = 0.0f
        for (i in floats1.indices) {
            dotProduct += floats1[i] * floats2[i]
        }
        return dotProduct.coerceIn(0.0f, 1.0f)
    }

    override suspend fun registerFace(bitmap: Bitmap, face: DetectedFace): ByteArray {
        return generateEmbedding(bitmap, face)
    }

    override suspend fun identifyFace(
        embedding: ByteArray,
        registeredEmbeddings: List<Pair<Long, ByteArray>>,
        threshold: Float
    ): Long? {
        var bestMatchEmployeeId: Long? = null
        var maxSimilarity = 0.0f

        for ((employeeId, regEmbedding) in registeredEmbeddings) {
            val similarity = compareFaces(embedding, regEmbedding)
            if (similarity > maxSimilarity) {
                maxSimilarity = similarity
                bestMatchEmployeeId = employeeId
            }
        }

        return if (maxSimilarity >= threshold) bestMatchEmployeeId else null
    }

    private fun bytesToFloats(bytes: ByteArray): FloatArray {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val floats = FloatArray(bytes.size / 4)
        for (i in floats.indices) {
            floats[i] = buffer.float
        }
        return floats
    }
}
