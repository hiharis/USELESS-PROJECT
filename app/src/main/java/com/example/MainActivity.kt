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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.DebugSnapshot
import com.example.data.InputTab
import com.example.data.Mood
import com.example.data.MusicRegion
import com.example.data.ScanMode
import com.example.data.Song
import com.example.data.VoiceEvent
import com.example.data.VoiceRecognizerController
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

    val voiceController = remember(context) {
        VoiceRecognizerController(context) { event ->
            when (event) {
                VoiceEvent.Ready -> viewModel.setVoiceListening(true)
                is VoiceEvent.PartialText -> viewModel.onVoicePartialResult(event.text)
                is VoiceEvent.FinalText -> viewModel.onVoiceFinalResult(event.text)
                is VoiceEvent.Error -> viewModel.onVoiceError(event.message)
            }
        }
    }

    // Stop listening if the user leaves the Voice tab or the screen is disposed
    LaunchedEffect(state.selectedTab) {
        if (state.selectedTab != InputTab.VOICE && state.isListening) {
            voiceController.stopAndRelease()
            viewModel.setVoiceListening(false)
        }
    }
    DisposableEffect(voiceController) {
        onDispose { voiceController.stopAndRelease() }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.openScanner(pendingMode)
        } else {
            viewModel.showError(context.getString(R.string.camera_permission_denied))
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setVoiceListening(true)
            voiceController.startListening()
        } else {
            viewModel.onVoiceError(context.getString(R.string.voice_permission_denied))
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
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun handleMicClick() {
        if (state.isListening) {
            voiceController.stopListening()
            viewModel.setVoiceListening(false)
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (!voiceController.isAvailable()) {
                viewModel.onVoiceError(context.getString(R.string.voice_unavailable))
            } else {
                viewModel.setVoiceListening(true)
                voiceController.startListening()
            }
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                isOnDeviceVoiceAvailable = voiceController.isOnDevicePreferred,
                onSelectTab = viewModel::selectTab,
                onSelectRegion = viewModel::selectRegion,
                onPrimaryCameraClick = {
                    val mode = if (state.isCalibrated) ScanMode.SCAN else ScanMode.CALIBRATE
                    requestCameraAndOpen(mode)
                },
                onRecalibrateClick = { requestCameraAndOpen(ScanMode.CALIBRATE) },
                onMicClick = ::handleMicClick,
                onTextChange = viewModel::updateTextInput,
                onSubmitText = viewModel::submitTextMood,
                onToggleDebug = viewModel::toggleDebug,
                onSelectMoodChip = viewModel::selectMoodManually,
                onSongClick = { song ->
                    openYouTubeSearch(
                        context = context,
                        queryText = "${song.title} ${song.artist}",
                        onError = { viewModel.showError(context.getString(R.string.no_youtube_app)) },
                    )
                },
                onMoreOnYouTubeClick = {
                    val query = "${state.currentMood.apiKey} ${state.selectedRegion.label} songs"
                    openYouTubeSearch(
                        context = context,
                        queryText = query,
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
    isOnDeviceVoiceAvailable: Boolean,
    onSelectTab: (InputTab) -> Unit,
    onSelectRegion: (MusicRegion) -> Unit,
    onPrimaryCameraClick: () -> Unit,
    onRecalibrateClick: () -> Unit,
    onMicClick: () -> Unit,
    onTextChange: (String) -> Unit,
    onSubmitText: () -> Unit,
    onToggleDebug: (Boolean) -> Unit,
    onSelectMoodChip: (Mood) -> Unit,
    onSongClick: (Song) -> Unit,
    onMoreOnYouTubeClick: () -> Unit,
    onDismissError: () -> Unit,
    onDismissInfo: () -> Unit,
) {
    val palette = LocalMoodPalette.current
    val showBottomRoundButton = state.selectedTab == InputTab.CAMERA || state.selectedTab == InputTab.VOICE
    val bottomScrollPadding = if (showBottomRoundButton) 148.dp else 28.dp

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
                    bottom = bottomScrollPadding,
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
                            if (state.selectedTab == InputTab.CAMERA) {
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
                            }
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

                // Music region preference selector: Pakistani | Indian | American | European
                item {
                    RegionSelectorChips(
                        selectedRegion = state.selectedRegion,
                        onSelectRegion = onSelectRegion,
                    )
                }

                // Input Selector: Camera | Voice | Text
                item {
                    InputSelectorTabs(
                        selectedTab = state.selectedTab,
                        onSelectTab = onSelectTab,
                    )
                }

                // Shared Mood Card
                item {
                    MoodCard(
                        state = state,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Tab-specific input area for Voice and Text
                if (state.selectedTab == InputTab.VOICE) {
                    item {
                        VoiceTranscriptCard(
                            isListening = state.isListening,
                            recognizedText = state.recognizedText,
                            isOnDevice = isOnDeviceVoiceAvailable,
                        )
                    }
                }

                if (state.selectedTab == InputTab.TEXT) {
                    item {
                        TextMoodInputCard(
                            value = state.textInput,
                            isLoading = state.isLoading,
                            onValueChange = onTextChange,
                            onSubmit = onSubmitText,
                        )
                    }
                }

                // Success banner after calibration
                item {
                    AnimatedVisibility(visible = state.infoBanner != null) {
                        state.infoBanner?.let { msg ->
                            InfoBanner(message = msg, onDismiss = onDismissInfo)
                        }
                    }
                }

                // Error banner (with quick "Use Text" button when Voice hits an error)
                item {
                    AnimatedVisibility(visible = state.errorMessage != null) {
                        state.errorMessage?.let { msg ->
                            ErrorBanner(
                                message = msg,
                                showUseTextAction = state.errorSuggestsTextTab && state.selectedTab != InputTab.TEXT,
                                onUseText = { onSelectTab(InputTab.TEXT) },
                                onDismiss = onDismissError,
                            )
                        }
                    }
                }

                // Optional debug card displaying camera measurements or text/voice keywords + Python scores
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
                        if (state.isCalibrated && state.selectedTab == InputTab.CAMERA) {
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
                                .padding(vertical = 36.dp),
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
                    item {
                        MoreOnYouTubeButton(
                            mood = state.currentMood,
                            region = state.selectedRegion,
                            onClick = onMoreOnYouTubeClick,
                        )
                    }
                }
            }

            // Large round bottom-center action button (Camera or Voice)
            when (state.selectedTab) {
                InputTab.CAMERA -> {
                    val buttonLabel = if (state.isCalibrated) {
                        stringResource(R.string.scan_my_mood)
                    } else {
                        stringResource(R.string.calibrate_neutral)
                    }
                    BottomRoundActionButton(
                        icon = if (state.isCalibrated) Icons.Rounded.CameraAlt else Icons.Rounded.FaceRetouchingNatural,
                        label = buttonLabel,
                        enabled = !state.isLoading,
                        isPulsing = false,
                        testTag = "scan_mood_button",
                        onClick = onPrimaryCameraClick,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }

                InputTab.VOICE -> {
                    BottomRoundActionButton(
                        icon = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        label = stringResource(
                            if (state.isListening) R.string.voice_listening else R.string.voice_tap_to_speak
                        ),
                        enabled = !state.isLoading,
                        isPulsing = state.isListening,
                        testTag = "voice_mic_button",
                        onClick = onMicClick,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }

                InputTab.TEXT -> Unit
            }
        }
    }
}

@Composable
private fun RegionSelectorChips(
    selectedRegion: MusicRegion,
    onSelectRegion: (MusicRegion) -> Unit,
) {
    val palette = LocalMoodPalette.current
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("region_selector_row"),
    ) {
        items(MusicRegion.entries) { region ->
            val isSelected = region == selectedRegion
            FilterChip(
                selected = isSelected,
                onClick = { onSelectRegion(region) },
                label = {
                    Text(
                        text = region.label,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.container,
                    selectedLabelColor = palette.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = palette.primary,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("region_chip_${region.apiKey}"),
            )
        }
    }
}

@Composable
private fun MoreOnYouTubeButton(
    mood: Mood,
    region: MusicRegion,
    onClick: () -> Unit,
) {
    val palette = LocalMoodPalette.current
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.primary.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = palette.container.copy(alpha = 0.35f),
            contentColor = palette.primary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .height(50.dp)
            .testTag("more_on_youtube_button"),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${stringResource(R.string.more_on_youtube)} · ${mood.apiKey} ${region.label}",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InputSelectorTabs(
    selectedTab: InputTab,
    onSelectTab: (InputTab) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .padding(5.dp),
    ) {
        InputTabButton(
            label = stringResource(R.string.tab_camera),
            icon = Icons.Rounded.CameraAlt,
            selected = selectedTab == InputTab.CAMERA,
            onClick = { onSelectTab(InputTab.CAMERA) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_camera"),
        )
        InputTabButton(
            label = stringResource(R.string.tab_voice),
            icon = Icons.Rounded.Mic,
            selected = selectedTab == InputTab.VOICE,
            onClick = { onSelectTab(InputTab.VOICE) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_voice"),
        )
        InputTabButton(
            label = stringResource(R.string.tab_text),
            icon = Icons.Rounded.EditNote,
            selected = selectedTab == InputTab.TEXT,
            onClick = { onSelectTab(InputTab.TEXT) },
            modifier = Modifier
                .weight(1f)
                .testTag("tab_text"),
        )
    }
}

@Composable
private fun InputTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMoodPalette.current
    Surface(
        onClick = onClick,
        color = if (selected) palette.container else Color.Transparent,
        shape = RoundedCornerShape(13.dp),
        modifier = modifier
            .height(48.dp)
            .then(
                if (selected) Modifier.border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                else Modifier
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun VoiceTranscriptCard(
    isListening: Boolean,
    recognizedText: String,
    isOnDevice: Boolean,
) {
    val palette = LocalMoodPalette.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isListening) 1.5.dp else 1.dp,
                color = if (isListening) palette.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp),
            )
            .testTag("voice_transcript_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.voice_heard_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                )
                if (isOnDevice) {
                    Text(
                        text = stringResource(R.string.voice_on_device_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessGreen,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    recognizedText.isNotBlank() -> "“$recognizedText”"
                    isListening -> stringResource(R.string.voice_listening)
                    else -> stringResource(R.string.mood_prompt_voice)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (recognizedText.isNotBlank()) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun TextMoodInputCard(
    value: String,
    isLoading: Boolean,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val palette = LocalMoodPalette.current
    val focusManager = LocalFocusManager.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(stringResource(R.string.text_input_label)) },
                placeholder = { Text(stringResource(R.string.text_input_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        onSubmit()
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mood_text_input"),
            )
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSubmit()
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("find_songs_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.find_my_songs),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun BottomRoundActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    isPulsing: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMoodPalette.current
    val pulseScale = if (isPulsing) {
        val transition = rememberInfiniteTransition(label = "micPulse")
        val anim by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(650),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "micScale",
        )
        anim
    } else {
        1f
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 18.dp),
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            color = palette.primary,
            shape = CircleShape,
            shadowElevation = 10.dp,
            modifier = Modifier
                .scale(pulseScale)
                .size(80.dp)
                .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                .testTag(testTag),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = palette.onPrimary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = palette.primary,
        )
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
            val promptRes = when (state.selectedTab) {
                InputTab.CAMERA -> if (!state.isCalibrated) R.string.mood_prompt_calibrate else R.string.mood_prompt_before_scan
                InputTab.VOICE -> R.string.mood_prompt_voice
                InputTab.TEXT -> R.string.mood_prompt_text
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Text(
                    text = when {
                        state.hasDetectedOnce -> mood.emoji
                        state.selectedTab == InputTab.VOICE -> "🎤"
                        state.selectedTab == InputTab.TEXT -> "💬"
                        !state.isCalibrated -> "🙂"
                        else -> "🎧"
                    },
                    fontSize = 48.sp,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.hasDetectedOnce) mood.label else stringResource(promptRes),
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
                    text = "Run a Camera, Voice, or Text scan to inspect Python scores.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (snapshot.source == "camera") {
                Text(
                    text = "source=camera  region=${snapshot.region.apiKey}  frames=${snapshot.frameCount}  calibrated=${snapshot.calibrated}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = listOf(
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
            } else {
                Text(
                    text = "source=${snapshot.source}  region=${snapshot.region.apiKey}  text=\"${snapshot.inputText.orEmpty()}\"",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "matches: ${snapshot.matchedWords.ifEmpty { listOf("none") }.joinToString(", ")}",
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
    showUseTextAction: Boolean,
    onUseText: () -> Unit,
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
        Column(modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = if (showUseTextAction) 4.dp else 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
            if (showUseTextAction) {
                TextButton(
                    onClick = onUseText,
                    modifier = Modifier
                        .padding(start = 24.dp)
                        .testTag("error_use_text_button"),
                ) {
                    Text(
                        text = stringResource(R.string.switch_to_text),
                        color = StatusError,
                    )
                }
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
 * Opens a YouTube search for [queryText] using an ACTION_VIEW intent.
 */
private fun openYouTubeSearch(
    context: Context,
    queryText: String,
    onError: () -> Unit,
) {
    val query = Uri.encode(queryText)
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
