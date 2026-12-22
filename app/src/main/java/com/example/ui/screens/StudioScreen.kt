package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Mood
import com.example.data.Song
import com.example.ui.MoodTuneUiState
import com.example.ui.components.AmbientSoundwave
import com.example.ui.components.MoodCoverArt
import com.example.ui.components.ScanErrorBanner
import com.example.ui.components.ServerStatusPill
import com.example.ui.theme.LocalMoodPalette
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@Composable
fun StudioScreen(
    state: MoodTuneUiState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onScanCameraClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onSelectMood: (Mood) -> Unit,
    onSelectTrack: (Song) -> Unit,
    onToggleSaveTrack: (Song) -> Unit,
    onRefreshPlaylist: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onRetryScan: (() -> Unit)?,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moodPalette = LocalMoodPalette.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        moodPalette.glow.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.background,
                    ),
                    radius = 1200f,
                )
            )
    ) {
        val isWideLayout = maxWidth >= 700.dp

        if (isWideLayout) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.weight(1.05f),
                ) {
                    item {
                        StudioTopBar(
                            state = state,
                            onOpenServerSettings = onOpenServerSettings,
                        )
                    }
                    item {
                        HeroScanCard(
                            state = state,
                            onScanCameraClick = onScanCameraClick,
                            onPickPhotoClick = onPickPhotoClick,
                        )
                    }
                    item {
                        AnimatedErrorBlock(
                            state = state,
                            onRetryScan = onRetryScan,
                            onOpenServerSettings = onOpenServerSettings,
                            onDismissError = onDismissError,
                        )
                    }
                    item {
                        MoodGridSection(
                            selectedMood = state.selectedMood,
                            onSelectMood = onSelectMood,
                        )
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding + 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(0.95f),
                ) {
                    item {
                        PlaylistHeader(
                            state = state,
                            onRefresh = onRefreshPlaylist,
                        )
                    }
                    itemsIndexed(
                        items = state.playlist,
                        key = { _, song -> "${state.selectedMood.apiKey}:${song.stableId}" },
                    ) { index, song ->
                        TrackRowCard(
                            index = index + 1,
                            song = song,
                            mood = state.selectedMood,
                            isSelected = state.selectedTrack?.stableId == song.stableId &&
                                state.selectedTrackMood == state.selectedMood,
                            isSaved = song.stableId in state.savedSongIds,
                            isVisualizerActive = state.isVisualizerActive,
                            onClick = { onSelectTrack(song) },
                            onToggleSave = { onToggleSaveTrack(song) },
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 10.dp,
                    bottom = bottomPadding + 20.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    StudioTopBar(
                        state = state,
                        onOpenServerSettings = onOpenServerSettings,
                    )
                }
                item {
                    HeroScanCard(
                        state = state,
                        onScanCameraClick = onScanCameraClick,
                        onPickPhotoClick = onPickPhotoClick,
                    )
                }
                item {
                    AnimatedErrorBlock(
                        state = state,
                        onRetryScan = onRetryScan,
                        onOpenServerSettings = onOpenServerSettings,
                        onDismissError = onDismissError,
                    )
                }
                item {
                    MoodCarouselSection(
                        selectedMood = state.selectedMood,
                        onSelectMood = onSelectMood,
                    )
                }
                item {
                    PlaylistHeader(
                        state = state,
                        onRefresh = onRefreshPlaylist,
                    )
                }
                itemsIndexed(
                    items = state.playlist,
                    key = { _, song -> "${state.selectedMood.apiKey}:${song.stableId}" },
                ) { index, song ->
                    TrackRowCard(
                        index = index + 1,
                        song = song,
                        mood = state.selectedMood,
                        isSelected = state.selectedTrack?.stableId == song.stableId &&
                            state.selectedTrackMood == state.selectedMood,
                        isSaved = song.stableId in state.savedSongIds,
                        isVisualizerActive = state.isVisualizerActive,
                        onClick = { onSelectTrack(song) },
                        onToggleSave = { onToggleSaveTrack(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTopBar(
    state: MoodTuneUiState,
    onOpenServerSettings: () -> Unit,
) {
    val moodPalette = LocalMoodPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(moodPalette.container)
                    .border(1.dp, moodPalette.primary.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = moodPalette.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ServerStatusPill(
            status = state.serverStatus,
            onClick = onOpenServerSettings,
        )
    }
}

@Composable
private fun HeroScanCard(
    state: MoodTuneUiState,
    onScanCameraClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
) {
    val palette = LocalMoodPalette.current
    val activeMood = state.selectedMood

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.container.copy(alpha = 0.92f),
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
                    )
                )
            )
            .border(1.dp, palette.primary.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
            .padding(20.dp),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (state.detectedEmotion != null) {
                        Surface(
                            color = palette.primary.copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier
                                .border(1.dp, palette.primary.copy(alpha = 0.4f), CircleShape)
                                .testTag("detected_emotion_chip"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "${state.detectedEmotion.uppercase()} → ${stringResource(activeMood.labelRes).uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(activeMood.labelRes).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (state.isDetecting) {
                            stringResource(R.string.scanning_title)
                        } else {
                            stringResource(R.string.studio_greeting)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (state.isDetecting) {
                            stringResource(R.string.scanning_subtitle)
                        } else {
                            stringResource(activeMood.subtitleRes)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Box(modifier = Modifier.size(96.dp)) {
                    MoodCoverArt(
                        mood = activeMood,
                        size = 88.dp,
                        cornerRadius = 22.dp,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                    if (state.lastScannedImageUri != null) {
                        AsyncImage(
                            model = state.lastScannedImageUri,
                            contentDescription = "Last scanned photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .align(Alignment.BottomStart)
                                .offset(x = (-2).dp, y = 2.dp)
                                .clip(CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                        )
                    }
                    if (state.isDetecting) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(88.dp)
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.Black.copy(alpha = 0.56f)),
                        ) {
                            CircularProgressIndicator(
                                color = palette.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = onScanCameraClick,
                    enabled = !state.isDetecting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("scan_camera_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scan_camera_cta),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
                FilledTonalButton(
                    onClick = onPickPhotoClick,
                    enabled = !state.isDetecting,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("pick_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scan_gallery_cta),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedErrorBlock(
    state: MoodTuneUiState,
    onRetryScan: (() -> Unit)?,
    onOpenServerSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    AnimatedVisibility(
        visible = state.scanError != null,
        enter = fadeIn(tween(220)) + expandVertically(tween(220)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(180)),
    ) {
        state.scanError?.let { msg ->
            ScanErrorBanner(
                message = msg,
                isUnreachable = state.scanErrorIsUnreachable,
                onRetry = onRetryScan,
                onOpenServer = onOpenServerSettings,
                onDismiss = onDismissError,
            )
        }
    }
}

@Composable
private fun MoodCarouselSection(
    selectedMood: Mood,
    onSelectMood: (Mood) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.mood_picker_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(Mood.entries, key = { it.apiKey }) { mood ->
                MoodTileCard(
                    mood = mood,
                    isSelected = mood == selectedMood,
                    onClick = { onSelectMood(mood) },
                    modifier = Modifier.width(126.dp),
                )
            }
        }
    }
}

@Composable
private fun MoodGridSection(
    selectedMood: Mood,
    onSelectMood: (Mood) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.mood_picker_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MoodTileCard(
                mood = Mood.HAPPY,
                isSelected = selectedMood == Mood.HAPPY,
                onClick = { onSelectMood(Mood.HAPPY) },
                modifier = Modifier.weight(1f),
            )
            MoodTileCard(
                mood = Mood.SAD,
                isSelected = selectedMood == Mood.SAD,
                onClick = { onSelectMood(Mood.SAD) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MoodTileCard(
                mood = Mood.ANGRY,
                isSelected = selectedMood == Mood.ANGRY,
                onClick = { onSelectMood(Mood.ANGRY) },
                modifier = Modifier.weight(1f),
            )
            MoodTileCard(
                mood = Mood.NEUTRAL,
                isSelected = selectedMood == Mood.NEUTRAL,
                onClick = { onSelectMood(Mood.NEUTRAL) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MoodTileCard(
    mood: Mood,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (isSelected) mood.palette.primary else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (isSelected) mood.palette.container.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(20.dp),
            )
            .testTag("mood_card_${mood.apiKey}"),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                Image(
                    painter = painterResource(mood.artworkRes),
                    contentDescription = stringResource(mood.labelRes),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(mood.palette.primary)
                            .border(1.5.dp, Color.Black.copy(alpha = 0.5f), CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(mood.labelRes),
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) mood.palette.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = stringResource(mood.mappedEmotionsRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlaylistHeader(
    state: MoodTuneUiState,
    onRefresh: () -> Unit,
) {
    val palette = LocalMoodPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(state.selectedMood.labelRes)} · ${stringResource(R.string.playlist_heading)}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                val isLive = state.isPlaylistFromLiveServer
                val badgeBg = if (isLive) StatusOnlineContainer else StatusWarningContainer
                val badgeFg = if (isLive) StatusOnline else StatusWarning
                Surface(
                    color = badgeBg,
                    shape = CircleShape,
                    modifier = Modifier.border(1.dp, badgeFg.copy(alpha = 0.25f), CircleShape),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(badgeFg)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isLive) R.string.source_live_server else R.string.source_bundled_catalog
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                        )
                    }
                }
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_playlist_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh playlist from server",
                    tint = palette.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (state.isPlaylistLoading) {
            LinearProgressIndicator(
                color = palette.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
private fun TrackRowCard(
    index: Int,
    song: Song,
    mood: Mood,
    isSelected: Boolean,
    isSaved: Boolean,
    isVisualizerActive: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val palette = mood.palette
    val containerColor = if (isSelected) {
        palette.container.copy(alpha = 0.64f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = if (isSelected) {
        palette.primary.copy(alpha = 0.48f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag("track_row_$index"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (isSelected) palette.primary.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                ),
        ) {
            if (isSelected) {
                AmbientSoundwave(
                    isActive = isVisualizerActive,
                    barCount = 4,
                    modifier = Modifier
                        .width(20.dp)
                        .height(16.dp),
                )
            } else {
                Text(
                    text = index.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) palette.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onToggleSave,
            modifier = Modifier.testTag("save_track_button_$index"),
        ) {
            Icon(
                imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(
                    if (isSaved) R.string.remove_saved_track else R.string.save_track
                ),
                tint = if (isSaved) palette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
