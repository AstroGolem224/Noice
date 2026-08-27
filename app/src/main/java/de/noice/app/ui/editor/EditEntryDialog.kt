package de.noice.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.noice.app.NoiceApplication
import de.noice.app.R
import de.noice.app.data.CleanupActionType
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.EntryRevisionEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.WorkspaceEntity
import de.noice.app.tts.TtsErrorReason
import de.noice.app.tts.TtsState
import de.noice.app.ui.GlassPane
import de.noice.app.ui.entryKindLabel

@Composable
internal fun EditEntryDialog(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    derivedTexts: List<DerivedTextEntity>,
    workspaces: List<WorkspaceEntity>,
    revisions: List<EntryRevisionEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String?) -> Unit,
    onMark: (String, Int, Int) -> Unit,
    onDeleteMark: (EntryMarkEntity) -> Unit,
    onLoadRevisions: () -> Unit,
    onRestoreRevision: (String) -> Unit,
    aiBusy: Boolean,
    onSummarize: () -> Unit,
    onSuggestions: () -> Unit,
    onAskNote: () -> Unit,
    onBrainstorm: () -> Unit,
    onDecisionTree: () -> Unit,
    onCondense: () -> Unit,
    onOpenDerived: (DerivedTextEntity) -> Unit,
    onDeleteDerived: (DerivedTextEntity) -> Unit,
    onOpenWorkspace: (WorkspaceEntity) -> Unit,
    onDeleteWorkspace: (WorkspaceEntity) -> Unit,
    onCleanupAction: (DerivedTextEntity, CleanupActionType) -> Unit,
    onUndoCleanup: (DerivedTextEntity) -> Unit,
) {
    val context = LocalContext.current
    val navigationMode = remember(context) { navigationMode(context) }
    val reportedNavigationInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    // Some Xiaomi dialog windows report a consumed/zero Compose bottom inset
    // despite drawing behind the three-button navigation bar.
    val editorBottomSafety = maxOf(
        reportedNavigationInset,
        if (navigationMode == 2) 24.dp else 64.dp,
    )
    var title by remember(entry.id) { mutableStateOf(entry.title) }
    var transcript by remember(entry.id) { mutableStateOf(TextFieldValue(entry.transcript)) }
    var taskPriority by remember(entry.id) { mutableStateOf(entry.taskPriority.toString()) }
    var dueDate by remember(entry.id) { mutableStateOf(entry.dueDate.orEmpty()) }
    var pendingCleanup by remember(entry.id) {
        mutableStateOf<Pair<DerivedTextEntity, CleanupActionType>?>(null)
    }
    var showHistory by remember(entry.id) { mutableStateOf(false) }
    // Lokale Vorlese-Funktion (P47): Der Speaker gehört dem AppContainer;
    // der Dialog sammelt nur den Status und stoppt die Ausgabe beim Schließen.
    val speaker = remember {
        (context.applicationContext as NoiceApplication).container.noiceSpeaker
    }
    val ttsState by speaker.state.collectAsStateWithLifecycle()
    DisposableEffect(Unit) {
        onDispose { speaker.stop() }
    }
    Dialog(
        onDismissRequest = onDismiss,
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
                .padding(
                    start = 12.dp,
                    top = 12.dp,
                    end = 12.dp,
                    bottom = editorBottomSafety + 12.dp,
                ),
            radius = 28.dp,
            padding = PaddingValues(0.dp),
            elevated = true,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, top = 12.dp, end = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.editor_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            entryKindLabel(entry.kind),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    TextButton(
                        onClick = {
                            onLoadRevisions()
                            showHistory = true
                        },
                    ) {
                        Text(stringResource(R.string.history_button))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.editor_close),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_title)) },
                    singleLine = true,
                )
                TaskMetadataFields(entry.kind, taskPriority, { taskPriority = it }, dueDate, { dueDate = it })
                OutlinedTextField(
                    value = transcript,
                    onValueChange = { transcript = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    label = { Text(stringResource(R.string.field_text)) },
                )
                TtsControl(
                    state = ttsState,
                    onSpeak = { speaker.speak("$title. ${transcript.text}", entry.language) },
                    onStop = speaker::stop,
                )
                OutlinedButton(
                    onClick = {
                        onMark(
                            transcript.text,
                            transcript.selection.min,
                            transcript.selection.max,
                        )
                    },
                    enabled = !transcript.selection.collapsed,
                ) {
                    Text(stringResource(R.string.editor_mark_important))
                }
                AiActionPanel(
                    enabled = !aiBusy,
                    onSummarize = onSummarize,
                    onSuggestions = onSuggestions,
                    onAskNote = onAskNote,
                    onBrainstorm = onBrainstorm,
                    onDecisionTree = onDecisionTree,
                    onCondense = onCondense,
                )
                SavedAiContentSection(
                    derivedTexts = derivedTexts,
                    workspaces = workspaces,
                    onOpenDerived = onOpenDerived,
                    onDeleteDerived = onDeleteDerived,
                    onOpenWorkspace = onOpenWorkspace,
                    onDeleteWorkspace = onDeleteWorkspace,
                    onCleanupAction = { artifact, action ->
                        pendingCleanup = artifact to action
                    },
                    onUndoCleanup = onUndoCleanup,
                )
                marks.forEach { mark ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(
                                when (mark.status) {
                                    "ORPHANED" -> R.string.mark_orphaned
                                    "AMBIGUOUS" -> R.string.mark_ambiguous
                                    else -> R.string.mark_important
                                },
                                mark.selectedText,
                            ),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (
                                mark.status == "ORPHANED" || mark.status == "AMBIGUOUS"
                            ) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                        IconButton(onClick = { onDeleteMark(mark) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.mark_remove),
                            )
                        }
                    }
                }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                    tonalElevation = 8.dp,
                ) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 16.dp,
                                    top = 12.dp,
                                    end = 16.dp,
                                    bottom = 16.dp,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp),
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Button(
                                onClick = {
                                    val priority = taskPriority.toIntOrNull()?.coerceIn(0, 2) ?: 0
                                    val parsedDueDate = dueDate.takeIf(String::isNotBlank)
                                        ?.takeIf { runCatching { java.time.LocalDate.parse(it) }.isSuccess }
                                    onSave(title, transcript.text, priority, parsedDueDate)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp),
                            ) {
                                Text(stringResource(R.string.action_save))
                            }
                        }
                    }
                }
            }
        }
    }
    if (showHistory) {
        RevisionHistoryDialog(
            currentTitle = title,
            currentTranscript = transcript.text,
            revisions = revisions,
            onDismiss = { showHistory = false },
            onRestore = onRestoreRevision,
        )
    }
    pendingCleanup?.let { (artifact, action) ->
        AlertDialog(
            onDismissRequest = { pendingCleanup = null },
            title = { Text(stringResource(R.string.cleanup_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        when (action) {
                            CleanupActionType.KEEP -> R.string.cleanup_keep
                            CleanupActionType.MERGE -> R.string.cleanup_merge
                            CleanupActionType.ARCHIVE -> R.string.cleanup_archive
                        },
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCleanupAction(artifact, action)
                    pendingCleanup = null
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCleanup = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun TaskMetadataFields(
    kind: EntryKind,
    priority: String,
    onPriorityChange: (String) -> Unit,
    dueDate: String,
    onDueDateChange: (String) -> Unit,
) {
    if (kind != EntryKind.TASK) return
    OutlinedTextField(
        value = priority,
        onValueChange = { onPriorityChange(it.filter(Char::isDigit).take(1)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Priorität (0 normal, 1 hoch, 2 dringend)") },
        singleLine = true,
    )
    OutlinedTextField(
        value = dueDate,
        onValueChange = onDueDateChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Fällig am (JJJJ-MM-TT, keine Erinnerung)") },
        singleLine = true,
        isError = dueDate.isNotBlank() && runCatching { java.time.LocalDate.parse(dueDate) }.isFailure,
    )
}

private fun navigationMode(context: android.content.Context): Int {
    val resourceId = context.resources.getIdentifier(
        "config_navBarInteractionMode",
        "integer",
        "android",
    )
    return if (resourceId == 0) 0 else context.resources.getInteger(resourceId)
}

/**
 * Play/Stop-Steuerung der lokalen Vorlese-Funktion (P47, Hot-Glass, 48-dp-
 * Ziel). Bei fehlender TTS-Engine ist der Button deaktiviert und erklärt den
 * Grund; andere Fehler (z. B. fehlende Offline-Stimme) werden als Text gezeigt,
 * ohne den Button dauerhaft zu sperren.
 */
@Composable
private fun TtsControl(
    state: TtsState,
    onSpeak: () -> Unit,
    onStop: () -> Unit,
) {
    val playing = state is TtsState.Speaking
    val engineMissing = (state as? TtsState.Error)?.reason == TtsErrorReason.NO_ENGINE
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconButton(
            onClick = { if (playing) onStop() else onSpeak() },
            enabled = !engineMissing,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                if (playing) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = stringResource(
                    if (playing) R.string.tts_stop else R.string.tts_play,
                ),
            )
        }
        when (state) {
            is TtsState.Speaking -> Text(
                stringResource(R.string.tts_progress, state.utteranceIndex, state.utteranceCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            is TtsState.Error -> Text(
                stringResource(
                    when (state.reason) {
                        TtsErrorReason.NO_ENGINE -> R.string.tts_error_no_engine
                        TtsErrorReason.LANGUAGE_UNAVAILABLE -> R.string.tts_error_no_voice
                        TtsErrorReason.SYNTHESIS_FAILED -> R.string.tts_error_failed
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            TtsState.Idle -> Text(
                stringResource(R.string.tts_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
