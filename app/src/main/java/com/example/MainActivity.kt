package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.BlurMode
import com.example.ui.navigation.EditorRoute
import com.example.ui.navigation.ExploreRoute
import com.example.ui.navigation.FavoritesRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.WallpaperPreviewRoute
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WallpaperPreviewScreen
import com.example.ui.theme.BlurWallTheme
import com.example.ui.theme.CyanAccent
import com.example.viewmodel.BlurWallViewModel

private data class BottomTabItem(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Super-fast native SplashScreen with zero blank screen delay
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: BlurWallViewModel = viewModel()
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()

            BlurWallTheme(themeMode = settings.themeMode) {
                BlurWallAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun BlurWallAppRoot(viewModel: BlurWallViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val exploreState by viewModel.exploreState.collectAsStateWithLifecycle()
    val allProjects by viewModel.allProjects.collectAsStateWithLifecycle()
    val recentProjects by viewModel.recentProjects.collectAsStateWithLifecycle()
    val favoriteProjects by viewModel.favoriteProjects.collectAsStateWithLifecycle()
    val favoriteEffectIds by viewModel.favoriteEffectIds.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    var pendingModeAfterPick by remember { mutableStateOf<BlurMode?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadUserPhoto(uri, initialMode = pendingModeAfterPick)
            pendingModeAfterPick = null
            navController.navigate(EditorRoute) {
                launchSingleTop = true
            }
        } else {
            pendingModeAfterPick = null
        }
    }

    fun launchPhotoPicker(mode: BlurMode? = null) {
        pendingModeAfterPick = mode
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isPreviewScreen = currentDestination?.hasRoute<WallpaperPreviewRoute>() == true
    val isEditorScreen = currentDestination?.hasRoute<EditorRoute>() == true

    val tabs = remember {
        listOf(
            BottomTabItem("Home", HomeRoute, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            BottomTabItem("Explore", ExploreRoute, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_explore"),
            BottomTabItem("Editor", EditorRoute, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_editor"),
            BottomTabItem("Favorites", FavoritesRoute, Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder, "nav_favorites"),
            BottomTabItem("Settings", SettingsRoute, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 600.dp && !isPreviewScreen

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    tabs.forEach { tab ->
                        val selected = when (tab.route) {
                            is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                            is ExploreRoute -> currentDestination?.hasRoute<ExploreRoute>() == true
                            is EditorRoute -> currentDestination?.hasRoute<EditorRoute>() == true
                            is FavoritesRoute -> currentDestination?.hasRoute<FavoritesRoute>() == true
                            is SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                            else -> false
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && !isPreviewScreen && !isEditorScreen) {
                        LiquidGlassBottomBar(
                            tabs = tabs,
                            isSelected = { tab ->
                                when (tab.route) {
                                    is HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                    is ExploreRoute -> currentDestination?.hasRoute<ExploreRoute>() == true
                                    is EditorRoute -> currentDestination?.hasRoute<EditorRoute>() == true
                                    is FavoritesRoute -> currentDestination?.hasRoute<FavoritesRoute>() == true
                                    is SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                    else -> false
                                }
                            },
                            onSelect = { navigateTopTab(it.route) }
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    enterTransition = { fadeIn(animationSpec = tween(180)) },
                    exitTransition = { fadeOut(animationSpec = tween(180)) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .let { mod ->
                            if (isEditorScreen || isPreviewScreen) mod.windowInsetsPadding(WindowInsets.navigationBars)
                            else mod
                        }
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            recentProjects = recentProjects,
                            curatedQuickPicks = exploreState.wallpapers,
                            onPickPhoto = { mode -> launchPhotoPicker(mode) },
                            onOpenEditor = { navigateTopTab(EditorRoute) },
                            onOpenExplore = { navigateTopTab(ExploreRoute) },
                            onOpenProject = { project ->
                                viewModel.loadProjectIntoEditor(project)
                                navigateTopTab(EditorRoute)
                            },
                            onToggleFavoriteProject = { viewModel.toggleProjectFavorite(it) },
                            onSelectCurated = { wallpaper ->
                                viewModel.loadCuratedWallpaper(wallpaper)
                                navigateTopTab(EditorRoute)
                            }
                        )
                    }

                    composable<ExploreRoute> {
                        ExploreScreen(
                            state = exploreState,
                            effectThumbnails = editorState.effectThumbnails,
                            favoriteEffectIds = favoriteEffectIds,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::selectCategory,
                            onSelectSort = viewModel::selectSortOrder,
                            onSelectWallpaperForEditor = { wallpaper ->
                                viewModel.loadCuratedWallpaper(wallpaper)
                                navigateTopTab(EditorRoute)
                            },
                            onSelectEffectForEditor = { preset ->
                                viewModel.selectEffectPreset(preset)
                                navigateTopTab(EditorRoute)
                            },
                            onToggleFavoriteEffect = viewModel::toggleFavoriteEffect
                        )
                    }

                    composable<EditorRoute> {
                        EditorScreen(
                            state = editorState,
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navigateTopTab(HomeRoute)
                                }
                            },
                            onPickPhoto = { launchPhotoPicker(null) },
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onSave = { viewModel.saveWallpaperProject(markFavorite = false) },
                            onApplyPreview = { navController.navigate(WallpaperPreviewRoute) },
                            onReset = viewModel::resetEdits,
                            onSwitchMode = viewModel::switchBlurMode,
                            onSelectEffect = viewModel::selectEffectPreset,
                            onUpdateParams = viewModel::updateParams,
                            onCommitSliderCheckpoint = viewModel::commitSliderCheckpoint,
                            onToggleBeforeAfter = viewModel::toggleBeforeAfter,
                            onToggleManualMask = viewModel::toggleManualMaskEditor,
                            onSetBrushAction = viewModel::setMaskBrushAction,
                            onPaintMaskAt = viewModel::paintMaskAt,
                            onRerunSegmentation = viewModel::rerunSubjectDetection
                        )
                    }

                    composable<FavoritesRoute> {
                        FavoritesScreen(
                            favoriteProjects = favoriteProjects,
                            allProjects = allProjects,
                            favoriteEffectIds = favoriteEffectIds,
                            effectThumbnails = editorState.effectThumbnails,
                            onOpenProject = { project ->
                                viewModel.loadProjectIntoEditor(project)
                                navigateTopTab(EditorRoute)
                            },
                            onToggleProjectFavorite = viewModel::toggleProjectFavorite,
                            onDeleteProject = viewModel::deleteProject,
                            onSelectEffect = { preset ->
                                viewModel.selectEffectPreset(preset)
                                navigateTopTab(EditorRoute)
                            },
                            onToggleFavoriteEffect = viewModel::toggleFavoriteEffect,
                            onExploreClick = { navigateTopTab(ExploreRoute) }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            settings = settings,
                            cacheSizeBytes = cacheSizeBytes,
                            onSelectTheme = viewModel::setThemeMode,
                            onSelectQuality = viewModel::setImageQuality,
                            onSelectResolution = viewModel::setExportResolution,
                            onToggleGpu = viewModel::setGpuAcceleration,
                            onClearCache = viewModel::clearCache,
                            onClearHistory = viewModel::clearAllHistory
                        )
                    }

                    composable<WallpaperPreviewRoute> {
                        WallpaperPreviewScreen(
                            state = editorState,
                            onBack = { navController.popBackStack() },
                            onSave = { viewModel.saveWallpaperProject(markFavorite = false) },
                            onApplyTarget = viewModel::applyWallpaper
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBottomBar(
    tabs: List<BottomTabItem>,
    isSelected: (BottomTabItem) -> Boolean,
    onSelect: (BottomTabItem) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        MaterialTheme.colorScheme.background.copy(alpha = 0.98f)
                    )
                )
            )
            .border(width = 0.5.dp, color = Color.White.copy(alpha = 0.14f))
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            windowInsets = WindowInsets.navigationBars,
            tonalElevation = 0.dp
        ) {
            tabs.forEach { tab ->
                val selected = isSelected(tab)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab) },
                    icon = {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyanAccent,
                        selectedTextColor = CyanAccent,
                        indicatorColor = CyanAccent.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag(tab.testTag)
                )
            }
        }
    }
}
