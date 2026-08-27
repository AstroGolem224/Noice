package de.noice.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.noice.app.R
import de.noice.app.backup.RestoreMode
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.ui.capture.DraftScreen
import de.noice.app.ui.capture.FinalizingScreen
import de.noice.app.ui.capture.LoadingCaptureScreen
import de.noice.app.ui.capture.RecordingScreen
import de.noice.app.ui.editor.CondenseSourceDialog
import de.noice.app.ui.editor.EditEntryDialog
import de.noice.app.ui.editor.ExportEntryDialog
import de.noice.app.ui.editor.NoteChatDialog
import de.noice.app.ui.home.HomeScreen
import de.noice.app.ui.home.HomeSection
import de.noice.app.ui.settings.SettingsScreen
import de.noice.app.ui.workspace.CriterionWeightEditor
import de.noice.app.ui.workspace.WorkspaceGraphMap
import de.noice.app.ui.workspace.WorkspaceNodeEditor
import java.time.LocalDate

// Die Komplexitäts-Fundstelle war signaturbasiert in der Detekt-Baseline;
// mit den neuen Share-Target-Parametern (P46) greift der Baseline-Eintrag
// nicht mehr, daher hier die fachlich gleiche Unterdrückung als Annotation.
@Suppress("CyclomaticComplexMethod")
@Composable
fun NoiceApp(
    captureViewModel: CaptureViewModel = viewModel(),
    entryListViewModel: EntryListViewModel = viewModel(),
    backupViewModel: BackupViewModel = viewModel(),
    aiViewModel: AiViewModel = viewModel(),
    workspaceViewModel: WorkspaceViewModel = viewModel(),
    noteChatViewModel: NoteChatViewModel = viewModel(),
    searchViewModel: SearchViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel(),
    initialCaptureKind: EntryKind? = null,
    onInitialCaptureConsumed: () -> Unit = {},
    initialSharedText: String? = null,
    onInitialSharedTextConsumed: () -> Unit = {},
) {
    val captureState by captureViewModel.captureState.collectAsStateWithLifecycle()
    val entries by entryListViewModel.entries.collectAsStateWithLifecycle()
    val pendingDeletes by entryListViewModel.pendingDeletes.collectAsStateWithLifecycle()
    val marks by entryListViewModel.marks.collectAsStateWithLifecycle()
    val entryRevisions by entryListViewModel.revisions.collectAsStateWithLifecycle()
    val cleanupLockedEntryIds by entryListViewModel.cleanupLockedEntryIds.collectAsStateWithLifecycle()
    val backupState by backupViewModel.backupState.collectAsStateWithLifecycle()
    val aiState by aiViewModel.aiState.collectAsStateWithLifecycle()
    val aiRunStatus by aiViewModel.aiRunStatus.collectAsStateWithLifecycle()
    val derivedTexts by entryListViewModel.derivedTexts.collectAsStateWithLifecycle()
    val workspaces by workspaceViewModel.workspaces.collectAsStateWithLifecycle()
    val noteChatMessages by noteChatViewModel.noteChatMessages.collectAsStateWithLifecycle()
    val noteChatState by noteChatViewModel.noteChatState.collectAsStateWithLifecycle()
    val cloudAiConfiguration by noteChatViewModel.cloudAiConfiguration.collectAsStateWithLifecycle()
    val speakerSettingsState by settingsViewModel.speakerSettingsState.collectAsStateWithLifecycle()
    val searchState by searchViewModel.searchState.collectAsStateWithLifecycle()
    val selectedLanguage by captureViewModel.language.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Ausstehende Löschungen sofort ausblenden; die Snackbar bietet
    // „Rückgängig“ an, solange das Zeitfenster läuft (P32).
    val visibleEntries = entries.filter { it.id !in pendingDeletes }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(pendingDeletes.keys) {
        // Die zuletzt *gelöschte* Notiz (nicht die zuletzt bearbeitete) –
        // pendingDeletes ist einfüge-geordnet, siehe EntryListViewModel (F42).
        val newest = pendingDeletes.values.lastOrNull() ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = context.getString(
                R.string.entry_deleted_message,
                newest.title.ifBlank { context.getString(R.string.entry_default_title) },
            ),
            actionLabel = context.getString(R.string.action_undo),
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            entryListViewModel.undoDelete(newest.id)
        }
    }
    var section by rememberSaveable { mutableStateOf(HomeSection.INBOX) }
    var editingEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var chattingEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var condenseEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var exportingEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var pendingExport by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingCaptureKind by remember { mutableStateOf(EntryKind.INBOX) }
    var showTextNoteDialog by rememberSaveable { mutableStateOf(false) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var expandedDateSections by rememberSaveable {
        mutableStateOf(arrayListOf(EntryDateSections.todayKey()))
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val content = pendingExport?.second
        if (uri != null && content != null) {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                it.write(content)
            }
        }
        pendingExport = null
    }
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> uri?.let(backupViewModel::exportBackup) }
    val backupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(backupViewModel::prepareRestore) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) captureViewModel.startRecording(pendingCaptureKind)
    }

    val beginCapture: (EntryKind) -> Unit = { kind ->
        pendingCaptureKind = kind
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            captureViewModel.startRecording(kind)
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(initialCaptureKind) {
        initialCaptureKind?.let { kind ->
            onInitialCaptureConsumed()
            beginCapture(kind)
        }
    }

    LaunchedEffect(initialSharedText) {
        initialSharedText?.let { text ->
            onInitialSharedTextConsumed()
            captureViewModel.receiveSharedText(text)
        }
    }

    when (val state = captureState) {
        CaptureState.Idle -> if (showSettingsScreen) {
            SettingsScreen(
                cloudConfiguration = cloudAiConfiguration,
                speakerState = speakerSettingsState,
                onBack = { showSettingsScreen = false },
                onSaveCloudConfiguration = noteChatViewModel::saveCloudAiConfiguration,
                onSetSpeakerEnabled = settingsViewModel::setSpeakerDiarizationEnabled,
                onInstallTitaNet = settingsViewModel::installTitaNet,
                onBackupExport = {
                    backupExportLauncher.launch("noice-backup-${LocalDate.now()}.noice.zip")
                },
                onBackupImport = { backupImportLauncher.launch(arrayOf("application/zip")) },
            )
        } else HomeScreen(
            snackbarHostState = snackbarHostState,
            section = section,
            onSectionChange = { section = it },
            entries = visibleEntries,
            marks = marks,
            searchState = searchState,
            onSearch = searchViewModel::search,
            onSetSearchFacets = searchViewModel::setFacets,
            onSaveSearch = searchViewModel::saveCurrent,
            onApplySavedSearch = searchViewModel::applySaved,
            onDeleteSavedSearch = searchViewModel::removeSaved,
            selectedLanguage = selectedLanguage,
            onLanguageChange = captureViewModel::selectLanguage,
            onCapture = beginCapture,
            onCreateTextNote = { showTextNoteDialog = true },
            onSetKind = entryListViewModel::setKind,
            onToggleDone = entryListViewModel::toggleDone,
            onTogglePinned = entryListViewModel::togglePinned,
            cleanupLockedEntryIds = cleanupLockedEntryIds,
            onRestoreArchived = { entryListViewModel.restoreArchived(it.id) },
            onBulkArchive = entryListViewModel::archiveEntries,
            onDelete = entryListViewModel::delete,
            onEdit = { editingEntry = it },
            onExport = { exportingEntry = it },
            onBackupExport = {
                backupExportLauncher.launch("noice-backup-${LocalDate.now()}.noice.zip")
            },
            onBackupImport = { backupImportLauncher.launch(arrayOf("application/zip")) },
            onOpenSettings = { showSettingsScreen = true },
            expandedDateSections = expandedDateSections,
            onToggleDateSection = { key ->
                expandedDateSections = ArrayList(
                    if (key in expandedDateSections) {
                        expandedDateSections - key
                    } else {
                        expandedDateSections + key
                    },
                )
            },
        )
        CaptureState.Loading -> LoadingCaptureScreen()
        is CaptureState.Recording -> RecordingScreen(
            state = state,
            onTogglePause = captureViewModel::toggleRecordingPause,
            onStop = captureViewModel::stopRecording,
        )
        is CaptureState.Finalizing -> FinalizingScreen(state)
        is CaptureState.Draft -> DraftScreen(
            draft = state.value,
            onUpdateTitle = { captureViewModel.updateDraft(title = it) },
            onUpdateTranscript = { captureViewModel.updateDraft(transcript = it) },
            onUpdateKind = { captureViewModel.updateDraft(kind = it) },
            onSave = captureViewModel::saveDraft,
            onDiscard = captureViewModel::discardDraft,
            onApplyFillerCleanup = captureViewModel::applyFillerCleanup,
            onUndoFillerCleanup = captureViewModel::undoFillerCleanup,
        )
        is CaptureState.Error -> {
            HomeScreen(
                snackbarHostState = snackbarHostState,
                section = section,
                onSectionChange = { section = it },
                entries = visibleEntries,
                marks = marks,
                searchState = searchState,
                onSearch = searchViewModel::search,
                onSetSearchFacets = searchViewModel::setFacets,
                onSaveSearch = searchViewModel::saveCurrent,
                onApplySavedSearch = searchViewModel::applySaved,
                onDeleteSavedSearch = searchViewModel::removeSaved,
                selectedLanguage = selectedLanguage,
                onLanguageChange = captureViewModel::selectLanguage,
                onCapture = beginCapture,
                onCreateTextNote = { showTextNoteDialog = true },
                onSetKind = entryListViewModel::setKind,
                onToggleDone = entryListViewModel::toggleDone,
                onTogglePinned = entryListViewModel::togglePinned,
                cleanupLockedEntryIds = cleanupLockedEntryIds,
                onRestoreArchived = { entryListViewModel.restoreArchived(it.id) },
                onBulkArchive = entryListViewModel::archiveEntries,
                onDelete = entryListViewModel::delete,
                onEdit = { editingEntry = it },
                onExport = { exportingEntry = it },
                onBackupExport = {
                    backupExportLauncher.launch("noice-backup-${LocalDate.now()}.noice.zip")
                },
                onBackupImport = { backupImportLauncher.launch(arrayOf("application/zip")) },
                onOpenSettings = { showSettingsScreen = true },
                expandedDateSections = expandedDateSections,
                onToggleDateSection = { key ->
                    expandedDateSections = ArrayList(
                        if (key in expandedDateSections) {
                            expandedDateSections - key
                        } else {
                            expandedDateSections + key
                        },
                    )
                },
            )
            AlertDialog(
                onDismissRequest = captureViewModel::dismissError,
                title = { Text(stringResource(R.string.recording_error_title)) },
                text = { Text(state.message) },
                confirmButton = {
                    TextButton(onClick = captureViewModel::dismissError) {
                        Text(stringResource(R.string.action_understood))
                    }
                },
            )
        }
    }

    if (showTextNoteDialog) {
        TextNoteDialog(
            language = selectedLanguage,
            onDismiss = { showTextNoteDialog = false },
            onSave = { title, text ->
                entryListViewModel.createTextNote(title, text, selectedLanguage)
                showTextNoteDialog = false
            },
        )
    }

    editingEntry?.let { entry ->
        EditEntryDialog(
            entry = entry,
            marks = marks.filter { it.entryId == entry.id },
            derivedTexts = derivedTexts.filter {
                artifactBelongsToEntry(entry.id, it.entryId, it.sourceEntryIds)
            }.distinctBy { it.id },
            workspaces = workspaces.filter {
                workspaceBelongsToEntry(entry.id, it.sourceEntryIds)
            },
            revisions = entryRevisions,
            onDismiss = { editingEntry = null },
            onSave = { title, transcript, priority, dueDate ->
                if (entry.kind == EntryKind.TASK) {
                    entryListViewModel.updateTaskEntry(entry, title, transcript, priority, dueDate)
                } else {
                    entryListViewModel.updateEntry(entry, title, transcript)
                }
                editingEntry = null
            },
            onMark = { text, start, end -> entryListViewModel.addMark(entry, text, start, end) },
            onDeleteMark = entryListViewModel::deleteMark,
            onLoadRevisions = { entryListViewModel.loadRevisions(entry.id) },
            onRestoreRevision = { revisionId ->
                entryListViewModel.restoreRevision(entry.id, revisionId)
                editingEntry = null
            },
            aiBusy = aiRunStatus != null,
            onSummarize = {
                editingEntry = null
                aiViewModel.summarize(entry)
            },
            onSuggestions = {
                editingEntry = null
                aiViewModel.suggestions(entry)
            },
            onAskNote = {
                editingEntry = null
                chattingEntry = entry
            },
            onBrainstorm = {
                editingEntry = null
                aiViewModel.brainstorm(entry)
            },
            onDecisionTree = {
                editingEntry = null
                aiViewModel.decisionTree(entry)
            },
            onCondense = {
                editingEntry = null
                condenseEntry = entry
            },
            onOpenDerived = entryListViewModel::openDerived,
            onDeleteDerived = entryListViewModel::deleteDerived,
            onOpenWorkspace = workspaceViewModel::openWorkspace,
            onDeleteWorkspace = workspaceViewModel::deleteWorkspace,
            onCleanupAction = aiViewModel::applyCleanupAction,
            onUndoCleanup = aiViewModel::undoCleanupAction,
        )
    }

    chattingEntry?.let { entry ->
        NoteChatDialog(
            entry = entry,
            messages = noteChatMessages.filter { it.entryId == entry.id },
            state = noteChatState,
            elapsedMs = aiRunStatus
                ?.takeIf { it.feature == "Notizgespräch" }
                ?.elapsedMs
                ?: 0L,
            cloudConfiguration = cloudAiConfiguration,
            onAsk = { question, useCloud -> noteChatViewModel.askNote(entry, question, useCloud) },
            onCancel = noteChatViewModel::cancelAiGeneration,
            onOpenSettings = {
                chattingEntry = null
                showSettingsScreen = true
            },
            onClear = { noteChatViewModel.clearNoteChat(entry) },
            onDismissError = noteChatViewModel::dismissNoteChatError,
            onDismiss = {
                chattingEntry = null
                editingEntry = entry
            },
        )
    }

    condenseEntry?.let { entry ->
        CondenseSourceDialog(
            base = entry,
            entries = visibleEntries,
            onDismiss = { condenseEntry = null },
            onConfirm = { sourceIds ->
                condenseEntry = null
                aiViewModel.condenseSelected(entry, sourceIds)
            },
        )
    }

    exportingEntry?.let { entry ->
        ExportEntryDialog(
            entry = entry,
            marks = marks.filter { it.entryId == entry.id },
            onDismiss = { exportingEntry = null },
            onExport = { extension, content ->
                pendingExport = extension to content
                exportingEntry = null
                exportLauncher.launch("${safeFilename(entry.title)}.$extension")
            },
        )
    }
    when (val state = backupState) {
        BackupUiState.Idle -> Unit
        is BackupUiState.Working -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.backup_title)) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Spacer(Modifier.size(12.dp))
                    Text(state.message)
                }
            },
            confirmButton = {},
        )
        is BackupUiState.RestoreReady -> AlertDialog(
            onDismissRequest = backupViewModel::dismissBackupState,
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.backup_restore_summary,
                        state.preview.counts.entries,
                        state.preview.counts.totalRecords,
                        state.preview.conflicts.total,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { backupViewModel.confirmRestore(RestoreMode.MERGE) }) {
                    Text(stringResource(R.string.backup_merge_safe))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { backupViewModel.confirmRestore(RestoreMode.REPLACE) }) {
                        Text(stringResource(R.string.backup_replace_all))
                    }
                    TextButton(onClick = backupViewModel::dismissBackupState) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            },
        )
        is BackupUiState.Done -> AlertDialog(
            onDismissRequest = backupViewModel::dismissBackupState,
            title = { Text(stringResource(R.string.backup_done_title)) },
            text = { Text(state.message) },
            confirmButton = {
                TextButton(onClick = backupViewModel::dismissBackupState) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
        is BackupUiState.Error -> AlertDialog(
            onDismissRequest = backupViewModel::dismissBackupState,
            title = { Text(stringResource(R.string.backup_failed_title)) },
            text = { Text(state.message) },
            confirmButton = {
                TextButton(onClick = backupViewModel::dismissBackupState) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }
    when (val state = aiState) {
        AiUiState.Idle -> Unit
        is AiUiState.Result -> AlertDialog(
            onDismissRequest = aiViewModel::dismissAiState,
            title = { Text(state.value.title) },
            text = {
                LazyColumn(Modifier.height(360.dp)) {
                    item { Text(state.value.content) }
                }
            },
            confirmButton = {
                TextButton(onClick = aiViewModel::dismissAiState) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
        is AiUiState.WorkspaceEditor -> {
            var newOption by remember(state.workspace.id) { mutableStateOf("") }
            var showMarkdown by remember(state.workspace.id) { mutableStateOf(false) }
            var showMap by rememberSaveable(state.workspace.id) { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = aiViewModel::dismissAiState,
                title = { Text(state.workspace.title) },
                text = {
                    LazyColumn(
                        modifier = Modifier.height(440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Text(
                                stringResource(
                                    if (state.workspace.kind == "DECISION") {
                                        R.string.workspace_decision_hint
                                    } else {
                                        R.string.workspace_brainstorm_hint
                                    },
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = !showMap,
                                    onClick = { showMap = false },
                                    label = { Text(stringResource(R.string.workspace_outline)) },
                                )
                                FilterChip(
                                    selected = showMap,
                                    onClick = { showMap = true },
                                    label = { Text(stringResource(R.string.workspace_map)) },
                                )
                            }
                        }
                        if (showMap) {
                            item {
                                WorkspaceGraphMap(
                                    nodes = state.nodes,
                                    edges = state.edges,
                                )
                            }
                        } else {
                            items(state.nodes, key = { it.id }) { node ->
                                WorkspaceNodeEditor(
                                    node = node,
                                    canRefine = state.workspace.kind == "BRAINSTORM" &&
                                        node.accepted &&
                                        state.refiningNodeId == null,
                                    isRefining = state.refiningNodeId == node.id,
                                    onAcceptedChange = {
                                        workspaceViewModel.setWorkspaceNodeAccepted(node, it)
                                    },
                                    onSave = { workspaceViewModel.editWorkspaceNode(node, it) },
                                    onRefine = {
                                        workspaceViewModel.refineBrainstormNode(state.workspace, node)
                                    },
                                )
                                if (state.workspace.kind == "DECISION" && node.type == "CRITERION") {
                                    CriterionWeightEditor(
                                        node = node,
                                        currentWeight = state.criterionWeights
                                            .firstOrNull { it.criterionNodeId == node.id }
                                            ?.weight,
                                        onSet = { workspaceViewModel.setCriterionWeight(node, it) },
                                    )
                                }
                            }
                        }
                        state.errorMessage?.let { message ->
                            item {
                                Text(
                                    message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (state.workspace.kind == "DECISION") {
                            item {
                                OutlinedTextField(
                                    value = newOption,
                                    onValueChange = { newOption = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.workspace_own_option)) },
                                )
                                Button(
                                    onClick = {
                                        workspaceViewModel.addDecisionOption(state.workspace, newOption)
                                        newOption = ""
                                    },
                                    enabled = newOption.isNotBlank(),
                                    modifier = Modifier.padding(top = 6.dp),
                                ) {
                                    Text(stringResource(R.string.workspace_add_option))
                                }
                            }
                        }
                        item {
                            TextButton(onClick = { showMarkdown = !showMarkdown }) {
                                Text(
                                    stringResource(
                                        if (showMarkdown) {
                                            R.string.markdown_hide
                                        } else {
                                            R.string.markdown_show
                                        },
                                    ),
                                )
                            }
                            if (showMarkdown) {
                                Text(
                                    state.markdown,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingExport = "md" to state.markdown
                            exportLauncher.launch("${safeFilename(state.workspace.title)}.md")
                        },
                    ) {
                        Text(stringResource(R.string.markdown_export))
                    }
                },
                dismissButton = {
                    TextButton(onClick = aiViewModel::dismissAiState) {
                        Text(stringResource(R.string.action_close))
                    }
                },
            )
        }
        is AiUiState.Error -> AlertDialog(
            onDismissRequest = aiViewModel::dismissAiState,
            title = { Text(stringResource(R.string.ai_feature_failed, state.feature)) },
            text = { Text(state.message) },
            confirmButton = {
                TextButton(onClick = aiViewModel::dismissAiState) {
                    Text(stringResource(R.string.action_ok))
                }
            },
        )
    }
    aiRunStatus?.let { status ->
        Popup(
            alignment = Alignment.TopCenter,
            properties = PopupProperties(
                focusable = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
        ) {
            AiRunStatusBanner(status, aiViewModel::cancelAiGeneration)
        }
    }
}

@Composable
private fun TextNoteDialog(
    language: de.noice.app.data.SpeechLanguage,
    onDismiss: () -> Unit,
    onSave: (title: String, text: String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Textnotiz") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Lokale ${language.label}-Notiz – ohne Mikrofon und ohne Aufnahme.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_title)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_text)) },
                    minLines = 4,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun AiRunStatusBanner(
    status: AiRunStatus,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.inversePrimary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(
                        R.string.entry_meta,
                        status.feature,
                        formatAiElapsed(status.elapsedMs),
                    ),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    status.phase,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.ai_status_offline_hint),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            TextButton(onClick = onCancel) {
                Text(
                    stringResource(R.string.action_cancel),
                    color = MaterialTheme.colorScheme.inversePrimary,
                )
            }
        }
    }
}
