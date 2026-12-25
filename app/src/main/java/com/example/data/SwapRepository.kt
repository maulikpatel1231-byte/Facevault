package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class LocalStorageStats(
    val savedSwapsBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val savedCount: Int = 0,
)

class SwapRepository(
    private val context: Context,
    private val dao: SwapRecordDao,
) {
    val swapsDir: File
        get() = File(context.filesDir, "swaps").apply { if (!exists()) mkdirs() }

    val capturesDir: File
        get() = File(context.cacheDir, "captures").apply { if (!exists()) mkdirs() }

    val sharesDir: File
        get() = File(context.cacheDir, "shares").apply { if (!exists()) mkdirs() }

    fun observeRecords(): Flow<List<SwapRecordEntity>> = dao.observeAll()

    suspend fun saveNewSwap(
        title: String,
        mode: String,
        outputBitmap: Bitmap,
        originalBitmap: Bitmap,
        blendAmount: Float,
        toneMatch: Float,
        featherAmount: Float,
        processingTimeMs: Long,
    ): SwapRecordEntity = withContext(Dispatchers.IO) {
        val stamp = UUID.randomUUID().toString().take(10)
        val outFile = File(swapsDir, "swap_$stamp.jpg")
        val origFile = File(swapsDir, "orig_$stamp.jpg")

        FileOutputStream(outFile).use { stream ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
        }
        FileOutputStream(origFile).use { stream ->
            originalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        }

        val entity = SwapRecordEntity(
            title = title,
            mode = mode,
            outputPath = outFile.absolutePath,
            originalPath = origFile.absolutePath,
            blendAmount = blendAmount,
            toneMatch = toneMatch,
            featherAmount = featherAmount,
            fileSizeBytes = outFile.length() + origFile.length(),
            processingTimeMs = processingTimeMs,
        )
        val rowId = dao.insert(entity)
        entity.copy(id = rowId)
    }

    suspend fun overwriteSwapOutput(
        record: SwapRecordEntity,
        outputBitmap: Bitmap,
        blendAmount: Float,
        toneMatch: Float,
        featherAmount: Float,
    ): SwapRecordEntity = withContext(Dispatchers.IO) {
        val outFile = File(record.outputPath)
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { stream ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
        }
        val origSize = File(record.originalPath).takeIf { it.exists() }?.length() ?: 0L
        val totalSize = outFile.length() + origSize
        dao.updateOutput(
            id = record.id,
            outputPath = outFile.absolutePath,
            blendAmount = blendAmount,
            toneMatch = toneMatch,
            featherAmount = featherAmount,
            fileSizeBytes = totalSize,
        )
        record.copy(
            blendAmount = blendAmount,
            toneMatch = toneMatch,
            featherAmount = featherAmount,
            fileSizeBytes = totalSize,
        )
    }

    suspend fun deleteRecord(record: SwapRecordEntity) = withContext(Dispatchers.IO) {
        File(record.outputPath).delete()
        File(record.originalPath).delete()
        dao.deleteById(record.id)
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        val before = folderSizeBytes(capturesDir) + folderSizeBytes(sharesDir)
        capturesDir.listFiles()?.forEach { it.delete() }
        sharesDir.listFiles()?.forEach { it.delete() }
        before
    }

    suspend fun shredAllLocalData() = withContext(Dispatchers.IO) {
        swapsDir.listFiles()?.forEach { it.delete() }
        capturesDir.listFiles()?.forEach { it.delete() }
        sharesDir.listFiles()?.forEach { it.delete() }
        dao.deleteAll()
    }

    suspend fun computeStorageStats(recordCount: Int): LocalStorageStats = withContext(Dispatchers.IO) {
        LocalStorageStats(
            savedSwapsBytes = folderSizeBytes(swapsDir),
            tempCacheBytes = folderSizeBytes(capturesDir) + folderSizeBytes(sharesDir),
            savedCount = recordCount,
        )
    }

    fun createCameraCaptureUri(): Uri {
        val file = File(capturesDir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    suspend fun createShareIntent(bitmap: Bitmap): Intent = withContext(Dispatchers.IO) {
        val shareFile = File(sharesDir, "facevault_share_${System.currentTimeMillis()}.jpg")
        FileOutputStream(shareFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile,
        )
        Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun exportToDeviceGallery(bitmap: Bitmap): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val filename = "FaceVault_$timestamp.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FaceVault")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore returned null URI")
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)) {
                    error("JPEG compression failed")
                }
            } ?: error("Failed to open output stream")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    private fun folderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
