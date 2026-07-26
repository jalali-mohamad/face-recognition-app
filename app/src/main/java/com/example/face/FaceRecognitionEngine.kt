package com.example.face

import android.graphics.Rect

data class DetectedFace(
    val bounds: Rect,
    val landmarks: List<Pair<Float, Float>>,
    val pitch: Float = 0f,
    val yaw: Float = 0f,
    val roll: Float = 0f,
    val qualityScore: Float = 1.0f
)

interface FaceRecognitionEngine {
    suspend fun initialize()
    suspend fun detectFaces(bitmap: android.graphics.Bitmap): List<DetectedFace>
    suspend fun generateEmbedding(bitmap: android.graphics.Bitmap, face: DetectedFace): ByteArray
    fun compareFaces(embedding1: ByteArray, embedding2: ByteArray): Float
    suspend fun registerFace(bitmap: android.graphics.Bitmap, face: DetectedFace): ByteArray
    suspend fun identifyFace(
        embedding: ByteArray,
        registeredEmbeddings: List<Pair<Long, ByteArray>>,
        threshold: Float = 0.78f
    ): Long?
}
