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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Mood
import com.example.data.Song
import com.example.ui.MoodTuneViewModel
import com.example.ui.MoodTunesUiState
import com.example.ui.components.CameraScannerView
import com.example.ui.components.SettingsDialog
import com.example.ui.theme.LocalMoodPalette
import com.example.ui.theme.MoodTuneTheme
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer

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

    // Runtime camera permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openCamera()
        } else {
            viewModel.showError(context.getString(R.string.camera_permission_denied))
        }
    }

    fun onScanButtonClick() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.openCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Accent colors smoothly animate between Yellow (Happy), Blue (Sad), Red (Angry), Purple (Neutral)
    MoodTuneTheme(moodPalette = state.currentMood.palette) {
        if (state.showCamera) {
            CameraScannerView(
                onPhotoCaptured = viewModel::uploadMoodPhoto,
                onClose = viewModel::closeCamera,
                onCameraError = viewModel::showError,
            )
        } else {
            MoodTunesMainScreen(
                state = state,
                onOpenSettings = { viewModel.setSettingsDialogVisible(true) },
                onScanClick = ::onScanButtonClick,
                onSelectMoodChip = viewModel::selectMoodManually,
                onSongClick = { song ->
                    openYouTubeSearch(
                        context = context,
                        song = song,
                        onError = { viewModel.showError(context.getString(R.string.no_youtube_app)) },
                    )
                },
                onDismissError = viewModel::clearError,
            )
        }

        if (state.showSettingsDialog) {
            SettingsDialog(
                currentUrl = state.serverUrl,
                onSave = viewModel::saveServerUrl,
                onDismiss = { viewModel.setSettingsDialogVisible(false) },
            )
        }
    }
}

@Composable
private fun MoodTunesMainScreen(
    state: MoodTunesUiState,
    onOpenSettings: () -> Unit,
    onScanClick: () -> Unit,
    onSelectMoodChip: (Mood) -> Unit,
    onSongClick: (Song) -> Unit,
    onDismissError: () -> Unit,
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
            ) {
                // Top bar: app name + settings icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .testTag("settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.settings_content_desc),
                            tint = palette.primary,
                        )
                    }
                }

                // Mood card showing detected emotion, emoji, and short message
                MoodCard(
                    state = state,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Error banner (permission denied, no face found, server unreachable, etc.)
                if (state.errorMessage != null) {
                    Spacer(Modifier.height(12.dp))
                    ErrorBanner(
                        message = state.errorMessage,
                        onDismiss = onDismissError,
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Four manual backup mood chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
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

                Spacer(Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.songs_heading),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(Modifier.height(10.dp))

                // Scrollable song list (leaves room at bottom for the round camera button)
                if (state.songs.isEmpty() && !state.isLoading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 120.dp),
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
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 140.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        items(state.songs) { song ->
                            SongRowCard(
                                song = song,
                                onClick = { onSongClick(song) },
                            )
                        }
                    }
                }
            }

            // Large round "Scan my mood" camera button at the bottom center
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
            ) {
                Surface(
                    onClick = onScanClick,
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
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = stringResource(R.string.scan_my_mood),
                            tint = palette.onPrimary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.scan_my_mood),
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
                    text = stringResource(R.string.reading_mood),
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
                    text = if (state.hasDetectedOnce) mood.emoji else "🎧",
                    fontSize = 48.sp,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.hasDetectedOnce) {
                            state.detectedEmotion ?: mood.label
                        } else {
                            stringResource(R.string.mood_prompt_before_scan)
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
