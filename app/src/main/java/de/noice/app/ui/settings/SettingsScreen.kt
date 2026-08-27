@file:Suppress("MaxLineLength")

package de.noice.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.ai.CloudAiConfiguration
import de.noice.app.ai.CloudAiProvider
import de.noice.app.speaker.SpeakerSettingsState
import de.noice.app.speaker.TitaNetModel
import de.noice.app.ui.GlassPane
import de.noice.app.ui.ModelReadiness
import de.noice.app.ui.NoiceBackdrop
import de.noice.app.ui.glass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    cloudConfiguration: CloudAiConfiguration,
    speakerState: SpeakerSettingsState,
    onBack: () -> Unit,
    onSaveCloudConfiguration: (CloudAiProvider, String, String?) -> Unit,
    onSetSpeakerEnabled: (Boolean) -> Unit,
    onInstallTitaNet: () -> Unit,
    onBackupExport: () -> Unit,
    onBackupImport: () -> Unit,
) {
    var showCloudSettings by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val modelStatus = remember { ModelReadiness.inspect(context) }
    NoiceBackdrop(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.glass(0.84f),
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                stringResource(R.string.settings_title),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(R.string.settings_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    },
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    GlassPane(
                        modifier = Modifier.fillMaxWidth(), radius = 24.dp, padding = PaddingValues(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Lokale Modellbereitschaft", style = MaterialTheme.typography.titleMedium)
                            Text("Nur Status – es werden keine Downloads automatisch gestartet.", style = MaterialTheme.typography.bodySmall)
                            modelStatus.forEach { status ->
                                Text("${if (status.ready) "Bereit" else "Nicht installiert"}: ${status.label}")
                                Text(status.hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item {
                    GlassPane(
                        modifier = Modifier.fillMaxWidth(),
                        radius = 24.dp,
                        padding = PaddingValues(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.QuestionAnswer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.settings_speaker_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        stringResource(
                                            R.string.settings_speaker_subtitle,
                                            TitaNetModel.DISPLAY_NAME,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                Switch(
                                    checked = speakerState.enabled,
                                    onCheckedChange = onSetSpeakerEnabled,
                                    enabled = speakerState.modelInstalled &&
                                        !speakerState.downloading,
                                )
                            }
                            Text(
                                stringResource(R.string.settings_speaker_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (speakerState.downloading) {
                                LinearProgressIndicator(
                                    progress = { speakerState.downloadProgress },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    stringResource(
                                        R.string.speaker_download_progress,
                                        (speakerState.downloadProgress * 100).toInt(),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            } else if (!speakerState.modelInstalled) {
                                Button(onClick = onInstallTitaNet) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.speaker_model_download))
                                }
                            } else {
                                Text(
                                    stringResource(R.string.speaker_model_installed),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            speakerState.message?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                stringResource(R.string.speaker_audio_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item {
                    GlassPane(
                        modifier = Modifier.fillMaxWidth(),
                        radius = 24.dp,
                        padding = PaddingValues(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Cloud,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.settings_cloud_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        if (cloudConfiguration.hasApiKey) {
                                            stringResource(
                                                R.string.entry_meta,
                                                cloudConfiguration.provider.label,
                                                cloudConfiguration.model,
                                            )
                                        } else {
                                            stringResource(R.string.cloud_not_configured)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                            Text(
                                stringResource(R.string.settings_cloud_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(onClick = { showCloudSettings = true }) {
                                Icon(Icons.Default.Settings, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.cloud_configure_action))
                            }
                        }
                    }
                }
                item {
                    GlassPane(
                        modifier = Modifier.fillMaxWidth(),
                        radius = 24.dp,
                        padding = PaddingValues(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                stringResource(R.string.backup_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onBackupExport) {
                                    Text(stringResource(R.string.backup_export))
                                }
                                OutlinedButton(onClick = onBackupImport) {
                                    Text(stringResource(R.string.backup_restore))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showCloudSettings) {
        CloudAiSettingsDialog(
            configuration = cloudConfiguration,
            onDismiss = { showCloudSettings = false },
            onSave = { provider, model, key ->
                onSaveCloudConfiguration(provider, model, key)
                showCloudSettings = false
            },
        )
    }
}
