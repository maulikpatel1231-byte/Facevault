package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppTab
import com.example.ui.FaceVaultViewModel
import com.example.ui.SlotKind
import com.example.ui.UiMessage
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.FaceVaultTheme
import com.example.ui.theme.VaultCharcoal
import com.example.ui.theme.VaultMint
import com.example.ui.theme.VaultMintDeep
import com.example.ui.theme.VaultObsidian
import com.example.ui.theme.VaultTextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(VaultObsidian.toArgb()),
        )
        setContent {
            FaceVaultTheme {
                FaceVaultApp()
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navDestinations = listOf(
    NavDestination(
        tab = AppTab.STUDIO,
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Rounded.AutoFixHigh,
        unselectedIcon = Icons.Outlined.AutoFixHigh,
        testTag = "nav_studio",
    ),
    NavDestination(
        tab = AppTab.GALLERY,
        labelRes = R.string.nav_gallery,
        selectedIcon = Icons.Rounded.Collections,
        unselectedIcon = Icons.Outlined.Collections,
        testTag = "nav_gallery",
    ),
    NavDestination(
        tab = AppTab.VAULT,
        labelRes = R.string.nav_vault,
        selectedIcon = Icons.Rounded.VerifiedUser,
        unselectedIcon = Icons.Outlined.VerifiedUser,
        testTag = "nav_vault",
    ),
)

@Composable
fun FaceVaultApp(
    viewModel: FaceVaultViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedRecords by viewModel.savedRecords.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var pendingPickSlot by remember { mutableStateOf<SlotKind?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val slot = pendingPickSlot
        pendingPickSlot = null
        if (uri != null && slot != null) {
            viewModel.loadFromUri(slot, uri, "Gallery Photo")
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        viewModel.onCameraCaptureResult(success)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                is UiMessage.Info -> snackbarHostState.showSnackbar(message.text)
                is UiMessage.ShareReady -> {
                    val chooser = Intent.createChooser(message.intent, "Share swapped portrait")
                    runCatching { context.startActivity(chooser) }
                }
            }
        }
    }

    val onPickPhoto: (SlotKind) -> Unit = { slot ->
        pendingPickSlot = slot
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val onTakePhoto: (SlotKind) -> Unit = { slot ->
        runCatching {
            val uri = viewModel.createCameraUriFor(slot)
            cameraLauncher.launch(uri)
        }.onFailure {
            // Fallback seamlessly to Photo Picker if camera app is unavailable
            onPickPhoto(slot)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultObsidian),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = VaultObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && uiState.activeResult == null) {
                    NavigationBar(
                        containerColor = VaultCharcoal,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VaultMint,
                                    selectedTextColor = VaultMint,
                                    indicatorColor = VaultMintDeep,
                                    unselectedIconColor = VaultTextSecondary,
                                    unselectedTextColor = VaultTextSecondary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && uiState.activeResult == null) {
                    NavigationRail(
                        containerColor = VaultCharcoal,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = VaultMint,
                                    selectedTextColor = VaultMint,
                                    indicatorColor = VaultMintDeep,
                                    unselectedIconColor = VaultTextSecondary,
                                    unselectedTextColor = VaultTextSecondary,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (uiState.activeTab) {
                        AppTab.STUDIO -> StudioScreen(
                            uiState = uiState,
                            onModeChange = viewModel::setSwapMode,
                            onPickPhoto = onPickPhoto,
                            onTakePhoto = onTakePhoto,
                            onFlipDirection = viewModel::flipSourceAndTarget,
                            onCycleFace = viewModel::cycleSelectedFace,
                            onToggleGroupFace = viewModel::toggleGroupFaceSelection,
                            onSelectSample = { slot, sample ->
                                viewModel.loadSampleDrawable(slot, sample.drawableRes, sample.label)
                            },
                            onSwapClick = viewModel::performSwap,
                        )

                        AppTab.GALLERY -> GalleryScreen(
                            records = savedRecords,
                            onOpenRecord = viewModel::openSavedRecord,
                            onDeleteRecord = viewModel::deleteRecord,
                            onGoToStudio = { viewModel.selectTab(AppTab.STUDIO) },
                        )

                        AppTab.VAULT -> VaultScreen(
                            storageStats = uiState.storageStats,
                            onClearCache = viewModel::clearTempCache,
                            onShredAllData = viewModel::shredAllLocalData,
                        )
                    }
                }
            }
        }

        // Full-screen interactive Result Editor overlay
        AnimatedVisibility(
            visible = uiState.activeResult != null,
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 10 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { it / 12 },
        ) {
            val activeResult = uiState.activeResult
            if (activeResult != null) {
                ResultScreen(
                    result = activeResult,
                    onParamsChange = viewModel::updateLiveSwapParams,
                    onSaveToGallery = viewModel::saveActiveResultToGallery,
                    onShare = viewModel::shareActiveResult,
                    onDeleteRecord = viewModel::deleteRecord,
                    onClose = viewModel::closeResult,
                )
            }
        }
    }
}
