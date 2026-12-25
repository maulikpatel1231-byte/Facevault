package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FaceVaultDatabase
import com.example.data.LocalStorageStats
import com.example.data.SamplePortraits
import com.example.data.SwapRecordEntity
import com.example.data.SwapRepository
import com.example.engine.DetectedFaceData
import com.example.engine.FaceSwapEngine
import com.example.engine.ImageDecoder
import com.example.engine.LocalFaceDetector
import com.example.engine.SwapMode
import com.example.engine.SwapParams
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    STUDIO,
    GALLERY,
    VAULT,
}

data class PortraitSlotState(
    val bitmap: Bitmap? = null,
    val label: String = "",
    val faces: List<DetectedFaceData> = emptyList(),
    val selectedFaceIndex: Int = 0,
    val isDetecting: Boolean = false,
) {
    val selectedFace: DetectedFaceData?
        get() = faces.getOrNull(selectedFaceIndex)
}

data class ActiveSwapResult(
    val record: SwapRecordEntity? = null,
    val mode: SwapMode = SwapMode.TWO_PHOTO,
    val originalBitmap: Bitmap,
    val swappedBitmap: Bitmap,
    val sourceBitmapForLiveEdit: Bitmap? = null,
    val sourceFaceForLiveEdit: DetectedFaceData? = null,
    val targetFaceForLiveEdit: DetectedFaceData? = null,
    val groupFaceA: DetectedFaceData? = null,
    val groupFaceB: DetectedFaceData? = null,
    val params: SwapParams = SwapParams(),
    val processingTimeMs: Long = 0L,
    val isUpdating: Boolean = false,
    val isSavedToGallery: Boolean = false,
) {
    val canLiveAdjust: Boolean
        get() = when (mode) {
            SwapMode.TWO_PHOTO -> sourceBitmapForLiveEdit != null && sourceFaceForLiveEdit != null && targetFaceForLiveEdit != null
            SwapMode.GROUP_SWAP -> groupFaceA != null && groupFaceB != null
        }
}

data class FaceVaultUiState(
    val activeTab: AppTab = AppTab.STUDIO,
    val swapMode: SwapMode = SwapMode.TWO_PHOTO,
    val sourceSlot: PortraitSlotState = PortraitSlotState(),
    val targetSlot: PortraitSlotState = PortraitSlotState(),
    val groupSlot: PortraitSlotState = PortraitSlotState(),
    val groupSelectedIndices: List<Int> = emptyList(),
    val isSwapping: Boolean = false,
    val activeResult: ActiveSwapResult? = null,
    val storageStats: LocalStorageStats = LocalStorageStats(),
)

sealed interface UiMessage {
    data class Info(val text: String) : UiMessage
    data class ShareReady(val intent: Intent) : UiMessage
}

class FaceVaultViewModel(application: Application) : AndroidViewModel(application) {
    private val database = FaceVaultDatabase.getInstance(application)
    private val repository = SwapRepository(application, database.swapRecordDao())
    private val detector = LocalFaceDetector()

    private val _uiState = MutableStateFlow(FaceVaultUiState())
    val uiState: StateFlow<FaceVaultUiState> = _uiState.asStateFlow()

    val savedRecords: StateFlow<List<SwapRecordEntity>> = repository.observeRecords()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val _messages = MutableSharedFlow<UiMessage>()
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    private var liveAdjustJob: Job? = null
    private var pendingCameraTarget: SlotKind? = null
    private var pendingCameraUri: Uri? = null

    init {
        preloadSampleStudio()
        viewModelScope.launch {
            savedRecords.collect { list ->
                val stats = repository.computeStorageStats(list.size)
                _uiState.update { it.copy(storageStats = stats) }
            }
        }
    }

    private fun preloadSampleStudio() {
        val sampleA = SamplePortraits.items[0]
        val sampleB = SamplePortraits.items[1]
        loadSampleDrawable(SlotKind.SOURCE, sampleA.drawableRes, sampleA.label)
        loadSampleDrawable(SlotKind.TARGET, sampleB.drawableRes, sampleB.label)
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.VAULT) {
            refreshStorageStats()
        }
    }

    fun setSwapMode(mode: SwapMode) {
        _uiState.update { it.copy(swapMode = mode) }
    }

    fun createCameraUriFor(slotKind: SlotKind): Uri {
        val uri = repository.createCameraCaptureUri()
        pendingCameraTarget = slotKind
        pendingCameraUri = uri
        return uri
    }

    fun onCameraCaptureResult(success: Boolean) {
        val slot = pendingCameraTarget
        val uri = pendingCameraUri
        pendingCameraTarget = null
        pendingCameraUri = null
        if (success && slot != null && uri != null) {
            loadFromUri(slot, uri, "Camera Photo")
        }
    }

    fun loadFromUri(slotKind: SlotKind, uri: Uri, label: String = "Selected Photo") {
        setSlotDetecting(slotKind, label)
        viewModelScope.launch {
            val bitmap = ImageDecoder.decodeFromUri(getApplication(), uri)
            if (bitmap == null) {
                emitMessage("Could not open selected image.")
                clearSlotDetecting(slotKind)
                return@launch
            }
            applyDecodedBitmap(slotKind, bitmap, label)
        }
    }

    fun loadSampleDrawable(slotKind: SlotKind, @DrawableRes drawableRes: Int, label: String) {
        setSlotDetecting(slotKind, label)
        viewModelScope.launch {
            val bitmap = ImageDecoder.decodeFromDrawable(getApplication(), drawableRes)
            if (bitmap == null) {
                clearSlotDetecting(slotKind)
                return@launch
            }
            applyDecodedBitmap(slotKind, bitmap, label)
        }
    }

    private suspend fun applyDecodedBitmap(slotKind: SlotKind, bitmap: Bitmap, label: String) {
        val faces = detector.detectFaces(bitmap)
        when (slotKind) {
            SlotKind.SOURCE -> _uiState.update {
                it.copy(
                    sourceSlot = PortraitSlotState(
                        bitmap = bitmap,
                        label = label,
                        faces = faces,
                        selectedFaceIndex = 0,
                        isDetecting = false,
                    )
                )
            }
            SlotKind.TARGET -> _uiState.update {
                it.copy(
                    targetSlot = PortraitSlotState(
                        bitmap = bitmap,
                        label = label,
                        faces = faces,
                        selectedFaceIndex = 0,
                        isDetecting = false,
                    )
                )
            }
            SlotKind.GROUP -> {
                val initialSelection = if (faces.size >= 2) listOf(0, 1) else if (faces.size == 1) listOf(0) else emptyList()
                _uiState.update {
                    it.copy(
                        groupSlot = PortraitSlotState(
                            bitmap = bitmap,
                            label = label,
                            faces = faces,
                            selectedFaceIndex = 0,
                            isDetecting = false,
                        ),
                        groupSelectedIndices = initialSelection,
                    )
                }
            }
        }
    }

    private fun setSlotDetecting(slotKind: SlotKind, label: String) {
        when (slotKind) {
            SlotKind.SOURCE -> _uiState.update { it.copy(sourceSlot = it.sourceSlot.copy(isDetecting = true, label = label)) }
            SlotKind.TARGET -> _uiState.update { it.copy(targetSlot = it.targetSlot.copy(isDetecting = true, label = label)) }
            SlotKind.GROUP -> _uiState.update { it.copy(groupSlot = it.groupSlot.copy(isDetecting = true, label = label)) }
        }
    }

    private fun clearSlotDetecting(slotKind: SlotKind) {
        when (slotKind) {
            SlotKind.SOURCE -> _uiState.update { it.copy(sourceSlot = it.sourceSlot.copy(isDetecting = false)) }
            SlotKind.TARGET -> _uiState.update { it.copy(targetSlot = it.targetSlot.copy(isDetecting = false)) }
            SlotKind.GROUP -> _uiState.update { it.copy(groupSlot = it.groupSlot.copy(isDetecting = false)) }
        }
    }

    fun flipSourceAndTarget() {
        _uiState.update {
            it.copy(
                sourceSlot = it.targetSlot,
                targetSlot = it.sourceSlot,
            )
        }
    }

    fun cycleSelectedFace(slotKind: SlotKind) {
        when (slotKind) {
            SlotKind.SOURCE -> _uiState.update { state ->
                val count = state.sourceSlot.faces.size
                if (count <= 1) state else state.copy(
                    sourceSlot = state.sourceSlot.copy(
                        selectedFaceIndex = (state.sourceSlot.selectedFaceIndex + 1) % count
                    )
                )
            }
            SlotKind.TARGET -> _uiState.update { state ->
                val count = state.targetSlot.faces.size
                if (count <= 1) state else state.copy(
                    targetSlot = state.targetSlot.copy(
                        selectedFaceIndex = (state.targetSlot.selectedFaceIndex + 1) % count
                    )
                )
            }
            SlotKind.GROUP -> Unit
        }
    }

    fun toggleGroupFaceSelection(faceIndex: Int) {
        _uiState.update { state ->
            val current = state.groupSelectedIndices.toMutableList()
            if (current.contains(faceIndex)) {
                current.remove(faceIndex)
            } else {
                if (current.size >= 2) {
                    current.removeAt(0)
                }
                current.add(faceIndex)
            }
            state.copy(groupSelectedIndices = current)
        }
    }

    fun performSwap() {
        val state = _uiState.value
        if (state.isSwapping) return

        when (state.swapMode) {
            SwapMode.TWO_PHOTO -> {
                val srcBmp = state.sourceSlot.bitmap
                val tgtBmp = state.targetSlot.bitmap
                val srcFace = state.sourceSlot.selectedFace
                val tgtFace = state.targetSlot.selectedFace

                if (srcBmp == null || srcFace == null) {
                    emitMessage("No face detected in the source photo. Try a clear front-facing portrait.")
                    return
                }
                if (tgtBmp == null || tgtFace == null) {
                    emitMessage("No face detected in the target photo. Try a clear front-facing portrait.")
                    return
                }

                viewModelScope.launch {
                    _uiState.update { it.copy(isSwapping = true) }
                    val start = SystemClock.elapsedRealtime()
                    val params = SwapParams()
                    val swapped = runCatching {
                        FaceSwapEngine.swapTwoPhotos(srcBmp, srcFace, tgtBmp, tgtFace, params)
                    }.getOrNull()
                    val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)

                    if (swapped == null) {
                        _uiState.update { it.copy(isSwapping = false) }
                        emitMessage("Could not process swap locally. Try another portrait.")
                        return@launch
                    }

                    val title = "${state.sourceSlot.label} → ${state.targetSlot.label}"
                    val savedRecord = repository.saveNewSwap(
                        title = title,
                        mode = SwapMode.TWO_PHOTO.name,
                        outputBitmap = swapped,
                        originalBitmap = tgtBmp,
                        blendAmount = params.blendAmount,
                        toneMatch = params.toneMatch,
                        featherAmount = params.featherAmount,
                        processingTimeMs = elapsed,
                    )

                    _uiState.update {
                        it.copy(
                            isSwapping = false,
                            activeResult = ActiveSwapResult(
                                record = savedRecord,
                                mode = SwapMode.TWO_PHOTO,
                                originalBitmap = tgtBmp,
                                swappedBitmap = swapped,
                                sourceBitmapForLiveEdit = srcBmp,
                                sourceFaceForLiveEdit = srcFace,
                                targetFaceForLiveEdit = tgtFace,
                                params = params,
                                processingTimeMs = elapsed,
                            ),
                        )
                    }
                }
            }

            SwapMode.GROUP_SWAP -> {
                val bmp = state.groupSlot.bitmap
                val indices = state.groupSelectedIndices
                if (bmp == null || state.groupSlot.faces.size < 2 || indices.size < 2) {
                    emitMessage("Pick a photo with at least 2 faces and select two of them.")
                    return
                }
                val faceA = state.groupSlot.faces.getOrNull(indices[0]) ?: return
                val faceB = state.groupSlot.faces.getOrNull(indices[1]) ?: return

                viewModelScope.launch {
                    _uiState.update { it.copy(isSwapping = true) }
                    val start = SystemClock.elapsedRealtime()
                    val params = SwapParams()
                    val swapped = runCatching {
                        FaceSwapEngine.swapWithinSamePhoto(bmp, faceA, faceB, params)
                    }.getOrNull()
                    val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)

                    if (swapped == null) {
                        _uiState.update { it.copy(isSwapping = false) }
                        emitMessage("Could not process group swap locally.")
                        return@launch
                    }

                    val savedRecord = repository.saveNewSwap(
                        title = "Group Swap #${indices[0] + 1} ↔ #${indices[1] + 1}",
                        mode = SwapMode.GROUP_SWAP.name,
                        outputBitmap = swapped,
                        originalBitmap = bmp,
                        blendAmount = params.blendAmount,
                        toneMatch = params.toneMatch,
                        featherAmount = params.featherAmount,
                        processingTimeMs = elapsed,
                    )

                    _uiState.update {
                        it.copy(
                            isSwapping = false,
                            activeResult = ActiveSwapResult(
                                record = savedRecord,
                                mode = SwapMode.GROUP_SWAP,
                                originalBitmap = bmp,
                                swappedBitmap = swapped,
                                groupFaceA = faceA,
                                groupFaceB = faceB,
                                params = params,
                                processingTimeMs = elapsed,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun updateLiveSwapParams(newParams: SwapParams) {
        val current = _uiState.value.activeResult ?: return
        if (!current.canLiveAdjust) return

        _uiState.update {
            it.copy(
                activeResult = current.copy(
                    params = newParams,
                    isUpdating = true,
                    isSavedToGallery = false,
                )
            )
        }

        liveAdjustJob?.cancel()
        liveAdjustJob = viewModelScope.launch {
            delay(90L)
            val start = SystemClock.elapsedRealtime()
            val updated = when (current.mode) {
                SwapMode.TWO_PHOTO -> {
                    val srcBmp = current.sourceBitmapForLiveEdit ?: return@launch
                    val srcFace = current.sourceFaceForLiveEdit ?: return@launch
                    val tgtFace = current.targetFaceForLiveEdit ?: return@launch
                    FaceSwapEngine.swapTwoPhotos(srcBmp, srcFace, current.originalBitmap, tgtFace, newParams)
                }
                SwapMode.GROUP_SWAP -> {
                    val faceA = current.groupFaceA ?: return@launch
                    val faceB = current.groupFaceB ?: return@launch
                    FaceSwapEngine.swapWithinSamePhoto(current.originalBitmap, faceA, faceB, newParams)
                }
            }
            val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)

            val savedRecord = current.record?.let { rec ->
                repository.overwriteSwapOutput(
                    record = rec,
                    outputBitmap = updated,
                    blendAmount = newParams.blendAmount,
                    toneMatch = newParams.toneMatch,
                    featherAmount = newParams.featherAmount,
                )
            }

            _uiState.update { state ->
                val res = state.activeResult ?: return@update state
                state.copy(
                    activeResult = res.copy(
                        record = savedRecord ?: res.record,
                        swappedBitmap = updated,
                        processingTimeMs = elapsed,
                        isUpdating = false,
                    )
                )
            }
        }
    }

    fun openSavedRecord(record: SwapRecordEntity) {
        viewModelScope.launch {
            val swapped = ImageDecoder.decodeFromFile(record.outputPath)
            val original = ImageDecoder.decodeFromFile(record.originalPath) ?: swapped
            if (swapped == null || original == null) {
                emitMessage("Saved file is no longer available on device.")
                return@launch
            }
            _uiState.update {
                it.copy(
                    activeResult = ActiveSwapResult(
                        record = record,
                        mode = if (record.mode == SwapMode.GROUP_SWAP.name) SwapMode.GROUP_SWAP else SwapMode.TWO_PHOTO,
                        originalBitmap = original,
                        swappedBitmap = swapped,
                        params = SwapParams(
                            blendAmount = record.blendAmount,
                            toneMatch = record.toneMatch,
                            featherAmount = record.featherAmount,
                        ),
                        processingTimeMs = record.processingTimeMs,
                    )
                )
            }
        }
    }

    fun closeResult() {
        liveAdjustJob?.cancel()
        _uiState.update { it.copy(activeResult = null) }
    }

    fun saveActiveResultToGallery() {
        val result = _uiState.value.activeResult ?: return
        viewModelScope.launch {
            val outcome = repository.exportToDeviceGallery(result.swappedBitmap)
            if (outcome.isSuccess) {
                _uiState.update { state ->
                    state.copy(activeResult = state.activeResult?.copy(isSavedToGallery = true))
                }
                emitMessage("Saved privately to Pictures/FaceVault.")
            } else {
                emitMessage("Could not save image to gallery.")
            }
        }
    }

    fun shareActiveResult() {
        val result = _uiState.value.activeResult ?: return
        viewModelScope.launch {
            val intent = repository.createShareIntent(result.swappedBitmap)
            _messages.emit(UiMessage.ShareReady(intent))
        }
    }

    fun deleteRecord(record: SwapRecordEntity) {
        viewModelScope.launch {
            repository.deleteRecord(record)
            if (_uiState.value.activeResult?.record?.id == record.id) {
                _uiState.update { it.copy(activeResult = null) }
            }
            emitMessage("Removed from local vault.")
            refreshStorageStats()
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            val clearedBytes = repository.clearTempCache()
            refreshStorageStats()
            val kb = (clearedBytes / 1024L).coerceAtLeast(0L)
            emitMessage(if (kb > 0) "Cleared ${kb} KB of temp cache." else "Temp cache is already clean.")
        }
    }

    fun shredAllLocalData() {
        viewModelScope.launch {
            repository.shredAllLocalData()
            _uiState.update { it.copy(activeResult = null) }
            refreshStorageStats()
            emitMessage("All local swaps, cache, and history shredded.")
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val stats = repository.computeStorageStats(savedRecords.value.size)
            _uiState.update { it.copy(storageStats = stats) }
        }
    }

    private fun emitMessage(text: String) {
        viewModelScope.launch {
            _messages.emit(UiMessage.Info(text))
        }
    }

    override fun onCleared() {
        detector.close()
        super.onCleared()
    }
}

enum class SlotKind {
    SOURCE,
    TARGET,
    GROUP,
}
