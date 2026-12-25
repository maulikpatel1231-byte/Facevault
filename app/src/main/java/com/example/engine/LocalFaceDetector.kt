package com.example.engine

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.cos
import kotlin.math.sin

class LocalFaceDetector {
    private val accurateOptions = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
        .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
        .setMinFaceSize(0.08f)
        .build()

    private val fastOptions = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
        .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
        .setMinFaceSize(0.05f)
        .build()

    private val accurateDetector: FaceDetector by lazy { FaceDetection.getClient(accurateOptions) }
    private val fastDetector: FaceDetector by lazy { FaceDetection.getClient(fastOptions) }

    suspend fun detectFaces(bitmap: Bitmap): List<DetectedFaceData> = withContext(Dispatchers.Default) {
        val input = InputImage.fromBitmap(bitmap, 0)
        val primary = runDetector(accurateDetector, input)
        val rawFaces = if (primary.isNotEmpty()) primary else runDetector(fastDetector, input)

        // Sort largest-area first so index 0 is always the primary portrait subject
        rawFaces
            .sortedByDescending { it.boundingBox.width() * it.boundingBox.height() }
            .mapIndexed { idx, face -> mapFace(idx, face) }
    }

    private suspend fun runDetector(detector: FaceDetector, image: InputImage): List<Face> =
        suspendCancellableCoroutine { cont ->
            detector.process(image)
                .addOnSuccessListener { faces ->
                    if (cont.isActive) cont.resume(faces ?: emptyList())
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private fun mapFace(id: Int, face: Face): DetectedFaceData {
        val box = RectF(face.boundingBox)
        val w = box.width().coerceAtLeast(1f)
        val h = box.height().coerceAtLeast(1f)

        val leftEyeContour = face.getContour(FaceContour.LEFT_EYE)?.points.orEmpty()
        val rightEyeContour = face.getContour(FaceContour.RIGHT_EYE)?.points.orEmpty()
        val leftBrowContour = face.getContour(FaceContour.LEFT_EYEBROW_TOP)?.points.orEmpty()
        val rightBrowContour = face.getContour(FaceContour.RIGHT_EYEBROW_TOP)?.points.orEmpty()
        val noseBridgeContour = face.getContour(FaceContour.NOSE_BRIDGE)?.points.orEmpty()
        val upperLip = face.getContour(FaceContour.UPPER_LIP_TOP)?.points.orEmpty()
        val lowerLip = face.getContour(FaceContour.LOWER_LIP_BOTTOM)?.points.orEmpty()
        val rawOval = face.getContour(FaceContour.FACE)?.points.orEmpty()

        // Prefer centroid of eye contours for higher accuracy than single landmark point
        val rawLeftEye = averagePoint(leftEyeContour)
            ?: face.getLandmark(FaceLandmark.LEFT_EYE)?.position
            ?: PointF(box.left + w * 0.34f, box.top + h * 0.38f)

        val rawRightEye = averagePoint(rightEyeContour)
            ?: face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
            ?: PointF(box.left + w * 0.66f, box.top + h * 0.38f)

        // Ensure leftEye is always the viewer-left eye in image space
        val (leftEye, rightEye) = if (rawLeftEye.x <= rawRightEye.x) {
            rawLeftEye to rawRightEye
        } else {
            rawRightEye to rawLeftEye
        }

        val noseTip = noseBridgeContour.lastOrNull()
            ?: face.getLandmark(FaceLandmark.NOSE_BASE)?.position
            ?: PointF((leftEye.x + rightEye.x) * 0.5f, box.top + h * 0.58f)

        val mouthPoints = buildList {
            addAll(upperLip)
            addAll(lowerLip)
        }
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
        val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position

        val mouthCenter = averagePoint(mouthPoints)
            ?: if (mouthLeft != null && mouthRight != null) {
                PointF((mouthLeft.x + mouthRight.x) * 0.5f, (mouthLeft.y + mouthRight.y) * 0.5f)
            } else {
                mouthBottom ?: PointF((leftEye.x + rightEye.x) * 0.5f, box.top + h * 0.76f)
            }

        val faceOval = if (rawOval.size >= 8) {
            rawOval
        } else {
            generateFallbackOval(box)
        }

        val lipsContour = if (upperLip.isNotEmpty() || lowerLip.isNotEmpty()) {
            buildList {
                addAll(upperLip)
                addAll(lowerLip.reversed())
            }
        } else {
            emptyList()
        }

        return DetectedFaceData(
            id = id,
            bounds = box,
            leftEye = leftEye,
            rightEye = rightEye,
            noseTip = noseTip,
            mouthCenter = mouthCenter,
            faceOval = faceOval,
            leftEyebrow = leftBrowContour,
            rightEyebrow = rightBrowContour,
            leftEyeContour = leftEyeContour,
            rightEyeContour = rightEyeContour,
            noseBridge = noseBridgeContour,
            lipsContour = lipsContour,
            headEulerY = face.headEulerAngleY,
            headEulerZ = face.headEulerAngleZ,
        )
    }

    private fun averagePoint(points: List<PointF>): PointF? {
        if (points.isEmpty()) return null
        var sumX = 0f
        var sumY = 0f
        for (p in points) {
            sumX += p.x
            sumY += p.y
        }
        return PointF(sumX / points.size, sumY / points.size)
    }

    private fun generateFallbackOval(box: RectF): List<PointF> {
        val cx = box.centerX()
        val cy = box.centerY() + box.height() * 0.02f
        val rx = box.width() * 0.44f
        val ry = box.height() * 0.52f
        val count = 28
        return List(count) { i ->
            val angle = (2.0 * Math.PI * i) / count
            PointF(
                cx + (rx * cos(angle)).toFloat(),
                cy + (ry * sin(angle)).toFloat(),
            )
        }
    }

    fun close() {
        runCatching { accurateDetector.close() }
        runCatching { fastDetector.close() }
    }
}
