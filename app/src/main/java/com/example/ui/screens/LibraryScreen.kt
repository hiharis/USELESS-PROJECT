package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Mood
import com.example.data.SavedSong
import com.example.data.ScanRecord
import com.example.data.Song
import com.example.ui.MoodTuneUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoodCoverArt
import com.example.ui.theme.LocalMoodPalette
import java.text.DateFormat
import java.util.Date

@Composable
fun LibraryScreen(
    state: MoodTuneUiState,
    bottomPadding: Dp,
    onSelectTrack: (Song, Mood) -> Unit,
    onToggleSaveTrack: (Song, Mood) -> Unit,
    onOpenMoodFromHistory: (Mood) -> Unit,
    onClearHistory: () -> Unit,
    onGoToStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val moodPalette = LocalMoodPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp)
            .padding(top = 14.dp),
    ) {
        Text(
            text = stringResource(R.string.library_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(14.dp))

        // Segmented toggle
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(4.dp),
        ) {
            LibrarySegmentButton(
                label = "${stringResource(R.string.library_tab_saved)} (${state.savedSongs.size})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_tab_saved"),
            )
            LibrarySegmentButton(
                label = "${stringResource(R.string.library_tab_history)} (${state.scanHistory.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("library_tab_history"),
            )
        }

        Spacer(Modifier.height(16.dp))

        if (selectedTab == 0) {
            if (state.savedSongs.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.FavoriteBorder,
                    title = stringResource(R.string.empty_saved_title),
                    body = stringResource(R.string.empty_saved_body),
                    actionLabel = stringResource(R.string.go_to_studio),
                    onAction = onGoToStudio,
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.savedSongs, key = { it.stableId }) { saved ->
                        SavedSongCard(
                            saved = saved,
                            onClick = { onSelectTrack(saved.asSong, saved.mood) },
                            onRemove = { onToggleSaveTrack(saved.asSong, saved.mood) },
                        )
                    }
                }
            }
        } else {
            if (state.scanHistory.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.empty_history_title),
                    body = stringResource(R.string.empty_history_body),
                    actionLabel = stringResource(R.string.go_to_studio),
                    onAction = onGoToStudio,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("clear_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = moodPalette.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.clear_history),
                            color = moodPalette.primary,
                        )
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.scanHistory, key = { "${it.timestampMillis}-${it.emotion}" }) { record ->
                        ScanRecordCard(
                            record = record,
                            onOpenMood = { onOpenMoodFromHistory(record.mood) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMoodPalette.current
    Surface(
        onClick = onClick,
        color = if (selected) palette.container else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SavedSongCard(
    saved: SavedSong,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val mood = saved.mood
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        MoodCoverArt(
            mood = mood,
            size = 48.dp,
            cornerRadius = 12.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = saved.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${saved.artist} · ${stringResource(mood.labelRes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = stringResource(R.string.remove_saved_track),
                tint = mood.palette.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ScanRecordCard(
    record: ScanRecord,
    onOpenMood: () -> Unit,
) {
    val mood = record.mood
    val formattedTime = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        .format(Date(record.timestampMillis))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, mood.palette.primary.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenMood)
            .padding(12.dp),
    ) {
        MoodCoverArt(
            mood = mood,
            size = 50.dp,
            cornerRadius = 14.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = mood.palette.primary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "${record.emotion} → ${stringResource(mood.labelRes)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(mood.palette.container),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open ${stringResource(mood.labelRes)} playlist",
                tint = mood.palette.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
