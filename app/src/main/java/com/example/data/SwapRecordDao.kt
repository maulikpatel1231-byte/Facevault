package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SwapRecordDao {
    @Query("SELECT * FROM swap_records ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SwapRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: SwapRecordEntity): Long

    @Query("UPDATE swap_records SET outputPath = :outputPath, blendAmount = :blendAmount, toneMatch = :toneMatch, featherAmount = :featherAmount, fileSizeBytes = :fileSizeBytes WHERE id = :id")
    suspend fun updateOutput(
        id: Long,
        outputPath: String,
        blendAmount: Float,
        toneMatch: Float,
        featherAmount: Float,
        fileSizeBytes: Long,
    )

    @Query("DELETE FROM swap_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM swap_records")
    suspend fun deleteAll()
}
