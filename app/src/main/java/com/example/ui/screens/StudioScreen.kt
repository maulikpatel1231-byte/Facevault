package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SamplePortrait
import com.example.data.SamplePortraits
import com.example.engine.SwapMode
import com.example.ui.FaceVaultUiState
import com.example.ui.PortraitSlotState
import com.example.ui.SlotKind
import com.example.ui.components.FaceAnnotatedImage
import com.example.ui.components.OfflinePrivacyBadge
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultAmberDeep
import com.example.ui.theme.VaultCharcoal
import com.example.ui.theme.VaultMint
import com.example.ui.theme.VaultMintDeep
import com.example.ui.theme.VaultObsidian
import com.example.ui.theme.VaultOutline
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceHigh
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultTextTertiary

@Composable
fun StudioScreen(
    uiState: FaceVaultUiState,
    onModeChange: (SwapMode) -> Unit,
    onPickPhoto: (SlotKind) -> Unit,
    onTakePhoto: (SlotKind) -> Unit,
    onFlipDirection: () -> Unit,
    onCycleFace: (SlotKind) -> Unit,
    onToggleGroupFace: (Int) -> Unit,
    onSelectSample: (SlotKind, SamplePortrait) -> Unit,
    onSwapClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        VaultCharcoal,
                        VaultObsidian,
                        VaultObsidian,
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Top Brand Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.studio_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = VaultTextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.studio_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextSecondary,
                    )
                }
                OfflinePrivacyBadge(label = stringResource(R.string.badge_offline))
            }

            // Mode Segmented Pill
            ModeToggleBar(
                selectedMode = uiState.swapMode,
                onSelect = onModeChange,
            )

            // Main Workspace Slots
            AnimatedContent(
                targetState = uiState.swapMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "workspace_mode",
            ) { mode ->
                when (mode) {
                    SwapMode.TWO_PHOTO -> TwoPhotoWorkspace(
                        sourceSlot = uiState.sourceSlot,
                        targetSlot = uiState.targetSlot,
                        onPickPhoto = onPickPhoto,
                        onTakePhoto = onTakePhoto,
                        onFlipDirection = onFlipDirection,
                        onCycleFace = onCycleFace,
                    )

                    SwapMode.GROUP_SWAP -> GroupPhotoWorkspace(
                        groupSlot = uiState.groupSlot,
                        selectedIndices = uiState.groupSelectedIndices,
                        onPickPhoto = { onPickPhoto(SlotKind.GROUP) },
                        onTakePhoto = { onTakePhoto(SlotKind.GROUP) },
                        onToggleFace = onToggleGroupFace,
                    )
                }
            }

            // Primary Swap CTA
            val canSwap = when (uiState.swapMode) {
                SwapMode.TWO_PHOTO ->
                    uiState.sourceSlot.bitmap != null &&
                        uiState.targetSlot.bitmap != null &&
                        uiState.sourceSlot.selectedFace != null &&
                        uiState.targetSlot.selectedFace != null &&
                        !uiState.isSwapping
                SwapMode.GROUP_SWAP ->
                    uiState.groupSlot.bitmap != null &&
                        uiState.groupSelectedIndices.size == 2 &&
                        !uiState.isSwapping
            }

            Button(
                onClick = onSwapClick,
                enabled = canSwap,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("swap_faces_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultMint,
                    contentColor = VaultObsidian,
                    disabledContainerColor = VaultSurfaceHigh,
                    disabledContentColor = VaultTextTertiary,
                ),
            ) {
                if (uiState.isSwapping) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = VaultObsidian,
                        strokeWidth = 2.4.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.action_swapping),
                        style = MaterialTheme.typography.titleMedium,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (uiState.swapMode == SwapMode.TWO_PHOTO) {
                            stringResource(R.string.action_swap_faces)
                        } else {
                            stringResource(R.string.action_swap_group)
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            // Offline Bundled Sample Portraits Strip
            if (uiState.swapMode == SwapMode.TWO_PHOTO) {
                SamplePortraitStrip(
                    sourceLabel = uiState.sourceSlot.label,
                    targetLabel = uiState.targetSlot.label,
                    onSelectSample = onSelectSample,
                )
            }

            // Subtle Zero-Cloud Assurance Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = VaultSurface.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, VaultOutline.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatMiniItem(value = "0 KB", caption = "UPLOADED")
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(VaultOutline.copy(alpha = 0.5f))
                    )
                    StatMiniItem(value = "NO CLOUD", caption = "NO FIREBASE")
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(VaultOutline.copy(alpha = 0.5f))
                    )
                    StatMiniItem(value = "ON-DEVICE", caption = "ML KIT + CPU")
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatMiniItem(value: String, caption: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = VaultMint,
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            color = VaultTextTertiary,
        )
    }
}

@Composable
private fun ModeToggleBar(
    selectedMode: SwapMode,
    onSelect: (SwapMode) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = VaultSurface,
        border = BorderStroke(1.dp, VaultOutline.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ModeTabButton(
                title = stringResource(R.string.mode_two_photo),
                icon = Icons.Rounded.Face,
                selected = selectedMode == SwapMode.TWO_PHOTO,
                onClick = { onSelect(SwapMode.TWO_PHOTO) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_two_photo"),
            )
            ModeTabButton(
                title = stringResource(R.string.mode_group_swap),
                icon = Icons.Rounded.Groups,
                selected = selectedMode == SwapMode.GROUP_SWAP,
                onClick = { onSelect(SwapMode.GROUP_SWAP) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("mode_group_swap"),
            )
        }
    }
}

@Composable
private fun ModeTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) VaultSurfaceHigh else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, VaultMint.copy(alpha = 0.35f)) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) VaultMint else VaultTextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) VaultTextPrimary else VaultTextSecondary,
            )
        }
    }
}

@Composable
private fun TwoPhotoWorkspace(
    sourceSlot: PortraitSlotState,
    targetSlot: PortraitSlotState,
    onPickPhoto: (SlotKind) -> Unit,
    onTakePhoto: (SlotKind) -> Unit,
    onFlipDirection: () -> Unit,
    onCycleFace: (SlotKind) -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PortraitSlotCard(
                label = stringResource(R.string.slot_source_label),
                hint = stringResource(R.string.slot_source_hint),
                slot = sourceSlot,
                accentColor = VaultMint,
                contentDescription = stringResource(R.string.cd_source_portrait),
                onPickPhoto = { onPickPhoto(SlotKind.SOURCE) },
                onTakePhoto = { onTakePhoto(SlotKind.SOURCE) },
                onTapFace = { onCycleFace(SlotKind.SOURCE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("source_slot_card"),
            )
            PortraitSlotCard(
                label = stringResource(R.string.slot_target_label),
                hint = stringResource(R.string.slot_target_hint),
                slot = targetSlot,
                accentColor = VaultAmber,
                contentDescription = stringResource(R.string.cd_target_portrait),
                onPickPhoto = { onPickPhoto(SlotKind.TARGET) },
                onTakePhoto = { onTakePhoto(SlotKind.TARGET) },
                onTapFace = { onCycleFace(SlotKind.TARGET) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("target_slot_card"),
            )
        }

        // Overlapping Flip Direction Button centered between the two portraits
        FilledTonalIconButton(
            onClick = onFlipDirection,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 34.dp)
                .size(48.dp)
                .border(1.5.dp, VaultMint.copy(alpha = 0.5f), CircleShape)
                .testTag("flip_direction_button"),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = VaultObsidian,
                contentColor = VaultMint,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = stringResource(R.string.action_swap_direction),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun PortraitSlotCard(
    label: String,
    hint: String,
    slot: PortraitSlotState,
    accentColor: Color,
    contentDescription: String,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onTapFace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = VaultSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (slot.selectedFace != null) accentColor.copy(alpha = 0.4f) else VaultOutline.copy(alpha = 0.6f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.78f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(VaultObsidian)
                    .clickable(onClick = onPickPhoto),
            ) {
                if (slot.bitmap != null) {
                    FaceAnnotatedImage(
                        bitmap = slot.bitmap,
                        faces = slot.faces,
                        selectedIndices = setOf(slot.selectedFaceIndex),
                        contentDescription = contentDescription,
                        accentColor = accentColor,
                        onTapFace = { onTapFace() },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Face,
                            contentDescription = null,
                            tint = accentColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary,
                        )
                    }
                }

                // Role Badge Top-Left
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(50),
                    color = VaultObsidian.copy(alpha = 0.8f),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                // Face Count / Detecting Pill Bottom-Left
                when {
                    slot.isDetecting -> {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp),
                            shape = RoundedCornerShape(50),
                            color = VaultObsidian.copy(alpha = 0.85f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    color = accentColor,
                                    strokeWidth = 1.6.dp,
                                )
                                Text(
                                    text = "SCANNING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextPrimary,
                                )
                            }
                        }
                    }

                    slot.bitmap != null -> {
                        val badgeText = when {
                            slot.faces.isEmpty() -> "NO FACE"
                            slot.faces.size == 1 -> "1 FACE LOCKED"
                            else -> "FACE ${slot.selectedFaceIndex + 1}/${slot.faces.size}"
                        }
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp),
                            shape = RoundedCornerShape(50),
                            color = if (slot.faces.isEmpty()) Color(0xCC3D1920) else VaultObsidian.copy(alpha = 0.82f),
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (slot.faces.isEmpty()) Color(0xFFFF8A95) else VaultTextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Pick & Camera action row (minimum 48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = VaultSurfaceHigh,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = VaultTextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_pick_photo),
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = onTakePhoto,
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = VaultSurfaceHigh,
                        contentColor = accentColor,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = stringResource(R.string.action_take_photo),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupPhotoWorkspace(
    groupSlot: PortraitSlotState,
    selectedIndices: List<Int>,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onToggleFace: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = VaultSurface,
        border = BorderStroke(1.dp, VaultOutline.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(VaultObsidian)
                    .clickable(enabled = groupSlot.bitmap == null, onClick = onPickPhoto),
                contentAlignment = Alignment.Center,
            ) {
                if (groupSlot.bitmap != null) {
                    FaceAnnotatedImage(
                        bitmap = groupSlot.bitmap,
                        faces = groupSlot.faces,
                        selectedIndices = selectedIndices.toSet(),
                        contentDescription = stringResource(R.string.cd_group_portrait),
                        contentScale = ContentScale.Crop,
                        onTapFace = onToggleFace,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(20.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = VaultMint.copy(alpha = 0.8f),
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = stringResource(R.string.slot_group_hint),
                            style = MaterialTheme.typography.titleSmall,
                            color = VaultTextPrimary,
                        )
                        Text(
                            text = "Tap any 2 detected faces to swap them in place.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = VaultSurfaceHigh,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = VaultTextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Group Photo", style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
                    }
                }

                FilledTonalIconButton(
                    onClick = onTakePhoto,
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = VaultSurfaceHigh,
                        contentColor = VaultMint,
                    ),
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = stringResource(R.string.action_take_photo))
                }
            }
        }
    }
}

@Composable
private fun SamplePortraitStrip(
    sourceLabel: String,
    targetLabel: String,
    onSelectSample: (SlotKind, SamplePortrait) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.sample_strip_title),
            style = MaterialTheme.typography.titleSmall,
            color = VaultTextSecondary,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(SamplePortraits.items, key = { it.id }) { sample ->
                val isSource = sample.label == sourceLabel
                val isTarget = sample.label == targetLabel
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(sample.drawableRes)
                } else null

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VaultSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = when {
                            isSource -> VaultMint.copy(alpha = 0.65f)
                            isTarget -> VaultAmber.copy(alpha = 0.65f)
                            else -> VaultOutline.copy(alpha = 0.5f)
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AsyncImage(
                            model = sample.drawableRes,
                            contentDescription = sample.label,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = sample.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniSlotChip(
                                    text = "SRC",
                                    active = isSource,
                                    activeColor = VaultMint,
                                    activeBg = VaultMintDeep,
                                    onClick = { onSelectSample(SlotKind.SOURCE, sample) },
                                )
                                MiniSlotChip(
                                    text = "TGT",
                                    active = isTarget,
                                    activeColor = VaultAmber,
                                    activeBg = VaultAmberDeep,
                                    onClick = { onSelectSample(SlotKind.TARGET, sample) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSlotChip(
    text: String,
    active: Boolean,
    activeColor: Color,
    activeBg: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(48.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (active) activeBg else VaultSurfaceHigh,
        border = if (active) BorderStroke(1.dp, activeColor.copy(alpha = 0.6f)) else null,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) activeColor else VaultTextSecondary,
            )
        }
    }
}
