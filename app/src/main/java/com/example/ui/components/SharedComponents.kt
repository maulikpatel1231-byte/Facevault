package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.DetectedFaceData
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultIris
import com.example.ui.theme.VaultMint
import com.example.ui.theme.VaultMintDeep
import com.example.ui.theme.VaultObsidian
import com.example.ui.theme.VaultTextPrimary
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun OfflinePrivacyBadge(
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = VaultMintDeep.copy(alpha = 0.85f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, VaultMint.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = VaultMint,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = VaultMint,
            )
        }
    }
}

/**
 * Draws a portrait bitmap together with crisp optical face reticles and landmark contours.
 */
@Composable
fun FaceAnnotatedImage(
    bitmap: Bitmap,
    faces: List<DetectedFaceData>,
    selectedIndices: Set<Int>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    showMesh: Boolean = true,
    accentColor: Color = VaultMint,
    contentScale: ContentScale = ContentScale.Crop,
    onTapFace: ((Int) -> Unit)? = null,
) {
    val imgBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    BoxWithConstraints(modifier = modifier) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val imgW = bitmap.width.toFloat().coerceAtLeast(1f)
        val imgH = bitmap.height.toFloat().coerceAtLeast(1f)

        val scale = if (contentScale == ContentScale.Crop) {
            max(boxW / imgW, boxH / imgH)
        } else {
            min(boxW / imgW, boxH / imgH)
        }
        val offsetX = (boxW - imgW * scale) * 0.5f
        val offsetY = (boxH - imgH * scale) * 0.5f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(faces, onTapFace, scale, offsetX, offsetY) {
                    if (onTapFace != null) {
                        detectTapGestures { tapOffset ->
                            val imgX = (tapOffset.x - offsetX) / scale
                            val imgY = (tapOffset.y - offsetY) / scale
                            val hitIdx = faces.indexOfFirst { it.bounds.contains(imgX, imgY) }
                            if (hitIdx >= 0) {
                                onTapFace(hitIdx)
                            }
                        }
                    }
                },
        ) {
            Image(
                bitmap = imgBitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )

            if (faces.isNotEmpty() && (showMesh || onTapFace != null)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    faces.forEachIndexed { idx, face ->
                        val isSelected = selectedIndices.contains(idx)
                        val color = when {
                            isSelected && idx == selectedIndices.elementAtOrNull(1) && selectedIndices.size == 2 -> VaultAmber
                            isSelected -> accentColor
                            else -> Color.White.copy(alpha = 0.45f)
                        }

                        val left = face.bounds.left * scale + offsetX
                        val top = face.bounds.top * scale + offsetY
                        val width = face.bounds.width() * scale
                        val height = face.bounds.height() * scale

                        // Corner optical reticle frame
                        drawRoundRect(
                            color = color.copy(alpha = if (isSelected) 0.72f else 0.35f),
                            topLeft = Offset(left, top),
                            size = Size(width, height),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                            style = Stroke(
                                width = if (isSelected) 1.8.dp.toPx() else 1.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(14f, 10f),
                                    0f,
                                ),
                            ),
                        )

                        if (showMesh && isSelected && face.faceOval.size >= 4) {
                            val ovalPath = Path().apply {
                                val first = face.faceOval.first()
                                moveTo(first.x * scale + offsetX, first.y * scale + offsetY)
                                face.faceOval.drop(1).forEach { p ->
                                    lineTo(p.x * scale + offsetX, p.y * scale + offsetY)
                                }
                                close()
                            }
                            drawPath(
                                path = ovalPath,
                                color = VaultIris.copy(alpha = 0.55f),
                                style = Stroke(width = 1.2.dp.toPx()),
                            )

                            val eyeRadius = 2.6.dp.toPx()
                            drawCircle(
                                color = color,
                                radius = eyeRadius,
                                center = Offset(face.leftEye.x * scale + offsetX, face.leftEye.y * scale + offsetY),
                            )
                            drawCircle(
                                color = color,
                                radius = eyeRadius,
                                center = Offset(face.rightEye.x * scale + offsetX, face.rightEye.y * scale + offsetY),
                            )
                            drawCircle(
                                color = VaultAmber,
                                radius = 2.2.dp.toPx(),
                                center = Offset(face.mouthCenter.x * scale + offsetX, face.mouthCenter.y * scale + offsetY),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Before/After split-curtain comparison canvas.
 */
@Composable
fun BeforeAfterComparison(
    originalBitmap: Bitmap,
    swappedBitmap: Bitmap,
    showMeshOverlay: Boolean,
    faceForMesh: DetectedFaceData?,
    modifier: Modifier = Modifier,
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val origImg = remember(originalBitmap) { originalBitmap.asImageBitmap() }
    val swapImg = remember(swappedBitmap) { swappedBitmap.asImageBitmap() }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(VaultObsidian)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        splitFraction = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    if (size.width > 0) {
                        splitFraction = (tap.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                    }
                }
            }
            .testTag("before_after_canvas"),
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val dividerXPx = widthPx * splitFraction

        // Base: Swapped ("After")
        Image(
            bitmap = swapImg,
            contentDescription = "Swapped face result image",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Left clipped half: Original ("Before")
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipRect(right = size.width * splitFraction) {
                        this@drawWithContent.drawContent()
                    }
                },
        ) {
            Image(
                bitmap = origImg,
                contentDescription = "Original photo before swap",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (showMeshOverlay && faceForMesh != null) {
                val imgW = originalBitmap.width.toFloat().coerceAtLeast(1f)
                val imgH = originalBitmap.height.toFloat().coerceAtLeast(1f)
                val scale = max(widthPx / imgW, heightPx / imgH)
                val ox = (widthPx - imgW * scale) * 0.5f
                val oy = (heightPx - imgH * scale) * 0.5f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (faceForMesh.faceOval.size >= 4) {
                        val oval = Path().apply {
                            val first = faceForMesh.faceOval.first()
                            moveTo(first.x * scale + ox, first.y * scale + oy)
                            faceForMesh.faceOval.drop(1).forEach { p ->
                                lineTo(p.x * scale + ox, p.y * scale + oy)
                            }
                            close()
                        }
                        drawPath(oval, VaultMint.copy(alpha = 0.78f), style = Stroke(1.6.dp.toPx()))
                    }
                    val featurePolylines = listOf(
                        faceForMesh.leftEyebrow,
                        faceForMesh.rightEyebrow,
                        faceForMesh.leftEyeContour,
                        faceForMesh.rightEyeContour,
                        faceForMesh.noseBridge,
                        faceForMesh.lipsContour,
                    )
                    featurePolylines.forEach { poly ->
                        if (poly.size >= 2) {
                            val path = Path().apply {
                                moveTo(poly.first().x * scale + ox, poly.first().y * scale + oy)
                                poly.drop(1).forEach { p -> lineTo(p.x * scale + ox, p.y * scale + oy) }
                            }
                            drawPath(path, VaultIris.copy(alpha = 0.72f), style = Stroke(1.2.dp.toPx()))
                        }
                    }
                }
            }
        }

        // Crisp vertical divider beam
        Box(
            modifier = Modifier
                .offset { IntOffset((dividerXPx - with(density) { 1.dp.toPx() }).roundToInt(), 0) }
                .width(2.dp)
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            VaultMint.copy(alpha = 0.35f),
                            VaultMint,
                            VaultMint.copy(alpha = 0.35f),
                        )
                    )
                ),
        )

        // Draggable handle knob
        Surface(
            modifier = Modifier
                .offset {
                    val half = with(density) { 18.dp.toPx() }
                    IntOffset((dividerXPx - half).roundToInt(), (heightPx * 0.5f - half).roundToInt())
                }
                .size(36.dp)
                .border(1.5.dp, VaultMint, CircleShape),
            shape = CircleShape,
            color = VaultObsidian.copy(alpha = 0.9f),
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.UnfoldMore,
                    contentDescription = "Drag to compare before and after",
                    tint = VaultMint,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(90f),
                )
            }
        }

        // Subtle corner labels
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            color = VaultObsidian.copy(alpha = 0.72f),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "BEFORE",
                style = MaterialTheme.typography.labelSmall,
                color = VaultTextPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            color = VaultMintDeep.copy(alpha = 0.88f),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "AFTER",
                style = MaterialTheme.typography.labelSmall,
                color = VaultMint,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}
