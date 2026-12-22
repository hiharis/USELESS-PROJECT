package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Song
import com.example.ui.AppDestination
import com.example.ui.MoodTuneViewModel
import com.example.ui.components.MiniQueueBar
import com.example.ui.components.TrackDetailSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ServerScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.LocalMoodPalette
import com.example.ui.theme.MoodTuneTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            MoodTuneApp()
        }
    }
}

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_ITEMS = listOf(
    NavItem(
        destination = AppDestination.STUDIO,
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_studio",
    ),
    NavItem(
        destination = AppDestination.LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
        testTag = "nav_library",
    ),
    NavItem(
        destination = AppDestination.SERVER,
        labelRes = R.string.nav_server,
        selectedIcon = Icons.Rounded.Dns,
        unselectedIcon = Icons.Outlined.Dns,
        testTag = "nav_server",
    ),
)

@Composable
private fun MoodTuneApp(viewModel: MoodTuneViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCaptureUri
        if (success && captured != null) {
            viewModel.analyzeImage(captured)
        }
    }

    fun launchCameraCapture() {
        val uri = createTempCaptureUri(context)
        if (uri != null) {
            pendingCaptureUri = uri
            runCatching { takePictureLauncher.launch(uri) }
                .onFailure { viewModel.showMessage("Could not open camera on this device.") }
        } else {
            viewModel.showMessage("Could not create temporary file for camera capture.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.showMessage(context.getString(R.string.camera_permission_denied))
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeImage(uri)
        }
    }

    fun handleScanCameraClick() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun handlePickPhotoClick() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    if (state.currentDestination != AppDestination.STUDIO) {
        BackHandler {
            viewModel.navigateTo(AppDestination.STUDIO)
        }
    }

    MoodTuneTheme(moodPalette = state.selectedMood.palette) {
        val palette = LocalMoodPalette.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = state.currentDestination == item.destination
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = palette.primary,
                                        selectedTextColor = palette.primary,
                                        indicatorColor = palette.container,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(item.testTag),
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
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            NAV_ITEMS.forEach { item ->
                                val selected = state.currentDestination == item.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = palette.primary,
                                        selectedTextColor = palette.primary,
                                        indicatorColor = palette.container,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(item.testTag),
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        val showMiniBar = state.selectedTrack != null &&
                            state.currentDestination != AppDestination.SERVER
                        val miniBarClearance = if (showMiniBar) 82.dp else 0.dp

                        when (state.currentDestination) {
                            AppDestination.STUDIO -> StudioScreen(
                                state = state,
                                bottomPadding = miniBarClearance,
                                onScanCameraClick = ::handleScanCameraClick,
                                onPickPhotoClick = ::handlePickPhotoClick,
                                onSelectMood = viewModel::selectMood,
                                onSelectTrack = { song ->
                                    viewModel.selectTrack(song, state.selectedMood, openSheet = true)
                                },
                                onToggleSaveTrack = { song ->
                                    viewModel.toggleSaveTrack(song, state.selectedMood)
                                },
                                onRefreshPlaylist = viewModel::refreshHealthAndPlaylist,
                                onOpenServerSettings = { viewModel.navigateTo(AppDestination.SERVER) },
                                onRetryScan = state.lastScannedImageUri?.let { uri ->
                                    { viewModel.analyzeImage(uri) }
                                },
                                onDismissError = viewModel::dismissScanError,
                            )

                            AppDestination.LIBRARY -> LibraryScreen(
                                state = state,
                                bottomPadding = miniBarClearance,
                                onSelectTrack = { song, mood ->
                                    viewModel.selectTrack(song, mood, openSheet = true)
                                },
                                onToggleSaveTrack = viewModel::toggleSaveTrack,
                                onOpenMoodFromHistory = viewModel::openMoodFromHistory,
                                onClearHistory = viewModel::clearScanHistory,
                                onGoToStudio = { viewModel.navigateTo(AppDestination.STUDIO) },
                            )

                            AppDestination.SERVER -> ServerScreen(
                                state = state,
                                bottomPadding = 0.dp,
                                onSaveAndTest = viewModel::saveAndTestServerUrl,
                                onShowMessage = viewModel::showMessage,
                            )
                        }

                        if (showMiniBar) {
                            val activeSong = state.selectedTrack!!
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                MiniQueueBar(
                                    song = activeSong,
                                    mood = state.selectedTrackMood,
                                    isSaved = activeSong.stableId in state.savedSongIds,
                                    isVisualizerActive = state.isVisualizerActive,
                                    onOpenSheet = { viewModel.setTrackSheetOpen(true) },
                                    onToggleSave = {
                                        viewModel.toggleSaveTrack(activeSong, state.selectedTrackMood)
                                    },
                                    onNext = viewModel::skipNextTrack,
                                )
                            }
                        }
                    }
                }
            }

            if (state.isTrackSheetOpen && state.selectedTrack != null) {
                val activeSong = state.selectedTrack!!
                TrackDetailSheet(
                    song = activeSong,
                    mood = state.selectedTrackMood,
                    isSaved = activeSong.stableId in state.savedSongIds,
                    isVisualizerActive = state.isVisualizerActive,
                    onDismiss = { viewModel.setTrackSheetOpen(false) },
                    onToggleSave = {
                        viewModel.toggleSaveTrack(activeSong, state.selectedTrackMood)
                    },
                    onToggleVisualizer = viewModel::toggleVisualizer,
                    onPrevious = viewModel::skipPreviousTrack,
                    onNext = viewModel::skipNextTrack,
                    onOpenYouTubeMusic = { song ->
                        openExternalMusicSearch(
                            context = context,
                            song = song,
                            urlTemplate = "https://music.youtube.com/search?q=%s",
                            onFailure = { viewModel.showMessage(context.getString(R.string.error_no_music_app)) },
                        )
                    },
                    onOpenSpotify = { song ->
                        openExternalMusicSearch(
                            context = context,
                            song = song,
                            urlTemplate = "https://open.spotify.com/search/%s",
                            onFailure = { viewModel.showMessage(context.getString(R.string.error_no_music_app)) },
                        )
                    },
                    onOpenWebSearch = { song ->
                        openExternalMusicSearch(
                            context = context,
                            song = song,
                            urlTemplate = "https://www.google.com/search?q=%s",
                            onFailure = { viewModel.showMessage(context.getString(R.string.error_no_music_app)) },
                        )
                    },
                )
            }
        }
    }
}

private fun createTempCaptureUri(context: Context): Uri? {
    return runCatching {
        val capturesDir = File(context.cacheDir, "captures").apply { mkdirs() }
        val file = File(capturesDir, "mood_scan_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }.getOrNull()
}

private fun openExternalMusicSearch(
    context: Context,
    song: Song,
    urlTemplate: String,
    onFailure: () -> Unit,
) {
    val encoded = Uri.encode("${song.title} ${song.artist}")
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(String.format(urlTemplate, encoded))).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onFailure()
    }
}
