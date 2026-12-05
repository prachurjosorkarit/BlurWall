package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.BlurStudioScreen
import com.example.ui.theme.BlurWallTheme
import com.example.viewmodel.BlurWallViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: BlurWallViewModel = viewModel()
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()

            BlurWallTheme(themeMode = settings.themeMode) {
                BlurWallStudioHost(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun BlurWallStudioHost(viewModel: BlurWallViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadUserPhoto(uri)
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadUserPhoto(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            BlurStudioScreen(
                state = uiState,
                presets = viewModel.iosPresets,
                settings = settings,
                onLaunchGalleryPicker = {
                    galleryPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onLaunchDocumentPicker = {
                    documentPicker.launch(arrayOf("image/*"))
                },
                onSelectRecentPicked = viewModel::loadRecentPickedPhoto,
                onSelectStarter = viewModel::loadStarterDrawable,
                onSelectPreset = viewModel::selectPreset,
                onBlurChange = viewModel::updateBlurIntensity,
                onDimChange = viewModel::updateDimming,
                onReset = viewModel::resetBlur,
                onSetOverlayMode = viewModel::setPreviewOverlay,
                onSetHoldCompare = viewModel::setShowOriginalHold,
                onSave = viewModel::saveToGallery,
                onSetWallpaper = viewModel::setAsWallpaper,
                onSelectResolution = viewModel::setExportResolution,
                onSelectQuality = viewModel::setImageQuality
            )
        }
    }
}
