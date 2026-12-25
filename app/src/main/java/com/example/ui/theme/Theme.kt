package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FaceVaultColorScheme = darkColorScheme(
    primary = VaultMint,
    onPrimary = VaultObsidian,
    primaryContainer = VaultMintDeep,
    onPrimaryContainer = VaultMint,
    secondary = VaultAmber,
    onSecondary = VaultObsidian,
    secondaryContainer = VaultAmberDeep,
    onSecondaryContainer = VaultAmber,
    tertiary = VaultIris,
    onTertiary = VaultObsidian,
    tertiaryContainer = VaultIrisDeep,
    onTertiaryContainer = VaultIris,
    background = VaultObsidian,
    onBackground = VaultTextPrimary,
    surface = VaultCharcoal,
    onSurface = VaultTextPrimary,
    surfaceVariant = VaultSurface,
    onSurfaceVariant = VaultTextSecondary,
    surfaceContainerLowest = VaultObsidian,
    surfaceContainerLow = VaultCharcoal,
    surfaceContainer = VaultSurface,
    surfaceContainerHigh = VaultSurfaceHigh,
    surfaceContainerHighest = VaultSurfaceHighest,
    outline = VaultOutline,
    outlineVariant = VaultOutlineSubtle,
    error = VaultCoral,
    onError = VaultObsidian,
    errorContainer = VaultCoralDeep,
    onErrorContainer = VaultCoral,
)

private val FaceVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FaceVaultTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = FaceVaultColorScheme,
        typography = Typography,
        shapes = FaceVaultShapes,
        content = content,
    )
}
