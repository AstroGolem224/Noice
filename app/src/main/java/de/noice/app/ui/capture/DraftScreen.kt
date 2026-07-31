package de.noice.app.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.EntryKind
import de.noice.app.text.FillerWordCleaner
import de.noice.app.ui.CaptureDraft
import de.noice.app.ui.entryKindLabel
import de.noice.app.ui.formatDuration

@Composable
internal fun DraftScreen(
    draft: CaptureDraft,
    onUpdateTitle: (String) -> Unit,
    onUpdateTranscript: (String) -> Unit,
    onUpdateKind: (EntryKind) -> Unit,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onApplyFillerCleanup: () -> Unit,
    onUndoFillerCleanup: () -> Unit,
) {
    var showRaw by rememberSaveable { mutableStateOf(false) }
    var showFillerPreview by rememberSaveable { mutableStateOf(false) }
    val cleanedTranscript = remember(draft.transcript, draft.language) {
        FillerWordCleaner.clean(draft.transcript, draft.language)
    }
    Scaffold(
        topBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 44.dp, end = 24.dp, bottom = 12.dp),
            ) {
                Text(
                    stringResource(R.string.review_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    stringResource(
                        R.string.review_meta,
                        draft.language.label,
                        formatDuration(draft.durationMs),
                        draft.processingModel,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        bottomBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(20.dp),
            ) {
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.review_discard))
                    }
                    Button(onClick = onSave, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EntryKind.entries.forEach { kind ->
                        FilterChip(
                            selected = draft.kind == kind,
                            onClick = { onUpdateKind(kind) },
                            label = {
                                Text(entryKindLabel(kind))
                            },
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cleanedTranscript != draft.transcript) {
                        AssistChip(
                            onClick = { showFillerPreview = true },
                            label = { Text(stringResource(R.string.filler_check)) },
                        )
                    }
                    if (draft.cleanupUndoText != null) {
                        AssistChip(
                            onClick = onUndoFillerCleanup,
                            label = { Text(stringResource(R.string.filler_undo)) },
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = onUpdateTitle,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_title)) },
                    shape = RoundedCornerShape(16.dp),
                )
            }
            item {
                if (draft.rawTranscript.isNotBlank() &&
                    draft.rawTranscript != draft.transcript
                ) {
                    FilterChip(
                        selected = showRaw,
                        onClick = { showRaw = !showRaw },
                        label = {
                            Text(
                                stringResource(
                                    if (showRaw) R.string.show_corrected else R.string.show_raw,
                                ),
                            )
                        },
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = if (showRaw) draft.rawTranscript else draft.transcript,
                    onValueChange = { if (!showRaw) onUpdateTranscript(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    label = {
                        Text(
                            stringResource(
                                if (showRaw) {
                                    R.string.raw_transcript
                                } else {
                                    R.string.corrected_transcript
                                },
                            ),
                        )
                    },
                    readOnly = showRaw,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        }
    }
    if (showFillerPreview) {
        AlertDialog(
            onDismissRequest = { showFillerPreview = false },
            title = { Text(stringResource(R.string.filler_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.filler_preview),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(cleanedTranscript)
                    Text(
                        stringResource(R.string.filler_raw_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onApplyFillerCleanup()
                        showFillerPreview = false
                    },
                ) { Text(stringResource(R.string.action_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { showFillerPreview = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
