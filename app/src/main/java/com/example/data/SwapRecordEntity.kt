package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "swap_records")
data class SwapRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: String, // "TWO_PHOTO" or "GROUP_SWAP"
    val outputPath: String,
    val originalPath: String,
    val blendAmount: Float,
    val toneMatch: Float,
    val featherAmount: Float,
    val fileSizeBytes: Long,
    val processingTimeMs: Long,
    val createdAt: Long = System.currentTimeMillis(),
)
