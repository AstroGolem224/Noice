package de.noice.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.noice.app.R
import de.noice.app.ai.CloudAiConfiguration
import de.noice.app.data.EntryEntity
import de.noice.app.data.NoteChatMessageEntity
import de.noice.app.ui.GlassPane
import de.noice.app.ui.NoteChatUiState

@Composable
internal fun NoteChatDialog(
    entry: EntryEntity,
    messages: List<NoteChatMessageEntity>,
    state: NoteChatUiState,
    elapsedMs: Long,
    cloudConfiguration: CloudAiConfiguration,
    onAsk: (String, Boolean) -> Unit,
    onCancel: () -> Unit,
    onOpenSettings: () -> Unit,
    onClear: () -> Unit,
    onDismissError: () -> Unit,
    onDismiss: () -> Unit,
) {
    var question by rememberSaveable(entry.id) { mutableStateOf("") }
    var useCloud by rememberSaveable(entry.id) { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.lastOrNull()?.role == "assistant") {
            question = ""
            // Cloud consent is deliberately scoped to one submitted message.
            useCloud = false
        }
    }

    Dialog(
        onDismissRequest = { if (!state.working) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        GlassPane(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(12.dp),
            radius = 28.dp,
            padding = PaddingValues(16.dp),
            elevated = true,
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.QuestionAnswer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.chat_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            entry.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !state.working) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.chat_close),
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.chat_intro),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(messages, key = { it.id }) { message ->
                        val fromUser = message.role == "user"
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (fromUser) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    stringResource(
                                        if (fromUser) R.string.chat_you else R.string.chat_ai,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (fromUser) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondary
                                    },
                                )
                                Text(message.content, style = MaterialTheme.typography.bodyMedium)
                                if (!fromUser) {
                                    Text(
                                        if (message.backend == "CLOUD") {
                                            stringResource(
                                                R.string.chat_backend_cloud,
                                                message.provider,
                                                message.model,
                                            )
                                        } else {
                                            stringResource(R.string.chat_backend_local)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (state.working) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                                Text(
                                    stringResource(
                                        R.string.chat_thinking_elapsed,
                                        stringResource(
                                            if (useCloud) {
                                                R.string.chat_thinking_cloud
                                            } else {
                                                R.string.chat_thinking_local
                                            },
                                        ),
                                        elapsedMs / 1_000,
                                    ),
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = onCancel) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            }
                        }
                    }
                }

                state.errorMessage?.let {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        onClick = onDismissError,
                    ) {
                        Text(
                            it,
                            modifier = Modifier.padding(10.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = useCloud,
                        onCheckedChange = { checked ->
                            useCloud = checked && cloudConfiguration.hasApiKey
                        },
                        enabled = !state.working,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.chat_cloud_toggle))
                        Text(
                            if (useCloud) {
                                stringResource(
                                    R.string.entry_meta,
                                    cloudConfiguration.provider.label,
                                    cloudConfiguration.model,
                                )
                            } else {
                                stringResource(R.string.chat_cloud_off)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onOpenSettings, enabled = !state.working) {
                        Text(stringResource(R.string.settings_title))
                    }
                }
                if (useCloud) {
                    Text(
                        stringResource(
                            R.string.chat_cloud_disclosure,
                            cloudConfiguration.provider.label,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 4_000) question = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.chat_input_label)) },
                    enabled = !state.working,
                    minLines = 2,
                    maxLines = 4,
                    trailingIcon = {
                        IconButton(
                            onClick = { onAsk(question, useCloud) },
                            enabled = question.isNotBlank() && !state.working,
                        ) {
                            Icon(
                                Icons.Default.Send,
                                contentDescription = stringResource(R.string.chat_send),
                            )
                        }
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = { confirmClear = true },
                        enabled = messages.isNotEmpty() && !state.working,
                    ) {
                        Text(stringResource(R.string.chat_clear_history))
                    }
                    TextButton(onClick = onDismiss, enabled = !state.working) {
                        Text(stringResource(R.string.chat_back_to_note))
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.chat_clear_title)) },
            text = { Text(stringResource(R.string.chat_clear_text)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClear()
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
