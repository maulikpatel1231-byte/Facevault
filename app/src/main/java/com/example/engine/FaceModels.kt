package com.example.engine

import android.graphics.PointF
import android.graphics.RectF

enum class SwapMode {
    TWO_PHOTO,
    GROUP_SWAP,
}

data class DetectedFaceData(
    val id: Int,
    val bounds: RectF,
    val leftEye: PointF,
    val rightEye: PointF,
    val noseTip: PointF,
    val mouthCenter: PointF,
    val faceOval: List<PointF>,
    val leftEyebrow: List<PointF>,
    val rightEyebrow: List<PointF>,
    val leftEyeContour: List<PointF>,
    val rightEyeContour: List<PointF>,
    val noseBridge: List<PointF>,
    val lipsContour: List<PointF>,
    val headEulerY: Float,
    val headEulerZ: Float,
)

data class SwapParams(
    val blendAmount: Float = 0.94f,
    val toneMatch: Float = 0.82f,
    val featherAmount: Float = 0.55f,
    val scaleMultiplier: Float = 1.0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val flipHorizontal: Boolean = false,
) {
    fun isDefault(): Boolean =
        blendAmount == 0.94f &&
            toneMatch == 0.82f &&
            featherAmount == 0.55f &&
            scaleMultiplier == 1.0f &&
            offsetX == 0f &&
            offsetY == 0f &&
            !flipHorizontal
}
