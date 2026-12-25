package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SwapRecordEntity
import com.example.engine.SwapParams
import com.example.ui.ActiveSwapResult
import com.example.ui.components.BeforeAfterComparison
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCharcoal
import com.example.ui.theme.VaultCoral
import com.example.ui.theme.VaultIris
import com.example.ui.theme.VaultMint
import com.example.ui.theme.VaultMintDeep
import com.example.ui.theme.VaultObsidian
import com.example.ui.theme.VaultOutline
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceHigh
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultTextTertiary
import kotlin.math.roundToInt

@Composable
fun ResultScreen(
    result: ActiveSwapResult,
    onParamsChange: (SwapParams) -> Unit,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onDeleteRecord: (SwapRecordEntity) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    var showMeshOverlay by remember { mutableStateOf(false) }
    var activeControlTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VaultObsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("result_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = VaultTextPrimary,
                        )
                    }
                    Column {
                        Text(
                            text = result.record?.title ?: stringResource(R.string.result_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = VaultTextPrimary,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${result.processingTimeMs} ms local • 0 KB sent",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultMint,
                            )
                            if (result.isUpdating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(10.dp),
                                    color = VaultMint,
                                    strokeWidth = 1.5.dp,
                                )
                            }
                        }
                    }
                }

                if (result.targetFaceForLiveEdit != null) {
                    FilterChip(
                        selected = showMeshOverlay,
                        onClick = { showMeshOverlay = !showMeshOverlay },
                        label = { Text(stringResource(R.string.result_mesh_toggle), style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = {
                            Icon(Icons.Rounded.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultMintDeep,
                            selectedLabelColor = VaultMint,
                            selectedLeadingIconColor = VaultMint,
                            containerColor = VaultSurface,
                            labelColor = VaultTextSecondary,
                            iconColor = VaultTextSecondary,
                        ),
                        modifier = Modifier.testTag("mesh_overlay_chip"),
                    )
                }
            }

            // Draggable Before / After Comparison Canvas
            BeforeAfterComparison(
                originalBitmap = result.originalBitmap,
                swappedBitmap = result.swappedBitmap,
                showMeshOverlay = showMeshOverlay,
                faceForMesh = result.targetFaceForLiveEdit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.84f),
            )

            Text(
                text = "Drag the divider beam left or right to inspect the local blend.",
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextTertiary,
            )

            // Live Studio Fine-Tuning Panel (available on active swaps)
            if (result.canLiveAdjust) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = VaultSurface,
                    border = BorderStroke(1.dp, VaultOutline.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StudioControlTab(
                                    label = "Blend & Tone",
                                    selected = activeControlTab == 0,
                                    onClick = { activeControlTab = 0 },
                                )
                                StudioControlTab(
                                    label = "Align",
                                    selected = activeControlTab == 1,
                                    onClick = { activeControlTab = 1 },
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = {
                                        onParamsChange(
                                            result.params.copy(flipHorizontal = !result.params.flipHorizontal)
                                        )
                                    },
                                    modifier = Modifier.testTag("flip_source_face_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flip,
                                        contentDescription = stringResource(R.string.result_flip_face),
                                        tint = if (result.params.flipHorizontal) VaultAmber else VaultTextSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onParamsChange(SwapParams()) },
                                    enabled = !result.params.isDefault(),
                                    modifier = Modifier.testTag("reset_params_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = stringResource(R.string.result_reset),
                                        tint = if (!result.params.isDefault()) VaultMint else VaultTextTertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = activeControlTab,
                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                            label = "result_control_tab",
                        ) { tab ->
                            if (tab == 0) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StudioSliderRow(
                                        label = stringResource(R.string.control_blend),
                                        valueLabel = "${(result.params.blendAmount * 100).roundToInt()}%",
                                        value = result.params.blendAmount,
                                        valueRange = 0.2f..1.0f,
                                        onValueChange = { onParamsChange(result.params.copy(blendAmount = it)) },
                                    )
                                    StudioSliderRow(
                                        label = stringResource(R.string.control_tone),
                                        valueLabel = "${(result.params.toneMatch * 100).roundToInt()}%",
                                        value = result.params.toneMatch,
                                        valueRange = 0f..1.0f,
                                        accentColor = VaultAmber,
                                        onValueChange = { onParamsChange(result.params.copy(toneMatch = it)) },
                                    )
                                    StudioSliderRow(
                                        label = stringResource(R.string.control_feather),
                                        valueLabel = "${(result.params.featherAmount * 100).roundToInt()}%",
                                        value = result.params.featherAmount,
                                        valueRange = 0.15f..1.0f,
                                        accentColor = VaultIris,
                                        onValueChange = { onParamsChange(result.params.copy(featherAmount = it)) },
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StudioSliderRow(
                                        label = stringResource(R.string.control_scale),
                                        valueLabel = "${(result.params.scaleMultiplier * 100).roundToInt()}%",
                                        value = result.params.scaleMultiplier,
                                        valueRange = 0.80f..1.25f,
                                        onValueChange = { onParamsChange(result.params.copy(scaleMultiplier = it)) },
                                    )
                                    StudioSliderRow(
                                        label = stringResource(R.string.control_offset_y),
                                        valueLabel = "${(result.params.offsetY * 100).roundToInt()}",
                                        value = result.params.offsetY,
                                        valueRange = -0.20f..0.20f,
                                        accentColor = VaultAmber,
                                        onValueChange = { onParamsChange(result.params.copy(offsetY = it)) },
                                    )
                                    StudioSliderRow(
                                        label = stringResource(R.string.control_offset_x),
                                        valueLabel = "${(result.params.offsetX * 100).roundToInt()}",
                                        value = result.params.offsetX,
                                        valueRange = -0.20f..0.20f,
                                        accentColor = VaultIris,
                                        onValueChange = { onParamsChange(result.params.copy(offsetX = it)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Export & Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onSaveToGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("save_to_gallery_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (result.isSavedToGallery) VaultMintDeep else VaultMint,
                        contentColor = if (result.isSavedToGallery) VaultMint else VaultObsidian,
                    ),
                ) {
                    Icon(
                        imageVector = if (result.isSavedToGallery) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (result.isSavedToGallery) stringResource(R.string.result_saved) else stringResource(R.string.result_save),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }

                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("share_result_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, VaultOutline),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = VaultTextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.result_share),
                        style = MaterialTheme.typography.titleSmall,
                        color = VaultTextPrimary,
                    )
                }

                if (result.record != null) {
                    FilledTonalIconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("delete_result_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = VaultSurfaceHigh,
                            contentColor = VaultCoral,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showDeleteConfirm && result.record != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = VaultCharcoal,
            title = { Text(stringResource(R.string.gallery_delete_title), color = VaultTextPrimary) },
            text = { Text(stringResource(R.string.gallery_delete_body), color = VaultTextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteRecord(result.record)
                    }
                ) {
                    Text(stringResource(R.string.action_delete), color = VaultCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel), color = VaultTextSecondary)
                }
            },
        )
    }
}

@Composable
private fun StudioControlTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) VaultSurfaceHigh else VaultObsidian.copy(alpha = 0.45f),
        border = if (selected) BorderStroke(1.dp, VaultMint.copy(alpha = 0.4f)) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = if (selected) VaultMint else VaultTextSecondary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) VaultTextPrimary else VaultTextSecondary,
            )
        }
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accentColor: androidx.compose.ui.graphics.Color = VaultMint,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSecondary,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = VaultOutline.copy(alpha = 0.55f),
            ),
        )
    }
}
