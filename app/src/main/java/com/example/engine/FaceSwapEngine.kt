package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure on-device CPU face swap engine.
 * Combines 3-point affine landmark alignment, ML Kit face-oval masking,
 * separable Gaussian-approximation edge feathering, and Reinhard-inspired
 * RGB skin-tone & exposure transfer. Zero network or cloud dependencies.
 */
object FaceSwapEngine {

    suspend fun swapTwoPhotos(
        sourceBitmap: Bitmap,
        sourceFace: DetectedFaceData,
        targetBitmap: Bitmap,
        targetFace: DetectedFaceData,
        params: SwapParams = SwapParams(),
    ): Bitmap = withContext(Dispatchers.Default) {
        val result = targetBitmap.copy(Bitmap.Config.ARGB_8888, true)
        compositeFaceOnto(
            sourceBitmap = sourceBitmap,
            sourceFace = sourceFace,
            baseReferenceBitmap = targetBitmap,
            destinationBitmap = result,
            targetFace = targetFace,
            params = params,
        )
        result
    }

    suspend fun swapWithinSamePhoto(
        photoBitmap: Bitmap,
        faceA: DetectedFaceData,
        faceB: DetectedFaceData,
        params: SwapParams = SwapParams(),
    ): Bitmap = withContext(Dispatchers.Default) {
        val result = photoBitmap.copy(Bitmap.Config.ARGB_8888, true)
        // Always read from the immutable photoBitmap so both swaps stay clean
        compositeFaceOnto(
            sourceBitmap = photoBitmap,
            sourceFace = faceA,
            baseReferenceBitmap = photoBitmap,
            destinationBitmap = result,
            targetFace = faceB,
            params = params,
        )
        compositeFaceOnto(
            sourceBitmap = photoBitmap,
            sourceFace = faceB,
            baseReferenceBitmap = photoBitmap,
            destinationBitmap = result,
            targetFace = faceA,
            params = params,
        )
        result
    }

    private fun compositeFaceOnto(
        sourceBitmap: Bitmap,
        sourceFace: DetectedFaceData,
        baseReferenceBitmap: Bitmap,
        destinationBitmap: Bitmap,
        targetFace: DetectedFaceData,
        params: SwapParams,
    ) {
        val targetW = destinationBitmap.width
        val targetH = destinationBitmap.height

        // 1. Compute affine alignment mapping source face eyes + mouth -> target face eyes + mouth
        val matrix = computeAlignmentMatrix(sourceFace, targetFace, params)

        // 2. Render warped source onto a transparent full-size buffer (only target face region needed later)
        val warped = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val warpCanvas = Canvas(warped)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        warpCanvas.drawBitmap(sourceBitmap, matrix, bitmapPaint)

        // 3. Build face oval mask tightly matching target contour (or intersected slightly inward for natural hairline/jaw)
        val targetPath = buildSoftFacePath(targetFace, scaleFromCenter = 0.96f)
        val maskBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBitmap)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        maskCanvas.drawPath(targetPath, maskPaint)

        // Compute tight ROI around target face to keep CPU processing blazing fast (<150ms)
        val featherRadius = computeFeatherRadius(targetFace, params.featherAmount)
        val pad = featherRadius * 2 + 12
        val roiLeft = max(0, (targetFace.bounds.left - pad).toInt())
        val roiTop = max(0, (targetFace.bounds.top - pad).toInt())
        val roiRight = min(targetW, (targetFace.bounds.right + pad).toInt())
        val roiBottom = min(targetH, (targetFace.bounds.bottom + pad).toInt())
        val roiW = roiRight - roiLeft
        val roiH = roiBottom - roiTop
        if (roiW <= 4 || roiH <= 4) {
            warped.recycle()
            maskBitmap.recycle()
            return
        }

        val count = roiW * roiH
        val targetPixels = IntArray(count)
        val destPixels = IntArray(count)
        val sourcePixels = IntArray(count)
        val maskPixels = IntArray(count)

        baseReferenceBitmap.getPixels(targetPixels, 0, roiW, roiLeft, roiTop, roiW, roiH)
        destinationBitmap.getPixels(destPixels, 0, roiW, roiLeft, roiTop, roiW, roiH)
        warped.getPixels(sourcePixels, 0, roiW, roiLeft, roiTop, roiW, roiH)
        maskBitmap.getPixels(maskPixels, 0, roiW, roiLeft, roiTop, roiW, roiH)

        warped.recycle()
        maskBitmap.recycle()

        // 4. Extract mask alpha channel (0f..1f) and shrink slightly near source bounds so transparent pixels never bleed
        val rawMask = FloatArray(count) { i ->
            val srcAlpha = (sourcePixels[i] ushr 24) and 0xFF
            if (srcAlpha < 32) {
                0f
            } else {
                ((maskPixels[i] ushr 24) and 0xFF) / 255f
            }
        }

        // 5. Separable 2-pass box blur approximates a silky smooth Gaussian feather mask
        val featheredMask = blurMaskSeparable(rawMask, roiW, roiH, featherRadius)

        // 6. Compute RGB skin-tone & exposure statistics inside strong mask core (mask > 0.6)
        val toneStats = computeColorTransferStats(targetPixels, sourcePixels, featheredMask)
        val toneStrength = params.toneMatch.coerceIn(0f, 1f)
        val blendStrength = params.blendAmount.coerceIn(0.15f, 1f)

        // 7. Blend warped + color-harmonized source face onto destination pixels
        for (i in 0 until count) {
            val m = featheredMask[i] * blendStrength
            if (m <= 0.004f) continue

            val sPx = sourcePixels[i]
            val tPx = targetPixels[i]
            val dPx = destPixels[i]

            var sr = ((sPx shr 16) and 0xFF).toFloat()
            var sg = ((sPx shr 8) and 0xFF).toFloat()
            var sb = (sPx and 0xFF).toFloat()

            if (toneStrength > 0.01f && toneStats.valid) {
                val adjR = ((sr - toneStats.srcMeanR) * toneStats.gainR + toneStats.tgtMeanR).coerceIn(0f, 255f)
                val adjG = ((sg - toneStats.srcMeanG) * toneStats.gainG + toneStats.tgtMeanG).coerceIn(0f, 255f)
                val adjB = ((sb - toneStats.srcMeanB) * toneStats.gainB + toneStats.tgtMeanB).coerceIn(0f, 255f)

                // Match fine lighting variation slightly stronger at the outer seam for seamless merge
                val seamBoost = ((1f - featheredMask[i]) * 0.45f + 0.55f).coerceIn(0f, 1f)
                val k = (toneStrength * (0.78f + 0.22f * seamBoost)).coerceIn(0f, 1f)

                sr = sr + (adjR - sr) * k
                sg = sg + (adjG - sg) * k
                sb = sb + (adjB - sb) * k
            }

            // Local luminance harmonization near face rim to eliminate haloing on dark/bright backgrounds
            val rimFactor = (1f - featheredMask[i]).coerceIn(0f, 1f)
            if (rimFactor > 0.15f && toneStrength > 0.01f) {
                val tr = ((tPx shr 16) and 0xFF).toFloat()
                val tg = ((tPx shr 8) and 0xFF).toFloat()
                val tb = (tPx and 0xFF).toFloat()
                val srcLuma = 0.299f * sr + 0.587f * sg + 0.114f * sb
                val tgtLuma = 0.299f * tr + 0.587f * tg + 0.114f * tb
                val lumaShift = (tgtLuma - srcLuma) * rimFactor * 0.45f * toneStrength
                sr = (sr + lumaShift).coerceIn(0f, 255f)
                sg = (sg + lumaShift).coerceIn(0f, 255f)
                sb = (sb + lumaShift).coerceIn(0f, 255f)
            }

            val dr = ((dPx shr 16) and 0xFF).toFloat()
            val dg = ((dPx shr 8) and 0xFF).toFloat()
            val db = (dPx and 0xFF).toFloat()

            val outR = (dr + (sr - dr) * m).roundToInt().coerceIn(0, 255)
            val outG = (dg + (sg - dg) * m).roundToInt().coerceIn(0, 255)
            val outB = (db + (sb - db) * m).roundToInt().coerceIn(0, 255)

            destPixels[i] = Color.rgb(outR, outG, outB)
        }

        destinationBitmap.setPixels(destPixels, 0, roiW, roiLeft, roiTop, roiW, roiH)
    }

    private fun computeAlignmentMatrix(
        source: DetectedFaceData,
        target: DetectedFaceData,
        params: SwapParams,
    ): Matrix {
        val srcMidX = (source.leftEye.x + source.rightEye.x) * 0.5f
        val tgtMidX = (target.leftEye.x + target.rightEye.x) * 0.5f
        val tgtMidY = (target.leftEye.y + target.rightEye.y) * 0.5f

        val flipMatrix = Matrix()
        var srcL = source.leftEye
        var srcR = source.rightEye
        var srcM = source.mouthCenter

        if (params.flipHorizontal) {
            flipMatrix.postScale(-1f, 1f, srcMidX, source.bounds.centerY())
            // Flip points horizontally around srcMidX and swap left/right eye correspondence
            val flippedL = PointF(2f * srcMidX - source.rightEye.x, source.rightEye.y)
            val flippedR = PointF(2f * srcMidX - source.leftEye.x, source.leftEye.y)
            val flippedM = PointF(2f * srcMidX - source.mouthCenter.x, source.mouthCenter.y)
            srcL = flippedL
            srcR = flippedR
            srcM = flippedM
        }

        // Apply optional manual scale/offset around target face anchor
        val faceW = target.bounds.width().coerceAtLeast(10f)
        val faceH = target.bounds.height().coerceAtLeast(10f)
        val anchorX = tgtMidX + params.offsetX * faceW
        val anchorY = tgtMidY + params.offsetY * faceH
        val scale = params.scaleMultiplier.coerceIn(0.75f, 1.35f)

        val dstL = scalePoint(target.leftEye, tgtMidX, tgtMidY, anchorX, anchorY, scale)
        val dstR = scalePoint(target.rightEye, tgtMidX, tgtMidY, anchorX, anchorY, scale)
        val dstM = scalePoint(target.mouthCenter, tgtMidX, tgtMidY, anchorX, anchorY, scale)

        val srcPts = floatArrayOf(srcL.x, srcL.y, srcR.x, srcR.y, srcM.x, srcM.y)
        val dstPts = floatArrayOf(dstL.x, dstL.y, dstR.x, dstR.y, dstM.x, dstM.y)

        val alignMatrix = Matrix()
        val ok = alignMatrix.setPolyToPoly(srcPts, 0, dstPts, 0, 3)

        if (!ok || hasExtremeScale(alignMatrix)) {
            // Safe similarity fallback: translate -> rotate -> uniform scale -> translate
            alignMatrix.reset()
            val srcEyeDist = hypot(srcR.x - srcL.x, srcR.y - srcL.y).coerceAtLeast(1f)
            val dstEyeDist = hypot(dstR.x - dstL.x, dstR.y - dstL.y).coerceAtLeast(1f)
            val srcAngle = atan2(srcR.y - srcL.y, srcR.x - srcL.x)
            val dstAngle = atan2(dstR.y - dstL.y, dstR.x - dstL.x)
            val uniformScale = (dstEyeDist / srcEyeDist) * scale
            val deg = Math.toDegrees((dstAngle - srcAngle).toDouble()).toFloat()

            alignMatrix.postTranslate(-srcMidX, -((srcL.y + srcR.y) * 0.5f))
            alignMatrix.postRotate(deg)
            alignMatrix.postScale(uniformScale, uniformScale)
            alignMatrix.postTranslate(anchorX, anchorY)
        }

        val combined = Matrix()
        combined.set(flipMatrix)
        combined.postConcat(alignMatrix)
        return combined
    }

    private fun scalePoint(
        point: PointF,
        originX: Float,
        originY: Float,
        anchorX: Float,
        anchorY: Float,
        scale: Float,
    ): PointF {
        return PointF(
            anchorX + (point.x - originX) * scale,
            anchorY + (point.y - originY) * scale,
        )
    }

    private fun hasExtremeScale(matrix: Matrix): Boolean {
        val values = FloatArray(9)
        matrix.getValues(values)
        val sx = hypot(values[Matrix.MSCALE_X], values[Matrix.MSKEW_Y])
        val sy = hypot(values[Matrix.MSKEW_X], values[Matrix.MSCALE_Y])
        if (!sx.isFinite() || !sy.isFinite() || sx <= 0.05f || sy <= 0.05f) return true
        val aspectRatio = max(sx / sy, sy / sx)
        return aspectRatio > 1.85f
    }

    private fun buildSoftFacePath(face: DetectedFaceData, scaleFromCenter: Float): Path {
        val path = Path()
        val points = face.faceOval
        if (points.size < 3) return path

        var cx = 0f
        var cy = 0f
        for (p in points) {
            cx += p.x
            cy += p.y
        }
        cx /= points.size
        cy /= points.size

        // Slightly shift forehead slightly higher for natural brow coverage
        val foreheadBoost = (face.bounds.height() * 0.03f)
        val scaled = points.map { p ->
            val dy = p.y - cy
            val topExpand = if (dy < 0f) dy * 1.03f - foreheadBoost * 0.25f else dy * 0.96f
            PointF(
                cx + (p.x - cx) * scaleFromCenter,
                cy + topExpand * scaleFromCenter,
            )
        }

        // Smooth closed quadratic curve loop through polygon midpoints
        val n = scaled.size
        val startMidX = (scaled[n - 1].x + scaled[0].x) * 0.5f
        val startMidY = (scaled[n - 1].y + scaled[0].y) * 0.5f
        path.moveTo(startMidX, startMidY)
        for (i in 0 until n) {
            val curr = scaled[i]
            val next = scaled[(i + 1) % n]
            val midX = (curr.x + next.x) * 0.5f
            val midY = (curr.y + next.y) * 0.5f
            path.quadTo(curr.x, curr.y, midX, midY)
        }
        path.close()
        return path
    }

    private fun computeFeatherRadius(face: DetectedFaceData, featherAmount: Float): Int {
        val base = face.bounds.width() * 0.075f
        return (base * featherAmount.coerceIn(0.15f, 1.0f)).roundToInt().coerceIn(3, 38)
    }

    private fun blurMaskSeparable(src: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
        if (radius <= 1) return src
        var current = src
        val temp = FloatArray(src.size)
        val window = radius * 2 + 1

        // 2 passes produce a smooth bell-shaped falloff
        repeat(2) {
            // Horizontal pass with running sum
            for (y in 0 until height) {
                val rowOffset = y * width
                var sum = 0f
                for (dx in -radius..radius) {
                    val x = dx.coerceIn(0, width - 1)
                    sum += current[rowOffset + x]
                }
                for (x in 0 until width) {
                    temp[rowOffset + x] = sum / window
                    val removeX = (x - radius).coerceIn(0, width - 1)
                    val addX = (x + radius + 1).coerceIn(0, width - 1)
                    sum += current[rowOffset + addX] - current[rowOffset + removeX]
                }
            }
            val next = FloatArray(src.size)
            // Vertical pass with running sum
            for (x in 0 until width) {
                var sum = 0f
                for (dy in -radius..radius) {
                    val y = dy.coerceIn(0, height - 1)
                    sum += temp[y * width + x]
                }
                for (y in 0 until height) {
                    next[y * width + x] = sum / window
                    val removeY = (y - radius).coerceIn(0, height - 1)
                    val addY = (y + radius + 1).coerceIn(0, height - 1)
                    sum += temp[addY * width + x] - temp[removeY * width + x]
                }
            }
            current = next
        }

        // Preserve full core opacity inside the center face so swapped features remain razor sharp
        for (i in current.indices) {
            val v = current[i]
            current[i] = ((v - 0.14f) / 0.72f).coerceIn(0f, 1f)
        }
        return current
    }

    private data class ColorTransferStats(
        val valid: Boolean,
        val srcMeanR: Float = 0f,
        val srcMeanG: Float = 0f,
        val srcMeanB: Float = 0f,
        val tgtMeanR: Float = 0f,
        val tgtMeanG: Float = 0f,
        val tgtMeanB: Float = 0f,
        val gainR: Float = 1f,
        val gainG: Float = 1f,
        val gainB: Float = 1f,
    )

    private fun computeColorTransferStats(
        targetPixels: IntArray,
        sourcePixels: IntArray,
        mask: FloatArray,
    ): ColorTransferStats {
        var n = 0
        var sSumR = 0.0
        var sSumG = 0.0
        var sSumB = 0.0
        var tSumR = 0.0
        var tSumG = 0.0
        var tSumB = 0.0

        // Stride by 2 for fast statistics without losing accuracy
        var i = 0
        while (i < mask.size) {
            if (mask[i] > 0.58f) {
                val sp = sourcePixels[i]
                val tp = targetPixels[i]
                sSumR += (sp shr 16) and 0xFF
                sSumG += (sp shr 8) and 0xFF
                sSumB += sp and 0xFF
                tSumR += (tp shr 16) and 0xFF
                tSumG += (tp shr 8) and 0xFF
                tSumB += tp and 0xFF
                n++
            }
            i += 2
        }
        if (n < 32) return ColorTransferStats(valid = false)

        val sMeanR = (sSumR / n).toFloat()
        val sMeanG = (sSumG / n).toFloat()
        val sMeanB = (sSumB / n).toFloat()
        val tMeanR = (tSumR / n).toFloat()
        val tMeanG = (tSumG / n).toFloat()
        val tMeanB = (tSumB / n).toFloat()

        var sVarR = 0.0
        var sVarG = 0.0
        var sVarB = 0.0
        var tVarR = 0.0
        var tVarG = 0.0
        var tVarB = 0.0

        i = 0
        while (i < mask.size) {
            if (mask[i] > 0.58f) {
                val sp = sourcePixels[i]
                val tp = targetPixels[i]
                val sr = ((sp shr 16) and 0xFF) - sMeanR
                val sg = ((sp shr 8) and 0xFF) - sMeanG
                val sb = (sp and 0xFF) - sMeanB
                val tr = ((tp shr 16) and 0xFF) - tMeanR
                val tg = ((tp shr 8) and 0xFF) - tMeanG
                val tb = (tp and 0xFF) - tMeanB
                sVarR += sr * sr
                sVarG += sg * sg
                sVarB += sb * sb
                tVarR += tr * tr
                tVarG += tg * tg
                tVarB += tb * tb
            }
            i += 2
        }

        val sStdR = sqrt(sVarR / n).toFloat().coerceAtLeast(8f)
        val sStdG = sqrt(sVarG / n).toFloat().coerceAtLeast(8f)
        val sStdB = sqrt(sVarB / n).toFloat().coerceAtLeast(8f)
        val tStdR = sqrt(tVarR / n).toFloat().coerceAtLeast(8f)
        val tStdG = sqrt(tVarG / n).toFloat().coerceAtLeast(8f)
        val tStdB = sqrt(tVarB / n).toFloat().coerceAtLeast(8f)

        // Clamp gain smoothly to prevent over-saturated color casts
        val gainR = (tStdR / sStdR).coerceIn(0.68f, 1.38f)
        val gainG = (tStdG / sStdG).coerceIn(0.68f, 1.38f)
        val gainB = (tStdB / sStdB).coerceIn(0.68f, 1.38f)

        return ColorTransferStats(
            valid = true,
            srcMeanR = sMeanR,
            srcMeanG = sMeanG,
            srcMeanB = sMeanB,
            tgtMeanR = tMeanR,
            tgtMeanG = tMeanG,
            tgtMeanB = tMeanB,
            gainR = gainR,
            gainG = gainG,
            gainB = gainB,
        )
    }
}
