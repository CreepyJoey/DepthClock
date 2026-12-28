package com.depthclock.wallpaper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.depthclock.wallpaper.data.local.AppSettings
import com.depthclock.wallpaper.ui.editor.EditorScreen
import com.depthclock.wallpaper.ui.editor.EditorViewModel
import com.depthclock.wallpaper.ui.gallery.GalleryScreen
import com.depthclock.wallpaper.ui.gallery.GalleryViewModel
import com.depthclock.wallpaper.ui.theme.DepthClockTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as DepthClockApplication).container

        setContent {
            val settings by container.settingsStore.settingsFlow.collectAsState(initial = AppSettings())
            var editingPresetId by rememberSaveable { mutableStateOf<String?>(null) }

            DepthClockTheme(followSystemTheme = settings.followSystemTheme) {
                val activeEditId = editingPresetId
                if (activeEditId == null) {
                    val galleryViewModel: GalleryViewModel = viewModel(
                        factory = GalleryViewModel.Factory(container)
                    )
                    GalleryScreen(
                        viewModel = galleryViewModel,
                        container = container,
                        onOpenEditor = { presetId -> editingPresetId = presetId }
                    )
                } else {
                    BackHandler { editingPresetId = null }
                    val editorViewModel: EditorViewModel = viewModel(
                        key = "editor_$activeEditId",
                        factory = EditorViewModel.Factory(container, activeEditId)
                    )
                    EditorScreen(
                        viewModel = editorViewModel,
                        container = container,
                        onBack = { editingPresetId = null }
                    )
                }
            }
        }
    }
}
