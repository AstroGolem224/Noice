package de.noice.app.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.ui.CaptureState
import de.noice.app.ui.formatDuration

@Composable
internal fun RecordingScreen(
    state: CaptureState.Recording,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
) {
    // Display während der Aufnahme anlassen – kein Display-Timeout mitten
    // im Diktat (P26).
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(R.string.recording_offline_chip)) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = {}, label = { Text(state.sttModel.label) })
                    AssistChip(onClick = {}, label = { Text(state.language.label) })
                }
            }
            Spacer(Modifier.height(36.dp))
            Text(
                formatDuration(state.elapsedMs),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Light,
            )
            Spacer(Modifier.height(12.dp))
            if (state.isPaused) {
                Text(
                    stringResource(R.string.recording_paused),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                LinearProgressIndicator(
                    progress = { (state.audioLevel * 5f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                state.audioQuality.label,
                style = MaterialTheme.typography.labelMedium,
                color = when (state.audioQuality) {
                    de.noice.app.audio.AudioQuality.GOOD -> MaterialTheme.colorScheme.primary
                    de.noice.app.audio.AudioQuality.TOO_QUIET ->
                        MaterialTheme.colorScheme.onSurfaceVariant
                    de.noice.app.audio.AudioQuality.CLIPPING -> MaterialTheme.colorScheme.error
                },
            )
            Spacer(Modifier.height(24.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(28.dp),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(24.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    item {
                        if (state.committedText.isBlank() && state.partialText.isBlank()) {
                            Text(
                                stringResource(R.string.recording_listening),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                state.committedText,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            if (state.partialText.isNotBlank()) {
                                Text(
                                    state.partialText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.62f),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledIconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.size(64.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        if (state.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = stringResource(
                            if (state.isPaused) {
                                R.string.recording_resume
                            } else {
                                R.string.recording_pause
                            },
                        ),
                        modifier = Modifier.size(30.dp),
                    )
                }
                FilledIconButton(
                    onClick = onStop,
                    modifier = Modifier.size(76.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = stringResource(R.string.recording_stop),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Text(
                stringResource(
                    if (state.isPaused) {
                        R.string.recording_resume_or_stop
                    } else {
                        R.string.recording_pause_or_stop
                    },
                ),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
