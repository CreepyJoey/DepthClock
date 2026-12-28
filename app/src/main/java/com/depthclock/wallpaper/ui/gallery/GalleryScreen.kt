package com.depthclock.wallpaper.ui.gallery

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.depthclock.wallpaper.di.AppContainer
import com.depthclock.wallpaper.domain.model.ClockType
import com.depthclock.wallpaper.domain.model.SceneSourceType
import com.depthclock.wallpaper.domain.model.WallpaperConfig
import com.depthclock.wallpaper.service.DepthClockWallpaperService
import com.depthclock.wallpaper.ui.settings.SettingsSheet
import com.depthclock.wallpaper.ui.theme.AccentCyan
import com.depthclock.wallpaper.ui.theme.AccentEmerald
import com.depthclock.wallpaper.ui.theme.GlassBorder
import com.depthclock.wallpaper.ui.theme.GlassCard
import com.depthclock.wallpaper.ui.theme.ObsidianBg
import com.depthclock.wallpaper.ui.theme.TextPrimary
import com.depthclock.wallpaper.ui.theme.TextSecondary

@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    container: AppContainer,
    onOpenEditor: (String) -> Unit
) {
    val context = LocalContext.current
    val presets by viewModel.presets.collectAsState()
    val activePreset by viewModel.activePreset.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val busyMessage by viewModel.busyMessage.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    var showSettings by remember { mutableStateOf(false) }
    var pendingExportPresetId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.createPresetFromPhoto(context, uri, onOpenEditor)
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBundle(context, uri, onOpenEditor)
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val id = pendingExportPresetId
        if (uri != null && id != null) {
            viewModel.exportBundle(context, id, uri)
        }
        pendingExportPresetId = null
    }

    val userPresets = remember(presets) { presets.filter { !it.isBuiltIn } }
    val builtInPresets = remember(presets) { presets.filter { it.isBuiltIn } }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().statusBarsPadding()
            ) {
                // Header
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "DepthClock",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary
                            )
                            Text(
                                "3D Parallax & Depth-Layered Clocks",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x22FFFFFF))
                                .border(1.dp, GlassBorder, CircleShape)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = TextPrimary)
                        }
                    }
                }

                // Active Wallpaper Hero Card
                item(span = { GridItemSpan(2) }) {
                    ActiveHeroCard(
                        preset = activePreset,
                        onCustomize = { onOpenEditor(activePreset.id) },
                        onApplySystemWallpaper = { launchSystemLiveWallpaperPicker(context) }
                    )
                }

                // Quick Creation Actions
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentCyan,
                                contentColor = Color(0xFF041320)
                            )
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("New from Photo", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { importZipLauncher.launch(arrayOf("application/zip", "*/*")) },
                            modifier = Modifier.height(50.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp), tint = TextPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("Import .zip", color = TextPrimary)
                        }
                    }
                }

                // User Presets Section
                if (userPresets.isNotEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Text(
                            "MY PRESETS",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(userPresets, key = { it.id }) { preset ->
                        PresetCard(
                            preset = preset,
                            isActive = preset.id == activePreset.id,
                            onClick = { onOpenEditor(preset.id) },
                            onActivate = { viewModel.activatePreset(preset.id) },
                            onDuplicate = { viewModel.duplicatePreset(preset) },
                            onExport = {
                                pendingExportPresetId = preset.id
                                exportZipLauncher.launch("${preset.name.replace(" ", "_")}.zip")
                            },
                            onDelete = { viewModel.deletePreset(preset.id) }
                        )
                    }
                }

                // Built-in Starter Presets Section
                item(span = { GridItemSpan(2) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "STARTER SCENES",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                            color = TextSecondary
                        )
                    }
                }
                items(builtInPresets, key = { it.id }) { preset ->
                    PresetCard(
                        preset = preset,
                        isActive = preset.id == activePreset.id,
                        onClick = { onOpenEditor(preset.id) },
                        onActivate = { viewModel.activatePreset(preset.id) },
                        onDuplicate = { viewModel.duplicatePreset(preset) },
                        onExport = {
                            pendingExportPresetId = preset.id
                            exportZipLauncher.launch("${preset.name.replace(" ", "_")}.zip")
                        },
                        onDelete = null
                    )
                }
            }

            if (busyMessage != null) {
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
                            Text(busyMessage ?: "", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            weatherClient = container.openMeteoClient,
            onDismiss = { showSettings = false },
            onSelectFpsMode = viewModel::setFpsMode,
            onSelectWeatherCity = viewModel::setWeatherCity,
            onToggleFahrenheit = viewModel::setWeatherFahrenheit,
            onToggleFollowSystemTheme = viewModel::setFollowSystemTheme
        )
    }
}

@Composable
private fun ActiveHeroCard(
    preset: WallpaperConfig,
    onCustomize: () -> Unit,
    onApplySystemWallpaper: () -> Unit
) {
    val gradient = Brush.linearGradient(
        listOf(
            Color(preset.scene.primaryColor.toInt()),
            Color(preset.scene.secondaryColor.toInt()),
            Color(preset.scene.accentColor.toInt()).copy(alpha = 0.65f)
        )
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(gradient)
            .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "ACTIVE LIVE PRESET",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                preset.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                "${preset.clock.type.displayName} • ${preset.depth.clockZLayer.displayName} • Lock: ${preset.lockScreen.behavior.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f)
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onApplySystemWallpaper,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0A0E17)
                    )
                ) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Set Live Wallpaper", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onCustomize,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Customize", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: WallpaperConfig,
    isActive: Boolean,
    onClick: () -> Unit,
    onActivate: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val bgBrush = Brush.verticalGradient(
        listOf(
            Color(preset.scene.primaryColor.toInt()),
            Color(preset.scene.secondaryColor.toInt()),
            Color(preset.scene.accentColor.toInt()).copy(alpha = 0.75f)
        )
    )
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) AccentCyan else GlassBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        // Stylized clock preview glyph
        Box(
            modifier = Modifier.fillMaxSize().padding(bottom = 52.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (preset.clock.type == ClockType.ANALOG) "◷" else "09:41",
                fontSize = if (preset.clock.type == ClockType.ANALOG) 48.sp else 36.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(preset.style.primaryColor.toInt()).copy(alpha = 0.9f)
            )
        }

        // Top badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x66000000))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    if (preset.scene.sourceType == SceneSourceType.USER_PHOTO) "PHOTO 3D" else "SHADER",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
            if (isActive) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = AccentCyan, modifier = Modifier.size(20.dp))
            }
        }

        // Bottom frosted metadata footer
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xB8090C14))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                preset.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isActive) "Active" else "Tap to edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) AccentEmerald else TextSecondary,
                    modifier = Modifier.clickable { onActivate() }
                )
                Row {
                    IconButton(onClick = onExport, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = "Export .zip", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDuplicate, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = TextSecondary, modifier = Modifier.size(15.dp))
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

fun launchSystemLiveWallpaperPicker(context: Context) {
    val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
        putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            ComponentName(context, DepthClockWallpaperService::class.java)
        )
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        val fallback = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}
