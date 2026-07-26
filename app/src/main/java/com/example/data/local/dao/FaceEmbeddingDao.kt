package com.example.data.local.dao

import androidx.room.*
import com.example.data.local.entity.FaceEmbedding
import kotlinx.coroutines.flow.Flow

@Dao
interface FaceEmbeddingDao {
    @Query("SELECT * FROM face_embeddings WHERE employeeId = :employeeId")
    suspend fun getEmbeddingsForEmployee(employeeId: Long): List<FaceEmbedding>

    @Query("SELECT fe.* FROM face_embeddings fe INNER JOIN employees e ON fe.employeeId = e.id WHERE e.isActive = 1")
    suspend fun getAllActiveEmbeddingsList(): List<FaceEmbedding>

    @Query("SELECT fe.* FROM face_embeddings fe INNER JOIN employees e ON fe.employeeId = e.id WHERE e.isActive = 1")
    fun getAllActiveEmbeddingsFlow(): Flow<List<FaceEmbedding>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmbedding(embedding: FaceEmbedding): Long

    @Query("DELETE FROM face_embeddings WHERE employeeId = :employeeId")
    suspend fun deleteEmbeddingsForEmployee(employeeId: Long)

    @Delete
    suspend fun deleteEmbedding(embedding: FaceEmbedding)

    @Query("SELECT COUNT(DISTINCT employeeId) FROM face_embeddings")
    fun getRegisteredFaceCount(): Flow<Int>
}
