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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.DebugSnapshot
import com.example.data.Mood
import com.example.data.ScanMode
import com.example.data.Song
import com.example.ui.MoodTuneViewModel
import com.example.ui.MoodTunesUiState
import com.example.ui.components.CameraScannerView
import com.example.ui.theme.LocalMoodPalette
import com.example.ui.theme.MoodTuneTheme
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import java.util.Locale

private val SuccessGreen = Color(0xFF4CE0A8)
private val SuccessGreenContainer = Color(0xFF123328)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            MoodTunesApp()
        }
    }
}

@Composable
private fun MoodTunesApp(viewModel: MoodTuneViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingMode by remember { mutableStateOf(ScanMode.SCAN) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openScanner(pendingMode)
        } else {
            viewModel.showError(context.getString(R.string.camera_permission_denied))
        }
    }

    fun requestCameraAndOpen(mode: ScanMode) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.openScanner(mode)
        } else {
            pendingMode = mode
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Accent colors smoothly animate: Yellow (Happy), Blue (Sad), Red (Angry), Purple (Neutral)
    MoodTuneTheme(moodPalette = state.currentMood.palette) {
        val scanMode = state.activeScanMode
        if (scanMode != null) {
            CameraScannerView(
                mode = scanMode,
                onMeasurementsCaptured = { avg, count ->
                    viewModel.onMeasurementsCaptured(scanMode, avg, count)
                },
                onClose = viewModel::closeScanner,
                onCameraError = viewModel::showError,
            )
        } else {
            MoodTunesMainScreen(
                state = state,
                onPrimaryCameraClick = {
                    val mode = if (state.isCalibrated) ScanMode.SCAN else ScanMode.CALIBRATE
                    requestCameraAndOpen(mode)
                },
                onRecalibrateClick = { requestCameraAndOpen(ScanMode.CALIBRATE) },
                onToggleDebug = viewModel::toggleDebug,
                onSelectMoodChip = viewModel::selectMoodManually,
                onSongClick = { song ->
                    openYouTubeSearch(
                        context = context,
                        song = song,
                        onError = { viewModel.showError(context.getString(R.string.no_youtube_app)) },
                    )
                },
                onDismissError = viewModel::clearError,
                onDismissInfo = viewModel::clearInfo,
            )
        }
    }
}

@Composable
private fun MoodTunesMainScreen(
    state: MoodTunesUiState,
    onPrimaryCameraClick: () -> Unit,
    onRecalibrateClick: () -> Unit,
    onToggleDebug: (Boolean) -> Unit,
    onSelectMoodChip: (Mood) -> Unit,
    onSongClick: (Song) -> Unit,
    onDismissError: () -> Unit,
    onDismissInfo: () -> Unit,
) {
    val palette = LocalMoodPalette.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.glow.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.background,
                        )
                    )
                )
                .padding(innerPadding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = 148.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // Top bar: App name + Recalibrate + Debug switch
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onRecalibrateClick,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .testTag("recalibrate_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.recalibrate),
                                    tint = palette.primary,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = CircleShape,
                                modifier = Modifier
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .padding(start = 12.dp, end = 6.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.debug_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Switch(
                                        checked = state.isDebugEnabled,
                                        onCheckedChange = onToggleDebug,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = palette.onPrimary,
                                            checkedTrackColor = palette.primary,
                                        ),
                                        modifier = Modifier.testTag("debug_switch"),
                                    )
                                }
                            }
                        }
                    }
                }

                // Mood card showing calibration prompt, loading spinner, or detected mood
                item {
                    MoodCard(
                        state = state,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Success banner after calibration
                item {
                    AnimatedVisibility(visible = state.infoBanner != null) {
                        state.infoBanner?.let { msg ->
                            InfoBanner(message = msg, onDismiss = onDismissInfo)
                        }
                    }
                }

                // Error banner (permission denied, no face, camera error, or Python error)
                item {
                    AnimatedVisibility(visible = state.errorMessage != null) {
                        state.errorMessage?.let { msg ->
                            ErrorBanner(message = msg, onDismiss = onDismissError)
                        }
                    }
                }

                // Optional debug card displaying raw measurements & Python scores
                item {
                    AnimatedVisibility(visible = state.isDebugEnabled) {
                        DebugMeasurementsCard(snapshot = state.debugSnapshot)
                    }
                }

                // Four manual backup mood chips (call Python get_songs)
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        Mood.entries.forEach { mood ->
                            val isSelected = state.hasDetectedOnce && state.currentMood == mood
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectMoodChip(mood) },
                                label = {
                                    Text(
                                        text = mood.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = mood.palette.container,
                                    selectedLabelColor = mood.palette.primary,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = mood.palette.primary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mood_chip_${mood.apiKey}"),
                            )
                        }
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.songs_heading),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (state.isCalibrated) {
                            Text(
                                text = stringResource(R.string.recalibrate),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onRecalibrateClick)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                if (state.songs.isEmpty() && !state.isLoading) {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 44.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = palette.primary.copy(alpha = 0.65f),
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.empty_songs_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    items(state.songs) { song ->
                        SongRowCard(
                            song = song,
                            onClick = { onSongClick(song) },
                        )
                    }
                }
            }

            // Large round bottom-center button: Calibrate (first use) or Scan my mood
            val buttonLabel = if (state.isCalibrated) {
                stringResource(R.string.scan_my_mood)
            } else {
                stringResource(R.string.calibrate_neutral)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
            ) {
                Surface(
                    onClick = onPrimaryCameraClick,
                    enabled = !state.isLoading,
                    color = palette.primary,
                    shape = CircleShape,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .size(80.dp)
                        .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .testTag("scan_mood_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isCalibrated) Icons.Rounded.CameraAlt else Icons.Rounded.FaceRetouchingNatural,
                            contentDescription = buttonLabel,
                            tint = palette.onPrimary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                )
            }
        }
    }
}

@Composable
private fun MoodCard(
    state: MoodTunesUiState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMoodPalette.current
    val mood = state.currentMood

    Surface(
        color = palette.container.copy(alpha = 0.85f),
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
            .border(1.dp, palette.primary.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
            .testTag("mood_card"),
    ) {
        if (state.isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 30.dp),
            ) {
                CircularProgressIndicator(
                    color = palette.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = state.statusText ?: stringResource(R.string.reading_mood),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Text(
                    text = when {
                        state.hasDetectedOnce -> mood.emoji
                        !state.isCalibrated -> "🙂"
                        else -> "🎧"
                    },
                    fontSize = 48.sp,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            state.hasDetectedOnce -> mood.label
                            !state.isCalibrated -> stringResource(R.string.mood_prompt_calibrate)
                            else -> stringResource(R.string.mood_prompt_before_scan)
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (state.hasDetectedOnce) palette.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    if (state.hasDetectedOnce) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = mood.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DebugMeasurementsCard(snapshot: DebugSnapshot?) {
    val palette = LocalMoodPalette.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.primary.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
            .testTag("debug_card"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Text(
                text = stringResource(R.string.debug_heading),
                style = MaterialTheme.typography.labelLarge,
                color = palette.primary,
            )
            if (snapshot == null) {
                Text(
                    text = "Run a 2-second scan to inspect ML Kit measurements and Python scores.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "frames=${snapshot.frameCount}  calibrated=${snapshot.calibrated}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Measurements (Δ vs neutral):\n" + listOf(
                        "smile",
                        "mouth_corner_height",
                        "eyebrow_height",
                        "eyebrow_gap",
                    ).joinToString("\n") { key ->
                        val m = snapshot.measurements[key] ?: 0.0
                        val b = snapshot.baseline[key] ?: 0.0
                        val d = snapshot.deltas[key] ?: 0.0
                        String.format(Locale.US, "%-19s %.4f (base %.4f, Δ %+.4f)", key, m, b, d)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Scores: " + snapshot.scores.entries.joinToString("  ") { (k, v) ->
                        String.format(Locale.US, "%s=%.2f", k, v)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = palette.primary,
                )
            }
        }
    }
}

@Composable
private fun InfoBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        color = SuccessGreenContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SuccessGreen.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .testTag("info_banner"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = SuccessGreen,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        color = StatusErrorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StatusError.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .testTag("error_banner"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = StatusError,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_error_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SongRowCard(
    song: Song,
    onClick: () -> Unit,
) {
    val palette = LocalMoodPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("song_row"),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(palette.container),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.play_song_content_desc),
                tint = palette.primary,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/**
 * Opens a YouTube search for "<title> <artist>" using an ACTION_VIEW intent.
 */
private fun openYouTubeSearch(
    context: Context,
    song: Song,
    onError: () -> Unit,
) {
    val query = Uri.encode("${song.title} ${song.artist}")
    val url = "https://www.youtube.com/results?search_query=$query"
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError()
    }
}
