package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Mood
import com.example.data.MoodPreferences
import com.example.data.ServerStatus
import com.example.ui.MoodTuneUiState
import com.example.ui.components.MoodCoverArt
import com.example.ui.theme.LocalMoodPalette
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@Composable
fun ServerScreen(
    state: MoodTuneUiState,
    bottomPadding: Dp,
    onSaveAndTest: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMoodPalette.current
    val clipboard = LocalClipboardManager.current
    var urlDraft by rememberSaveable { mutableStateOf(state.serverUrl) }
    val copiedMsg = stringResource(R.string.command_copied)
    val uvicornCommand = "uvicorn main:app --host 0.0.0.0 --port 8000"

    LaunchedEffect(state.serverUrl) {
        urlDraft = state.serverUrl
    }

    val isUrlValid = MoodPreferences.isValidServerUrl(urlDraft)

    LazyColumn(
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = bottomPadding + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.server_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.server_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Connection Status Card
        item {
            ServerHealthCard(status = state.serverStatus, currentUrl = state.serverUrl)
        }

        // URL Config Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        label = { Text(stringResource(R.string.server_url_label)) },
                        placeholder = { Text(stringResource(R.string.server_url_placeholder)) },
                        singleLine = true,
                        isError = urlDraft.isNotBlank() && !isUrlValid,
                        supportingText = if (urlDraft.isNotBlank() && !isUrlValid) {
                            { Text(stringResource(R.string.invalid_url_error)) }
                        } else null,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = palette.primary,
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("server_url_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FilterChip(
                            selected = urlDraft.trim().trimEnd('/') == MoodPreferences.DEFAULT_SERVER_URL,
                            onClick = { urlDraft = MoodPreferences.DEFAULT_SERVER_URL },
                            label = { Text(stringResource(R.string.preset_emulator)) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("preset_emulator_chip"),
                        )
                        FilterChip(
                            selected = urlDraft.trim().trimEnd('/') == MoodPreferences.LOCALHOST_SERVER_URL,
                            onClick = { urlDraft = MoodPreferences.LOCALHOST_SERVER_URL },
                            label = { Text(stringResource(R.string.preset_localhost)) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("preset_localhost_chip"),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { onSaveAndTest(urlDraft) },
                        enabled = isUrlValid && state.serverStatus !is ServerStatus.Checking,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_test_server_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.save_and_test),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // Run Locally Command Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.uvicorn_heading),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    ) {
                        Text(
                            text = uvicornCommand,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = palette.primary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(uvicornCommand))
                                onShowMessage(copiedMsg)
                            },
                            modifier = Modifier.testTag("copy_uvicorn_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.copy_command),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Endpoints Reference
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Text(
                        text = stringResource(R.string.endpoints_heading),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    EndpointRow("GET", "/", "Health check returning running status")
                    EndpointRow("GET", "/songs/{mood}", "Returns 5 tracks for happy, sad, angry, neutral")
                    EndpointRow("POST", "/detect", "Multipart photo upload for DeepFace emotion scan")
                }
            }
        }

        // Emotion Mapping Reference
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp),
                ) {
                    Text(
                        text = stringResource(R.string.mood_map_heading),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Mood.entries.forEach { mood ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MoodCoverArt(mood = mood, size = 38.dp, cornerRadius = 10.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(mood.labelRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = mood.palette.primary,
                                )
                                Text(
                                    text = stringResource(mood.mappedEmotionsRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerHealthCard(
    status: ServerStatus,
    currentUrl: String,
) {
    val (bg, fg, icon, title, detail) = when (status) {
        is ServerStatus.Connected -> HealthUi(
            bg = StatusOnlineContainer,
            fg = StatusOnline,
            icon = Icons.Rounded.CheckCircle,
            title = "Server online · ${status.latencyMs} ms",
            detail = "$currentUrl returned {\"status\": \"${status.statusText}\"}",
        )
        is ServerStatus.Offline -> HealthUi(
            bg = StatusWarningContainer,
            fg = StatusWarning,
            icon = Icons.Rounded.CloudOff,
            title = "Server offline",
            detail = status.reason,
        )
        ServerStatus.Checking -> HealthUi(
            bg = MaterialTheme.colorScheme.surfaceContainer,
            fg = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Rounded.Sync,
            title = "Checking connection…",
            detail = currentUrl,
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .padding(16.dp)
            .testTag("server_health_card"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(fg.copy(alpha = 0.14f)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = fg,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class HealthUi(
    val bg: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val detail: String,
)

@Composable
private fun EndpointRow(method: String, path: String, description: String) {
    val palette = LocalMoodPalette.current
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            color = palette.container,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.width(56.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                Text(
                    text = method,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = palette.primary,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = path,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
