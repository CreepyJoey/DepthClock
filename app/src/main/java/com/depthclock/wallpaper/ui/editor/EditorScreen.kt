package com.depthclock.wallpaper.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.depthclock.wallpaper.di.AppContainer
import com.depthclock.wallpaper.engine.preview.DepthClockPreviewView
import com.depthclock.wallpaper.ui.gallery.launchSystemLiveWallpaperPicker
import com.depthclock.wallpaper.ui.theme.AccentCyan
import com.depthclock.wallpaper.ui.theme.GlassBorder
import com.depthclock.wallpaper.ui.theme.GlassCard
import com.depthclock.wallpaper.ui.theme.GlassCardBg
import com.depthclock.wallpaper.ui.theme.GlassChip
import com.depthclock.wallpaper.ui.theme.TextPrimary
import com.depthclock.wallpaper.ui.theme.TextSecondary

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    container: AppContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    var activeTab by remember { mutableStateOf(EditorTab.CLOCK) }
    var sheetExpanded by remember { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importPhotoForCurrentPreset(context, uri)
        }
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomFont(context, uri)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-Screen Interactive OpenGL ES 3.0 Live Wallpaper Canvas
        DepthClockPreviewView(
            config = state.config,
            assetStorage = container.assetStorage,
            complicationsProvider = container.complicationsProvider,
            assetRevision = state.assetRevision,
            simulateLockScreen = state.simulateLockScreen,
            enableDirectTouchEdit = !state.isMaskRefineMode,
            onClockTransformChanged = { x, y, scale, rot ->
                viewModel.updateConfig(recordHistory = false) { cfg ->
                    cfg.copy(
                        clock = cfg.clock.copy(
                            posX = x,
                            posY = y,
                            scale = scale,
                            rotationZ = rot
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Manual Cutout Brush Refine Mode OR Standard Editor Chrome
        if (state.isMaskRefineMode) {
            MaskRefineOverlay(
                onApplyStrokes = viewModel::applyManualMaskStrokes,
                onCancel = { viewModel.setMaskRefineMode(false) }
            )
        } else {
            // Floating Top Glass Action Bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    GlassIconButton(
                        onClick = viewModel::undo,
                        enabled = state.history.canUndo
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (state.history.canUndo) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                        )
                    }
                    GlassIconButton(
                        onClick = viewModel::redo,
                        enabled = state.history.canRedo
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Redo",
                            tint = if (state.history.canRedo) TextPrimary else TextSecondary.copy(alpha = 0.35f)
                        )
                    }
                    GlassIconButton(onClick = viewModel::toggleSimulateLockScreen) {
                        Icon(
                            if (state.simulateLockScreen) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Simulate Lock Screen",
                            tint = if (state.simulateLockScreen) AccentCyan else TextPrimary
                        )
                    }
                }

                Button(
                    onClick = {
                        viewModel.saveAndApply {
                            launchSystemLiveWallpaperPicker(context)
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentCyan,
                        contentColor = Color(0xFF041320)
                    )
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            }

            // Collapsible Translucent Bottom Control Sheet
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(GlassCardBg)
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
            ) {
                // Drag / Collapse Header + Tab Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EditorTab.entries.forEach { tab ->
                            GlassChip(
                                label = tab.label,
                                selected = activeTab == tab && sheetExpanded,
                                onClick = {
                                    activeTab = tab
                                    sheetExpanded = true
                                }
                            )
                        }
                    }
                    IconButton(onClick = { sheetExpanded = !sheetExpanded }) {
                        Icon(
                            if (sheetExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = if (sheetExpanded) "Collapse editor" else "Expand editor",
                            tint = TextPrimary
                        )
                    }
                }

                AnimatedVisibility(
                    visible = sheetExpanded,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                    ) {
                        when (activeTab) {
                            EditorTab.SCENE -> SceneTabContent(
                                config = state.config,
                                onUpdate = { rec, fn -> viewModel.updateConfig(rec, fn) },
                                onPickPhoto = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                onExtractPalette = viewModel::extractDynamicPaletteFromPhoto
                            )
                            EditorTab.DEPTH -> DepthTabContent(
                                config = state.config,
                                onUpdate = { rec, fn -> viewModel.updateConfig(rec, fn) },
                                onOpenMaskBrush = { viewModel.setMaskRefineMode(true) }
                            )
                            EditorTab.CLOCK -> ClockTabContent(
                                config = state.config,
                                simulateLockScreen = state.simulateLockScreen,
                                onToggleSimulateLockScreen = viewModel::toggleSimulateLockScreen,
                                onUpdate = { rec, fn -> viewModel.updateConfig(rec, fn) }
                            )
                            EditorTab.STYLE -> StyleTabContent(
                                config = state.config,
                                onUpdate = { rec, fn -> viewModel.updateConfig(rec, fn) },
                                onImportCustomFont = { fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*")) }
                            )
                            EditorTab.WIDGETS -> WidgetsTabContent(
                                config = state.config,
                                onUpdate = { rec, fn -> viewModel.updateConfig(rec, fn) }
                            )
                            EditorTab.MOTION -> MotionTabContent(
                                config = state.config,
                                onUpdate = { rec, fn -> viewModel.updateConfig(rec, fn) }
                            )
                            EditorTab.FX -> FxTabContent(
                                config = state.config,
                                onUpdate = { rec, fn -> viewModel.updateConfig(rec, fn) }
                            )
                        }
                    }
                }
            }
        }

        // Snackbar Host floating cleanly above bottom sheet
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        )

        if (state.busyMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA06080E)),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(modifier = Modifier.padding(32.dp)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = AccentCyan)
                        Spacer(Modifier.height(14.dp))
                        Text(state.busyMessage ?: "", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(GlassCardBg)
            .border(1.dp, GlassBorder, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
