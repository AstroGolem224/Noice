package de.noice.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.ai.CloudAiConfiguration
import de.noice.app.ai.CloudAiProvider

@Composable
internal fun CloudAiSettingsDialog(
    configuration: CloudAiConfiguration,
    onDismiss: () -> Unit,
    onSave: (CloudAiProvider, String, String?) -> Unit,
) {
    var provider by remember(configuration.provider) {
        mutableStateOf(configuration.provider)
    }
    var model by remember(configuration.provider, configuration.model) {
        mutableStateOf(configuration.model)
    }
    var apiKey by remember { mutableStateOf("") }
    var removeStoredKey by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Cloud, contentDescription = null) },
        title = { Text(stringResource(R.string.settings_cloud_title)) },
        text = {
            LazyColumn(
                modifier = Modifier.height(470.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(stringResource(R.string.cloud_dialog_intro))
                }
                items(CloudAiProvider.entries) { candidate ->
                    FilterChip(
                        selected = provider == candidate,
                        onClick = {
                            provider = candidate
                            model = candidate.defaultModel
                            apiKey = ""
                            removeStoredKey = false
                        },
                        label = { Text(candidate.label) },
                    )
                }
                item {
                    Text(
                        stringResource(R.string.cloud_model_section),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                items(provider.modelSuggestions) { candidate ->
                    AssistChip(
                        onClick = { model = candidate },
                        label = { Text(candidate) },
                    )
                }
                item {
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.cloud_model_name_label)) },
                        singleLine = true,
                    )
                }
                item {
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = {
                            apiKey = it
                            removeStoredKey = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                stringResource(
                                    if (
                                        configuration.hasApiKey &&
                                        provider == configuration.provider
                                    ) {
                                        R.string.cloud_api_key_new
                                    } else {
                                        R.string.cloud_api_key
                                    },
                                ),
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                }
                if (configuration.hasApiKey && provider == configuration.provider) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = removeStoredKey,
                                onCheckedChange = {
                                    removeStoredKey = it
                                    if (it) apiKey = ""
                                },
                            )
                            Text(stringResource(R.string.cloud_key_delete))
                        }
                    }
                }
                item {
                    Text(
                        stringResource(R.string.cloud_key_security_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val replacement = when {
                        removeStoredKey -> ""
                        apiKey.isNotBlank() -> apiKey
                        else -> null
                    }
                    onSave(provider, model, replacement)
                },
                enabled = model.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
