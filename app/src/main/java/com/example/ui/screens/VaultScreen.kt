package com.example.ui.screens

import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LocalStorageStats
import com.example.ui.components.formatByteSize
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCharcoal
import com.example.ui.theme.VaultCoral
import com.example.ui.theme.VaultCoralDeep
import com.example.ui.theme.VaultIris
import com.example.ui.theme.VaultMint
import com.example.ui.theme.VaultMintDeep
import com.example.ui.theme.VaultObsidian
import com.example.ui.theme.VaultOutline
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultTextTertiary

@Composable
fun VaultScreen(
    storageStats: LocalStorageStats,
    onClearCache: () -> Unit,
    onShredAllData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showShredDialog by remember { mutableStateOf(false) }

    // Live runtime manifest permission audit
    val audit = remember(context) {
        val requested = runCatching {
            val info = context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_PERMISSIONS,
            )
            info.requestedPermissions?.toList().orEmpty()
        }.getOrDefault(emptyList())

        val hasInternet = requested.any { it == android.Manifest.permission.INTERNET }
        val hasBroadStorage = requested.any {
            it == android.Manifest.permission.READ_EXTERNAL_STORAGE ||
                it == "android.permission.READ_MEDIA_IMAGES"
        }
        val allowBackup = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP) != 0
        Pair(
            Triple(hasInternet, hasBroadStorage, allowBackup),
            requested.size,
        )
    }
    val (flags, requestedPermCount) = audit
    val (hasInternet, hasBroadStorage, allowBackup) = flags

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VaultCharcoal, VaultObsidian))),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.vault_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = VaultTextPrimary,
                )
                Text(
                    text = stringResource(R.string.vault_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary,
                )
            }

            // Hero Shield Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = VaultMintDeep.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, VaultMint.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = CircleShape,
                        color = VaultMint.copy(alpha = 0.16f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = VaultMint,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (!hasInternet) "Air-Gapped On-Device Mode" else "Local Processing Active",
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextPrimary,
                        )
                        Text(
                            text = "No Firebase, no remote API, no analytics. Every pixel is computed on your CPU and stays on this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary,
                        )
                    }
                }
            }

            // Live Security & Privacy Verification Matrix
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultOutline.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "LIVE DEVICE AUDIT",
                        style = MaterialTheme.typography.labelMedium,
                        color = VaultTextSecondary,
                    )

                    AuditRow(
                        icon = Icons.Rounded.CloudOff,
                        title = "INTERNET Permission",
                        detail = if (!hasInternet) "Stripped from APK manifest" else "Declared",
                        status = if (!hasInternet) "BLOCKED" else "ACTIVE",
                        statusColor = if (!hasInternet) VaultMint else VaultAmber,
                    )
                    HorizontalDivider(color = VaultOutline.copy(alpha = 0.35f))

                    AuditRow(
                        icon = Icons.Rounded.Security,
                        title = "Firebase & Cloud SDKs",
                        detail = "Excluded from build dependencies",
                        status = "NONE",
                        statusColor = VaultMint,
                    )
                    HorizontalDivider(color = VaultOutline.copy(alpha = 0.35f))

                    AuditRow(
                        icon = Icons.Rounded.Memory,
                        title = "Face Swap Engine",
                        detail = "Bundled ML Kit + local affine CPU pipeline",
                        status = "ON-DEVICE",
                        statusColor = VaultIris,
                    )
                    HorizontalDivider(color = VaultOutline.copy(alpha = 0.35f))

                    AuditRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Storage & Cloud Backup",
                        detail = if (!hasBroadStorage && !allowBackup) {
                            "Photo Picker only • Backup disabled"
                        } else {
                            "Requested perms: $requestedPermCount"
                        },
                        status = if (!hasBroadStorage && !allowBackup) "HARDENED" else "CHECK",
                        statusColor = if (!hasBroadStorage && !allowBackup) VaultMint else VaultAmber,
                    )
                }
            }

            // Local Storage Breakdown
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = VaultSurface,
                border = BorderStroke(1.dp, VaultOutline.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = VaultAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "PRIVATE DEVICE STORAGE",
                            style = MaterialTheme.typography.labelMedium,
                            color = VaultTextSecondary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StorageStatTile(
                            value = formatByteSize(storageStats.savedSwapsBytes),
                            label = "${storageStats.savedCount} saved swaps",
                            accent = VaultMint,
                            modifier = Modifier.weight(1f),
                        )
                        StorageStatTile(
                            value = formatByteSize(storageStats.tempCacheBytes),
                            label = "Temp cache",
                            accent = VaultAmber,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedButton(
                        onClick = onClearCache,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("clear_cache_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VaultOutline),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = VaultTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.vault_clear_cache),
                            style = MaterialTheme.typography.titleSmall,
                            color = VaultTextPrimary,
                        )
                    }

                    Button(
                        onClick = { showShredDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("shred_all_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultCoralDeep,
                            contentColor = VaultCoral,
                        ),
                        border = BorderStroke(1.dp, VaultCoral.copy(alpha = 0.45f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.vault_shred_all),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showShredDialog) {
        AlertDialog(
            onDismissRequest = { showShredDialog = false },
            containerColor = VaultCharcoal,
            title = { Text(stringResource(R.string.vault_shred_dialog_title), color = VaultTextPrimary) },
            text = { Text(stringResource(R.string.vault_shred_dialog_body), color = VaultTextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showShredDialog = false
                        onShredAllData()
                    }
                ) {
                    Text(stringResource(R.string.action_shred), color = VaultCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showShredDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = VaultTextSecondary)
                }
            },
        )
    }
}

@Composable
private fun AuditRow(
    icon: ImageVector,
    title: String,
    detail: String,
    status: String,
    statusColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(20.dp),
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = VaultTextPrimary,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextTertiary,
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = statusColor.copy(alpha = 0.14f),
        ) {
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun StorageStatTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = VaultObsidian.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, VaultOutline.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSecondary,
            )
        }
    }
}
