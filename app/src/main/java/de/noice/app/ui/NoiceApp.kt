package de.noice.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.WorkspaceEntity
import de.noice.app.data.CleanupActionType
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState
import de.noice.app.calendar.CalendarDraft
import de.noice.app.calendar.CalendarIntentFactory
import de.noice.app.backup.RestoreMode
import de.noice.app.ai.WorkspaceGraphLayout
import de.noice.app.ai.CloudAiConfiguration
import de.noice.app.ai.CloudAiProvider
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.NoteChatMessageEntity
import de.noice.app.speaker.SpeakerSettingsState
import de.noice.app.speaker.TitaNetModel
import de.noice.app.text.FillerWordCleaner
import de.noice.app.text.MarkedText
import de.noice.app.text.MarkRange
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

private enum class HomeSection(val label: String, val icon: ImageVector) {
    INBOX("Inbox", Icons.Default.Inbox),
    COLLECTION("Sammlung", Icons.Default.Note),
    DREAMS("Träume", Icons.Default.Bedtime),
    SEARCH("Suche", Icons.Default.Search),
}

@Composable
fun NoiceApp(
    viewModel: MainViewModel = viewModel(),
    initialCaptureKind: EntryKind? = null,
    onInitialCaptureConsumed: () -> Unit = {},
) {
    val captureState by viewModel.captureState.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val marks by viewModel.marks.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val aiRunStatus by viewModel.aiRunStatus.collectAsStateWithLifecycle()
    val derivedTexts by viewModel.derivedTexts.collectAsStateWithLifecycle()
    val workspaces by viewModel.workspaces.collectAsStateWithLifecycle()
    val noteChatMessages by viewModel.noteChatMessages.collectAsStateWithLifecycle()
    val noteChatState by viewModel.noteChatState.collectAsStateWithLifecycle()
    val cloudAiConfiguration by viewModel.cloudAiConfiguration.collectAsStateWithLifecycle()
    val speakerSettingsState by viewModel.speakerSettingsState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.language.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var section by rememberSaveable { mutableStateOf(HomeSection.INBOX) }
    var editingEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var chattingEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var condenseEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var exportingEntry by remember { mutableStateOf<EntryEntity?>(null) }
    var pendingExport by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingCaptureKind by remember { mutableStateOf(EntryKind.INBOX) }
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
    ) { uri -> uri?.let(viewModel::exportBackup) }
    val backupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::prepareRestore) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.startRecording(pendingCaptureKind)
    }

    val beginCapture: (EntryKind) -> Unit = { kind ->
        pendingCaptureKind = kind
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.startRecording(kind)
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

    when (val state = captureState) {
        CaptureState.Idle -> if (showSettingsScreen) {
            SettingsScreen(
                cloudConfiguration = cloudAiConfiguration,
                speakerState = speakerSettingsState,
                onBack = { showSettingsScreen = false },
                onSaveCloudConfiguration = viewModel::saveCloudAiConfiguration,
                onSetSpeakerEnabled = viewModel::setSpeakerDiarizationEnabled,
                onInstallTitaNet = viewModel::installTitaNet,
                onBackupExport = {
                    backupExportLauncher.launch("noice-backup-${LocalDate.now()}.noice.zip")
                },
                onBackupImport = { backupImportLauncher.launch(arrayOf("application/zip")) },
            )
        } else HomeScreen(
            section = section,
            onSectionChange = { section = it },
            entries = entries,
            marks = marks,
            searchState = searchState,
            onSearch = viewModel::search,
            selectedLanguage = selectedLanguage,
            onLanguageChange = viewModel::selectLanguage,
            onCapture = beginCapture,
            onSetKind = viewModel::setKind,
            onToggleDone = viewModel::toggleDone,
            onDelete = viewModel::delete,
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
            onTogglePause = viewModel::toggleRecordingPause,
            onStop = viewModel::stopRecording,
        )
        is CaptureState.Finalizing -> FinalizingScreen(state)
        is CaptureState.Draft -> DraftScreen(
            draft = state.value,
            onUpdateTitle = { viewModel.updateDraft(title = it) },
            onUpdateTranscript = { viewModel.updateDraft(transcript = it) },
            onUpdateKind = { viewModel.updateDraft(kind = it) },
            onSave = viewModel::saveDraft,
            onDiscard = viewModel::discardDraft,
            onApplyFillerCleanup = viewModel::applyFillerCleanup,
            onUndoFillerCleanup = viewModel::undoFillerCleanup,
        )
        is CaptureState.Error -> {
            HomeScreen(
                section = section,
                onSectionChange = { section = it },
                entries = entries,
                marks = marks,
                searchState = searchState,
                onSearch = viewModel::search,
                selectedLanguage = selectedLanguage,
                onLanguageChange = viewModel::selectLanguage,
                onCapture = beginCapture,
                onSetKind = viewModel::setKind,
                onToggleDone = viewModel::toggleDone,
                onDelete = viewModel::delete,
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
                onDismissRequest = viewModel::dismissError,
                title = { Text("Aufnahme nicht möglich") },
                text = { Text(state.message) },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissError) { Text("Verstanden") }
                },
            )
        }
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
            onDismiss = { editingEntry = null },
            onSave = { title, transcript ->
                viewModel.updateEntry(entry, title, transcript)
                editingEntry = null
            },
            onMark = { text, start, end -> viewModel.addMark(entry, text, start, end) },
            onDeleteMark = viewModel::deleteMark,
            aiBusy = aiRunStatus != null,
            onSummarize = {
                editingEntry = null
                viewModel.summarize(entry)
            },
            onSuggestions = {
                editingEntry = null
                viewModel.suggestions(entry)
            },
            onAskNote = {
                editingEntry = null
                chattingEntry = entry
            },
            onBrainstorm = {
                editingEntry = null
                viewModel.brainstorm(entry)
            },
            onDecisionTree = {
                editingEntry = null
                viewModel.decisionTree(entry)
            },
            onCondense = {
                editingEntry = null
                condenseEntry = entry
            },
            onOpenDerived = viewModel::openDerived,
            onDeleteDerived = viewModel::deleteDerived,
            onOpenWorkspace = viewModel::openWorkspace,
            onDeleteWorkspace = viewModel::deleteWorkspace,
            onCleanupAction = viewModel::applyCleanupAction,
            onUndoCleanup = viewModel::undoCleanupAction,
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
            onAsk = { question, useCloud -> viewModel.askNote(entry, question, useCloud) },
            onCancel = viewModel::cancelAiGeneration,
            onOpenSettings = {
                chattingEntry = null
                showSettingsScreen = true
            },
            onClear = { viewModel.clearNoteChat(entry) },
            onDismissError = viewModel::dismissNoteChatError,
            onDismiss = {
                chattingEntry = null
                editingEntry = entry
            },
        )
    }

    condenseEntry?.let { entry ->
        CondenseSourceDialog(
            base = entry,
            entries = entries,
            onDismiss = { condenseEntry = null },
            onConfirm = { sourceIds ->
                condenseEntry = null
                viewModel.condenseSelected(entry, sourceIds)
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
            title = { Text("Offline-Datensicherung") },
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
            onDismissRequest = viewModel::dismissBackupState,
            title = { Text("Sicherung wiederherstellen") },
            text = {
                Text(
                    "${state.preview.counts.entries} Einträge und " +
                        "${state.preview.counts.totalRecords} Datensätze geprüft. " +
                        "${state.preview.conflicts.total} vorhandene IDs überschneiden sich.",
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmRestore(RestoreMode.MERGE) }) {
                    Text("Sicher zusammenführen")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.confirmRestore(RestoreMode.REPLACE) }) {
                        Text("Alles ersetzen")
                    }
                    TextButton(onClick = viewModel::dismissBackupState) { Text("Abbrechen") }
                }
            },
        )
        is BackupUiState.Done -> AlertDialog(
            onDismissRequest = viewModel::dismissBackupState,
            title = { Text("Fertig") },
            text = { Text(state.message) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissBackupState) { Text("OK") }
            },
        )
        is BackupUiState.Error -> AlertDialog(
            onDismissRequest = viewModel::dismissBackupState,
            title = { Text("Datensicherung fehlgeschlagen") },
            text = { Text(state.message) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissBackupState) { Text("OK") }
            },
        )
    }
    when (val state = aiState) {
        AiUiState.Idle -> Unit
        is AiUiState.Working -> Unit
        is AiUiState.Result -> AlertDialog(
            onDismissRequest = viewModel::dismissAiState,
            title = { Text(state.value.title) },
            text = {
                LazyColumn(Modifier.height(360.dp)) {
                    item { Text(state.value.content) }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissAiState) { Text("Schließen") }
            },
        )
        is AiUiState.WorkspaceEditor -> {
            var newOption by remember(state.workspace.id) { mutableStateOf("") }
            var showMarkdown by remember(state.workspace.id) { mutableStateOf(false) }
            var showMap by rememberSaveable(state.workspace.id) { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = viewModel::dismissAiState,
                title = { Text(state.workspace.title) },
                text = {
                    LazyColumn(
                        modifier = Modifier.height(440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Text(
                                if (state.workspace.kind == "DECISION") {
                                    "Lokaler Entscheidungsbaum · dauerhaft gespeichert · " +
                                        "die KI trifft keine Entscheidung."
                                } else {
                                    "Lokale Gedankenlandkarte · dauerhaft gespeichert · " +
                                        "jeder Beitrag bleibt gekennzeichnet."
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = !showMap,
                                    onClick = { showMap = false },
                                    label = { Text("Gliederung") },
                                )
                                FilterChip(
                                    selected = showMap,
                                    onClick = { showMap = true },
                                    label = { Text("Karte") },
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
                                        viewModel.setWorkspaceNodeAccepted(node, it)
                                    },
                                    onSave = { viewModel.editWorkspaceNode(node, it) },
                                    onRefine = {
                                        viewModel.refineBrainstormNode(state.workspace, node)
                                    },
                                )
                                if (state.workspace.kind == "DECISION" && node.type == "CRITERION") {
                                    CriterionWeightEditor(
                                        node = node,
                                        currentWeight = state.criterionWeights
                                            .firstOrNull { it.criterionNodeId == node.id }
                                            ?.weight,
                                        onSet = { viewModel.setCriterionWeight(node, it) },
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
                                    label = { Text("Eigene Option") },
                                )
                                Button(
                                    onClick = {
                                        viewModel.addDecisionOption(state.workspace, newOption)
                                        newOption = ""
                                    },
                                    enabled = newOption.isNotBlank(),
                                    modifier = Modifier.padding(top = 6.dp),
                                ) {
                                    Text("Nutzeroption ergänzen")
                                }
                            }
                        }
                        item {
                            TextButton(onClick = { showMarkdown = !showMarkdown }) {
                                Text(if (showMarkdown) "Markdown ausblenden" else "Markdown anzeigen")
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
                        Text("Markdown exportieren")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissAiState) { Text("Schließen") }
                },
            )
        }
        is AiUiState.Error -> AlertDialog(
            onDismissRequest = viewModel::dismissAiState,
            title = { Text("${state.feature} fehlgeschlagen") },
            text = { Text(state.message) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissAiState) { Text("OK") }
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
            AiRunStatusBanner(status, viewModel::cancelAiGeneration)
        }
    }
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
                    "${status.feature} · ${formatAiElapsed(status.elapsedMs)}",
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    status.phase,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Vollständig offline · Original unverändert",
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            TextButton(onClick = onCancel) {
                Text("Abbrechen", color = MaterialTheme.colorScheme.inversePrimary)
            }
        }
    }
}

@Composable
private fun WorkspaceGraphMap(
    nodes: List<IdeaNodeEntity>,
    edges: List<IdeaEdgeEntity>,
) {
    val positions = remember(nodes, edges) { WorkspaceGraphLayout.layout(nodes, edges) }
    val byId = remember(nodes) { nodes.associateBy { it.id } }
    val positionById = remember(positions) { positions.associateBy { it.nodeId } }
    var scale by remember { mutableStateOf(0.78f) }
    var translation by remember { mutableStateOf(Offset(12f, 16f)) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(0.45f, 2.2f)
        translation += panChange
    }
    val maxColumn = positions.maxOfOrNull { it.column } ?: 0
    val maxRow = positions.maxOfOrNull { it.row } ?: 0
    val canvasWidth = 245f + maxColumn * 260f
    val canvasHeight = 115f + maxRow * 140f
    val edgeColor = MaterialTheme.colorScheme.outline
    val aiColor = MaterialTheme.colorScheme.secondaryContainer
    val userColor = MaterialTheme.colorScheme.tertiaryContainer
    val rejectedColor = MaterialTheme.colorScheme.surfaceVariant
    val textColor = MaterialTheme.colorScheme.onSurface

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Mit zwei Fingern zoomen · ziehen zum Verschieben · " +
                "KI/Nutzer und Annahmestatus stehen auf jeder Karte.",
            style = MaterialTheme.typography.bodySmall,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(350.dp)
                .clipToBounds()
                .transformable(transformState),
        ) {
            Canvas(
                modifier = Modifier
                    .size(canvasWidth.dp, canvasHeight.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = translation.x
                        translationY = translation.y
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
            ) {
                val columnWidth = 260.dp.toPx()
                val rowHeight = 140.dp.toPx()
                val nodeWidth = 220.dp.toPx()
                val nodeHeight = 110.dp.toPx()
                fun center(nodeId: String): Offset? = positionById[nodeId]?.let {
                    Offset(
                        it.column * columnWidth + nodeWidth / 2f,
                        it.row * rowHeight + nodeHeight / 2f,
                    )
                }
                edges.sortedWith(compareBy({ it.fromNodeId }, { it.toNodeId }, { it.id }))
                    .forEach { edge ->
                        val from = center(edge.fromNodeId) ?: return@forEach
                        val to = center(edge.toNodeId) ?: return@forEach
                        drawLine(
                            color = edgeColor,
                            start = Offset(from.x + nodeWidth / 2f, from.y),
                            end = Offset(to.x - nodeWidth / 2f, to.y),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = textColor.toArgb()
                }
                positions.forEach { position ->
                    val node = byId.getValue(position.nodeId)
                    val left = position.column * columnWidth
                    val top = position.row * rowHeight
                    drawRoundRect(
                        color = when {
                            !node.accepted -> rejectedColor
                            node.generated -> aiColor
                            else -> userColor
                        },
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(nodeWidth, nodeHeight),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                            16.dp.toPx(),
                            16.dp.toPx(),
                        ),
                    )
                    paint.textSize = 13.sp.toPx()
                    paint.isFakeBoldText = true
                    drawContext.canvas.nativeCanvas.drawText(
                        "${node.type} · ${if (node.generated) "KI" else "Nutzer"} · " +
                            if (node.accepted) "angenommen" else "verworfen",
                        left + 12.dp.toPx(),
                        top + 23.dp.toPx(),
                        paint,
                    )
                    paint.textSize = 15.sp.toPx()
                    paint.isFakeBoldText = false
                    wrapGraphText(node.content, 27, 3).forEachIndexed { index, line ->
                        drawContext.canvas.nativeCanvas.drawText(
                            line,
                            left + 12.dp.toPx(),
                            top + 50.dp.toPx() + index * 19.dp.toPx(),
                            paint,
                        )
                    }
                }
            }
        }
        TextButton(onClick = {
            scale = 0.78f
            translation = Offset(12f, 16f)
        }) {
            Text("Ansicht zurücksetzen")
        }
    }
}

private fun wrapGraphText(value: String, width: Int, lines: Int): List<String> {
    val words = value.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val result = mutableListOf<String>()
    var current = ""
    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (candidate.length <= width) {
            current = candidate
        } else {
            if (current.isNotEmpty()) result += current
            current = word.take(width)
            if (result.size == lines) break
        }
    }
    if (result.size < lines && current.isNotEmpty()) result += current
    if (result.size == lines && words.joinToString(" ").length > result.sumOf { it.length }) {
        result[result.lastIndex] = result.last().take((width - 1).coerceAtLeast(1)) + "…"
    }
    return result.take(lines)
}

@Composable
private fun WorkspaceNodeEditor(
    node: IdeaNodeEntity,
    canRefine: Boolean,
    isRefining: Boolean,
    onAcceptedChange: (Boolean) -> Unit,
    onSave: (String) -> Unit,
    onRefine: () -> Unit,
) {
    var content by remember(node.id, node.content) { mutableStateOf(node.content) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${node.type} · ${if (node.generated) "KI-Vorschlag" else "Nutzerbeitrag"}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                )
                FilterChip(
                    selected = node.accepted,
                    onClick = { onAcceptedChange(!node.accepted) },
                    label = { Text(if (node.accepted) "Angenommen" else "Verworfen") },
                )
            }
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Knotentext") },
            )
            TextButton(
                onClick = { onSave(content) },
                enabled = content.isNotBlank() && content.trim() != node.content,
            ) {
                Text("Text speichern")
            }
            if (canRefine || isRefining) {
                TextButton(
                    onClick = onRefine,
                    enabled = canRefine && !isRefining,
                ) {
                    if (isRefining) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Idee wird raffiniert …")
                    } else {
                        Text("Idee raffinieren")
                    }
                }
            }
        }
    }
}

@Composable
private fun CriterionWeightEditor(
    node: IdeaNodeEntity,
    currentWeight: Int?,
    onSet: (Int?) -> Unit,
) {
    var text by remember(node.id, currentWeight) {
        mutableStateOf(currentWeight?.toString().orEmpty())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { candidate ->
                if (candidate.isEmpty() || candidate.toIntOrNull() in 0..100) text = candidate
            },
            label = { Text("Gewicht 0–100") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { onSet(text.toIntOrNull()) },
            enabled = text.isEmpty() || text.toIntOrNull() in 0..100,
        ) {
            Text(if (text.isEmpty()) "Löschen" else "Setzen")
        }
    }
    Text(
        "Nur gespeichert und angezeigt; keine automatische Rangfolge.",
        style = MaterialTheme.typography.labelSmall,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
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
                            Icon(Icons.Default.ArrowBack, contentDescription = "Zurück")
                        }
                    },
                    title = {
                        Column {
                            Text("Einstellungen", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Lokale Modelle, Cloud-AI und Daten",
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
                                        "Sprecher unterscheiden",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        "Optional · lokal mit ${TitaNetModel.DISPLAY_NAME}",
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
                                "Ordnet erkannte Sprachabschnitte anonym als Sprecher 1, " +
                                    "Sprecher 2 usw. zu. Parakeet bleibt allein für die " +
                                    "Transkription zuständig.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (speakerState.downloading) {
                                LinearProgressIndicator(
                                    progress = { speakerState.downloadProgress },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    "TitaNet wird geprüft und installiert · " +
                                        "${(speakerState.downloadProgress * 100).toInt()} %",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            } else if (!speakerState.modelInstalled) {
                                Button(onClick = onInstallTitaNet) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Modell laden · 40,3 MB")
                                }
                            } else {
                                Text(
                                    "Modell installiert · zusätzlicher RAM wird nur während " +
                                        "einer Aufnahme verwendet.",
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
                                "Noice hält dafür ein rollierendes Audiofenster von zwei " +
                                    "Sekunden im Arbeitsspeicher. Audio wird nicht gespeichert.",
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
                                        "Optionale Cloud-AI",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        if (cloudConfiguration.hasApiKey) {
                                            "${cloudConfiguration.provider.label} · " +
                                                cloudConfiguration.model
                                        } else {
                                            "Nicht eingerichtet · lokale KI bleibt Standard"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                            Text(
                                "Cloud-AI wird nur für eine einzelne Frage verwendet, wenn du " +
                                    "sie im Notizgespräch ausdrücklich aktivierst.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(onClick = { showCloudSettings = true }) {
                                Icon(Icons.Default.Settings, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Anbieter, Modell und API-Key")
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
                            Text("Offline-Datensicherung", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onBackupExport) {
                                    Text("Exportieren")
                                }
                                OutlinedButton(onClick = onBackupImport) {
                                    Text("Wiederherstellen")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    section: HomeSection,
    onSectionChange: (HomeSection) -> Unit,
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    searchState: SearchUiState,
    onSearch: (String) -> Unit,
    selectedLanguage: SpeechLanguage,
    onLanguageChange: (SpeechLanguage) -> Unit,
    onCapture: (EntryKind) -> Unit,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    onBackupExport: () -> Unit,
    onBackupImport: () -> Unit,
    onOpenSettings: () -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    NoiceBackdrop(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.glass(0.84f),
                    ),
                title = {
                    Column {
                        Text("Noice", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Privat · offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onBackupExport) {
                        Icon(Icons.Default.Upload, contentDescription = "Sicherung exportieren")
                    }
                    IconButton(onClick = onBackupImport) {
                        Icon(
                            Icons.Default.SettingsBackupRestore,
                            contentDescription = "Sicherung wiederherstellen",
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Einstellungen")
                    }
                    IconButton(onClick = { onCapture(EntryKind.DREAM) }) {
                        Icon(Icons.Default.Bedtime, contentDescription = "Traum aufnehmen")
                    }
                    LanguageSelector(selectedLanguage, onLanguageChange)
                },
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.glass(0.92f),
                    tonalElevation = 4.dp,
                ) {
                    HomeSection.entries.forEach { item ->
                        NavigationBarItem(
                            selected = section == item,
                            onClick = { onSectionChange(item) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { onCapture(EntryKind.INBOX) },
                    icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                    text = { Text("Aufnehmen") },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(6.dp),
                )
            },
        ) { padding ->
            AnimatedContent(
                targetState = section,
                label = "home-section",
                modifier = Modifier.padding(padding),
            ) { target ->
                when (target) {
                HomeSection.INBOX -> EntryList(
                    title = "Deine Voice Inbox",
                    subtitle = "Neue Gedanken warten hier auf ihre Einordnung.",
                    entries = entries.filter { it.kind == EntryKind.INBOX },
                    marks = marks,
                    emptyText = "Noch ist es angenehm still.\nNimm deinen ersten Gedanken auf.",
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                HomeSection.COLLECTION -> CollectionScreen(
                    entries = entries.filter {
                        it.kind == EntryKind.NOTE || it.kind == EntryKind.TASK
                    },
                    marks = marks,
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                HomeSection.DREAMS -> EntryList(
                    title = "Traumtagebuch",
                    subtitle = "Getrennt von Notizen, Tasks und Inbox.",
                    entries = entries.filter { it.kind == EntryKind.DREAM },
                    marks = marks,
                    emptyText = "Noch keine Träume festgehalten.",
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                HomeSection.SEARCH -> SearchScreen(
                    entries = entries,
                    marks = marks,
                    searchState = searchState,
                    onSearch = onSearch,
                    onSetKind = onSetKind,
                    onToggleDone = onToggleDone,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onExport = onExport,
                    expandedDateSections = expandedDateSections,
                    onToggleDateSection = onToggleDateSection,
                )
                }
            }
        }
    }
}

@Composable
private fun LanguageSelector(
    selected: SpeechLanguage,
    onSelected: (SpeechLanguage) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SpeechLanguage.entries.forEach { language ->
            FilterChip(
                selected = language == selected,
                onClick = { onSelected(language) },
                label = { Text(language.tag.uppercase()) },
            )
        }
    }
}

@Composable
private fun CollectionScreen(
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(EntryKind.NOTE) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = kind == EntryKind.NOTE,
                onClick = { kind = EntryKind.NOTE },
                label = { Text("Notizen") },
                leadingIcon = { Icon(Icons.Default.EditNote, null) },
            )
            FilterChip(
                selected = kind == EntryKind.TASK,
                onClick = { kind = EntryKind.TASK },
                label = { Text("Tasks") },
                leadingIcon = { Icon(Icons.Default.TaskAlt, null) },
            )
        }
        EntryList(
            title = if (kind == EntryKind.NOTE) "Notizen" else "Tasks",
            subtitle = if (kind == EntryKind.NOTE) {
                "Gedanken, Ideen und Beobachtungen."
            } else {
                "Erledigen, ohne Erinnerungslärm."
            },
            entries = entries.filter { it.kind == kind },
            marks = marks,
            emptyText = if (kind == EntryKind.NOTE) {
                "Noch keine Notizen."
            } else {
                "Keine offenen Gedanken in Task-Form."
            },
            onSetKind = onSetKind,
            onToggleDone = onToggleDone,
            onDelete = onDelete,
            onEdit = onEdit,
            onExport = onExport,
            expandedDateSections = expandedDateSections,
            onToggleDateSection = onToggleDateSection,
        )
    }
}

@Composable
private fun SearchScreen(
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    searchState: SearchUiState,
    onSearch: (String) -> Unit,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(entries, searchState.entryIds, query) {
        val byId = entries.associateBy { it.id }
        if (query.isBlank()) emptyList() else searchState.entryIds.mapNotNull(byId::get)
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                onSearch(it)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text("Gedanken durchsuchen") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
        )
        EntryList(
            title = if (query.isBlank()) "Lokale Suche" else "${results.size} Treffer",
            subtitle = when {
                searchState.working -> "Lokale Suche und Indexierung laufen …"
                searchState.semanticRankingUsed -> "Semantisch und lexikalisch · vollständig offline"
                searchState.modelInstalled -> "Lokales Modell bereit · keine passenden Semantiktreffer"
                else -> "Textsuche · Semantikmodell nicht installiert"
            },
            entries = results,
            marks = marks,
            emptyText = if (query.isBlank()) {
                "Wonach suchst du?"
            } else {
                "Dazu habe ich noch nichts gehört."
            },
            onSetKind = onSetKind,
            onToggleDone = onToggleDone,
            onDelete = onDelete,
            onEdit = onEdit,
            onExport = onExport,
            expandedDateSections = expandedDateSections,
            onToggleDateSection = onToggleDateSection,
        )
    }
}

@Composable
private fun EntryList(
    title: String,
    subtitle: String,
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    emptyText: String,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    val dateGroups = remember(entries) { EntryDateSections.group(entries) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (entries.isEmpty()) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        emptyText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            dateGroups.forEach { section ->
                val dateKey = section.key
                val datedEntries = section.entries
                item(key = "date-$dateKey") {
                    OutlinedButton(
                        onClick = { onToggleDateSection(dateKey) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            if (dateKey in expandedDateSections) {
                                Icons.Default.ExpandLess
                            } else {
                                Icons.Default.ExpandMore
                            },
                            contentDescription = null,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            formatDateSection(dateKey),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text("${datedEntries.size}")
                    }
                }
                if (dateKey in expandedDateSections) {
                    items(datedEntries, key = { it.id }) { entry ->
                        EntryCard(
                            entry,
                            marks.filter { it.entryId == entry.id },
                            onSetKind,
                            onToggleDone,
                            onDelete,
                            onEdit,
                            onExport,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryCard(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
) {
    val context = LocalContext.current
    var confirmCalendar by remember(entry.id) { mutableStateOf(false) }
    GlassPane(
        modifier = Modifier.fillMaxWidth(),
        radius = 24.dp,
        padding = PaddingValues(0.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (entry.kind) {
                        EntryKind.INBOX -> Icons.Default.Inbox
                        EntryKind.NOTE -> Icons.Default.Note
                        EntryKind.TASK -> Icons.Default.TaskAlt
                        EntryKind.DREAM -> Icons.Default.Bedtime
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        entry.title,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildString {
                            append("${entry.language.label} · ${formatTime(entry.createdAt)}")
                            if (entry.archivedAt != null) append(" · ARCHIVIERT")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entry.kind == EntryKind.TASK) {
                    IconButton(onClick = { confirmCalendar = true }) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = "Zum Kalender",
                        )
                    }
                    IconButton(onClick = { onToggleDone(entry) }) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Erledigt umschalten",
                            tint = if (entry.taskState == TaskState.DONE) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                        )
                    }
                }
                IconButton(onClick = { onEdit(entry) }) {
                    Icon(Icons.Default.Edit, contentDescription = "Bearbeiten")
                }
                IconButton(onClick = { onExport(entry) }) {
                    Icon(Icons.Default.Download, contentDescription = "Text exportieren")
                }
                IconButton(onClick = { onDelete(entry) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Löschen")
                }
            }
            if (entry.transcript.isNotBlank()) {
                val markedTranscript = buildAnnotatedString {
                    append(entry.transcript)
                    MarkedText.validRanges(
                        entry.transcript,
                        marks.map {
                            MarkRange(
                                it.startOffset,
                                it.endOffset,
                                it.selectedText,
                                it.status != "ORPHANED" && it.status != "AMBIGUOUS",
                            )
                        },
                    ).forEach {
                        addStyle(
                            SpanStyle(fontWeight = FontWeight.Bold),
                            it.start,
                            it.end,
                        )
                    }
                }
                Text(
                    markedTranscript,
                    modifier = Modifier.padding(top = 10.dp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (entry.kind == EntryKind.INBOX) {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssistChip(
                        onClick = { onSetKind(entry, EntryKind.NOTE) },
                        label = { Text("Als Notiz") },
                        leadingIcon = { Icon(Icons.Default.Note, null) },
                    )
                    AssistChip(
                        onClick = { onSetKind(entry, EntryKind.TASK) },
                        label = { Text("Als Task") },
                        leadingIcon = { Icon(Icons.Default.TaskAlt, null) },
                    )
                }
            }
        }
    }
    if (confirmCalendar) {
        AlertDialog(
            onDismissRequest = { confirmCalendar = false },
            title = { Text("Task zum Kalender") },
            text = {
                Text(
                    "Noice öffnet den Systemkalender mit Titel und Text. " +
                        "Du wählst dort Kalender und Zeit selbst. Noice setzt keine Erinnerung; " +
                        "der gewählte Kalender kann unabhängig von Noice synchronisiert werden.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCalendar = false
                        try {
                            context.startActivity(
                                CalendarIntentFactory.create(
                                    CalendarDraft(
                                        title = entry.title,
                                        description = entry.transcript,
                                    ),
                                ),
                            )
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "Keine Kalender-App gefunden.",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                ) {
                    Text("Kalender öffnen")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCalendar = false }) {
                    Text("Abbrechen")
                }
            },
        )
    }
}

@Composable
private fun NoteChatDialog(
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
                        Text("Mit der Notiz sprechen", style = MaterialTheme.typography.titleLarge)
                        Text(
                            entry.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !state.working) {
                        Icon(Icons.Default.Close, contentDescription = "Gespräch schließen")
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
                                "Stelle eine Frage, prüfe eine Annahme oder entwickle die Notiz " +
                                    "im Gespräch weiter. Der Verlauf wird bei dieser Notiz gespeichert.",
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
                                    if (fromUser) "Du" else "KI",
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
                                            "${message.provider} · ${message.model} · Cloud"
                                        } else {
                                            "Gemma 4 E2B · lokal"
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
                                    (if (useCloud) "Cloud-AI antwortet" else "Gemma antwortet") +
                                        " … ${elapsedMs / 1_000} s",
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = onCancel) {
                                    Text("Abbrechen")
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
                        Text("Cloud-AI")
                        Text(
                            if (useCloud) {
                                "${cloudConfiguration.provider.label} · ${cloudConfiguration.model}"
                            } else {
                                "Aus · Gemma bleibt lokal"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onOpenSettings, enabled = !state.working) {
                        Text("Einstellungen")
                    }
                }
                if (useCloud) {
                    Text(
                        "Cloud-AI überträgt den Notiztext, deine Frage und den bisherigen " +
                            "Gesprächsverlauf an ${cloudConfiguration.provider.label}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 4_000) question = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Frage oder Gesprächsbeitrag") },
                    enabled = !state.working,
                    minLines = 2,
                    maxLines = 4,
                    trailingIcon = {
                        IconButton(
                            onClick = { onAsk(question, useCloud) },
                            enabled = question.isNotBlank() && !state.working,
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Frage senden")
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
                        Text("Verlauf löschen")
                    }
                    TextButton(onClick = onDismiss, enabled = !state.working) {
                        Text("Zurück zur Notiz")
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Gesprächsverlauf löschen?") },
            text = { Text("Alle Fragen und Antworten zu dieser Notiz werden dauerhaft gelöscht.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClear()
                    },
                ) { Text("Löschen") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Abbrechen") }
            },
        )
    }
}

@Composable
private fun CloudAiSettingsDialog(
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
        title = { Text("Optionale Cloud-AI") },
        text = {
            LazyColumn(
                modifier = Modifier.height(470.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "Lokal bleibt Standard. Ein Cloud-Anbieter wird nur verwendet, wenn du " +
                            "im Notizgespräch „Cloud-AI“ aktivierst.",
                    )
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
                    Text("Modell", style = MaterialTheme.typography.labelLarge)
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
                        label = { Text("Modellname") },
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
                                if (configuration.hasApiKey && provider == configuration.provider) {
                                    "Neuer API-Key (leer = bestehenden behalten)"
                                } else {
                                    "API-Key"
                                },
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
                            Text("Gespeicherten Schlüssel löschen")
                        }
                    }
                }
                item {
                    Text(
                        "Schlüssel werden mit Android Keystore verschlüsselt und nicht in " +
                            "Noice-Backups exportiert. Das schützt ruhende Daten, aber nicht ein " +
                            "entsperrtes oder kompromittiertes Gerät. Anbieter können übertragene " +
                            "Inhalte gemäß ihren eigenen Bedingungen verarbeiten.",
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
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        },
    )
}

@Composable
private fun AiActionPanel(
    enabled: Boolean,
    onSummarize: () -> Unit,
    onSuggestions: () -> Unit,
    onAskNote: () -> Unit,
    onBrainstorm: () -> Unit,
    onDecisionTree: () -> Unit,
    onCondense: () -> Unit,
) {
    GlassPane(
        modifier = Modifier.fillMaxWidth(),
        radius = 24.dp,
        padding = PaddingValues(16.dp),
        elevated = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.padding(10.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text("Lokale Intelligenz", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Erzeugt getrennte, gespeicherte Inhalte",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.Default.Lock,
                    contentDescription = "Vollständig offline",
                    tint = MaterialTheme.colorScheme.secondary,
                )
            }
            FilledTonalButton(
                onClick = onAskNote,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Default.QuestionAnswer, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Frage zur Notiz stellen")
            }
            FilledTonalButton(
                onClick = onSuggestions,
                enabled = enabled,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Default.TipsAndUpdates, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Passende nächste Schritte")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onSummarize,
                    enabled = enabled,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.secondary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(84.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Kurzfassung",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onBrainstorm,
                    enabled = enabled,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.secondary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(84.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ideen",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onDecisionTree,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Default.AccountTree, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Entscheidung strukturieren")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Mehrere Gedanken verdichten",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Wähle bewusst bis zu sieben weitere Notizen oder aufgenommene Ideen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onCondense,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Default.Compress, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Quellen auswählen")
            }
        }
    }
}

@Composable
private fun EditEntryDialog(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    derivedTexts: List<DerivedTextEntity>,
    workspaces: List<WorkspaceEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onMark: (String, Int, Int) -> Unit,
    onDeleteMark: (EntryMarkEntity) -> Unit,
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
    val navigationMode = remember(context) {
        val resourceId = context.resources.getIdentifier(
            "config_navBarInteractionMode",
            "integer",
            "android",
        )
        if (resourceId == 0) 0 else context.resources.getInteger(resourceId)
    }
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
    var pendingCleanup by remember(entry.id) {
        mutableStateOf<Pair<DerivedTextEntity, CleanupActionType>?>(null)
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
                        Text("Eintrag bearbeiten", style = MaterialTheme.typography.titleLarge)
                        Text(
                            entryKindLabel(entry.kind),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Editor schließen")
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
                    label = { Text("Titel") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = transcript,
                    onValueChange = { transcript = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    label = { Text("Text") },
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
                    Text("Auswahl als wichtig markieren")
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
                            if (mark.status == "ORPHANED") {
                                "Nicht mehr gefunden: ${mark.selectedText}"
                            } else if (mark.status == "AMBIGUOUS") {
                                "Prüfen: ${mark.selectedText}"
                            } else {
                                "Wichtig: ${mark.selectedText}"
                            },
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
                            Icon(Icons.Default.Delete, contentDescription = "Markierung entfernen")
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
                                Text("Abbrechen")
                            }
                            Button(
                                onClick = { onSave(title, transcript.text) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp),
                            ) {
                                Text("Speichern")
                            }
                        }
                    }
                }
            }
        }
    }
    pendingCleanup?.let { (artifact, action) ->
        AlertDialog(
            onDismissRequest = { pendingCleanup = null },
            title = { Text("Aktion bestätigen") },
            text = {
                Text(
                    when (action) {
                        CleanupActionType.KEEP ->
                            "Die Essenz und alle Quellen bleiben getrennt und unverändert."
                        CleanupActionType.MERGE ->
                            "Die separate Essenz bleibt erhalten. Alle Quellen werden archiviert, nicht gelöscht."
                        CleanupActionType.ARCHIVE ->
                            "Alle Quellen dieser Essenz werden archiviert, nicht gelöscht."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCleanupAction(artifact, action)
                    pendingCleanup = null
                }) { Text("Bestätigen") }
            },
            dismissButton = {
                TextButton(onClick = { pendingCleanup = null }) { Text("Abbrechen") }
            },
        )
    }
}

@Composable
private fun SavedAiContentSection(
    derivedTexts: List<DerivedTextEntity>,
    workspaces: List<WorkspaceEntity>,
    onOpenDerived: (DerivedTextEntity) -> Unit,
    onDeleteDerived: (DerivedTextEntity) -> Unit,
    onOpenWorkspace: (WorkspaceEntity) -> Unit,
    onDeleteWorkspace: (WorkspaceEntity) -> Unit,
    onCleanupAction: (DerivedTextEntity, CleanupActionType) -> Unit,
    onUndoCleanup: (DerivedTextEntity) -> Unit,
) {
    GlassPane(
        modifier = Modifier.fillMaxWidth(),
        radius = 24.dp,
        padding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Gespeicherte KI-Inhalte", style = MaterialTheme.typography.titleMedium)
            if (derivedTexts.isEmpty()) {
                Text(
                    "Noch keine Kurzfassungen, Vorschläge oder Essenzen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            derivedTexts.forEach { artifact ->
                Surface(
                    onClick = { onOpenDerived(artifact) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (artifact.kind == "SUGGESTIONS") {
                                Icons.Default.TipsAndUpdates
                            } else {
                                Icons.Default.AutoAwesome
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(
                                when (artifact.kind) {
                                    "SUMMARY" -> "Kurzfassung"
                                    "SUGGESTIONS" -> "Passende nächste Schritte"
                                    else -> "Verdichtete Essenz"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Lokal gespeichert · zum Öffnen tippen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteDerived(artifact) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Gespeicherten KI-Inhalt löschen",
                            )
                        }
                    }
                }
                if (artifact.kind == "ESSENCE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onCleanupAction(artifact, CleanupActionType.KEEP) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Behalten") }
                        OutlinedButton(
                            onClick = { onUndoCleanup(artifact) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Undo") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = { onCleanupAction(artifact, CleanupActionType.MERGE) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Zusammenführen") }
                        TextButton(
                            onClick = { onCleanupAction(artifact, CleanupActionType.ARCHIVE) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Archivieren") }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Gedankenstrukturen", style = MaterialTheme.typography.titleMedium)
            if (workspaces.isEmpty()) {
                Text(
                    "Noch keine Gedankenlandkarte oder Entscheidungsstruktur.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            workspaces.forEach { workspace ->
                Surface(
                    onClick = { onOpenWorkspace(workspace) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (workspace.kind == "DECISION") {
                                Icons.Default.AccountTree
                            } else {
                                Icons.Default.Lightbulb
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(
                                if (workspace.kind == "DECISION") {
                                    "Entscheidungsstruktur"
                                } else {
                                    "Gedankenlandkarte"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                workspace.title,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Tippen zum Öffnen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteWorkspace(workspace) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Gespeicherte Gedankenstruktur löschen",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CondenseSourceDialog(
    base: EntryEntity,
    entries: List<EntryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    val candidates = remember(base.id, entries) {
        CondenseSelection.candidates(base, entries)
    }
    var query by rememberSaveable(base.id) { mutableStateOf("") }
    var selectedIds by rememberSaveable(base.id) {
        mutableStateOf(arrayListOf<String>())
    }
    val selectedSet = selectedIds.toSet()
    val visibleEntries = remember(candidates, query, selectedIds) {
        CondenseSelection.filter(candidates, query)
            .sortedWith(
                compareByDescending<EntryEntity> { it.id in selectedSet }
                    .thenByDescending { it.updatedAt },
            )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Gedanken verdichten")
                Text(
                    "${selectedIds.size + 1} von maximal " +
                        "${CondenseSelection.MAX_ADDITIONAL_SOURCES + 1} Quellen",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPane(
                    modifier = Modifier.fillMaxWidth(),
                    radius = 18.dp,
                    padding = PaddingValues(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                Icons.Default.Note,
                                contentDescription = null,
                                modifier = Modifier.padding(9.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                base.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Ausgangsnotiz · immer enthalten",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Fest ausgewählt",
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Notizen und Ideen durchsuchen") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
                Text(
                    "Wähle mindestens eine weitere Quelle. Ausgewählte Einträge stehen oben.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (visibleEntries.isEmpty()) {
                    Text(
                        if (candidates.isEmpty()) {
                            "Keine weiteren geeigneten Einträge vorhanden."
                        } else {
                            "Keine passenden Einträge gefunden."
                        },
                        modifier = Modifier.padding(vertical = 28.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(330.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visibleEntries, key = { it.id }) { entry ->
                            val checked = entry.id in selectedSet
                            val canSelect = checked ||
                                selectedIds.size < CondenseSelection.MAX_ADDITIONAL_SOURCES
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .toggleable(
                                        value = checked,
                                        enabled = canSelect,
                                        role = Role.Checkbox,
                                        onValueChange = {
                                            selectedIds = ArrayList(
                                                CondenseSelection.toggle(
                                                    selectedIds.toSet(),
                                                    entry.id,
                                                ),
                                            )
                                        },
                                    ),
                                shape = RoundedCornerShape(16.dp),
                                color = if (checked) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = null)
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                entry.title,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                entryKindLabel(entry.kind),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                        Text(
                                            entry.transcript,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            formatDate(entry.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedIds.toList()) },
                enabled = selectedIds.isNotEmpty(),
            ) {
                Icon(Icons.Default.Compress, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (selectedIds.isEmpty()) {
                        "Weitere Quelle wählen"
                    } else {
                        "${selectedIds.size + 1} Quellen verdichten"
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        },
    )
}

@Composable
private fun ExportEntryDialog(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    onDismiss: () -> Unit,
    onExport: (String, String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text exportieren") },
        text = { Text("Wähle ein portables Dateiformat.") },
        confirmButton = {
            TextButton(onClick = { onExport("md", formatExport(entry, marks, markdown = true)) }) {
                Text("Markdown")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onExport("txt", formatExport(entry, marks, markdown = false)) }) {
                    Text("Text")
                }
                TextButton(onClick = onDismiss) {
                    Text("Abbrechen")
                }
            }
        },
    )
}

@Composable
private fun LoadingCaptureScreen() {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.height(20.dp))
            Text("Offline-Sprachmodell wird geladen …")
            Text(
                "Kein Audio verlässt dein Gerät.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RecordingScreen(
    state: CaptureState.Recording,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AssistChip(onClick = {}, label = { Text("● Offline") })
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
                    "Aufnahme pausiert",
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
                                "Ich höre zu …",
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
                        contentDescription = if (state.isPaused) {
                            "Aufnahme fortsetzen"
                        } else {
                            "Aufnahme pausieren"
                        },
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
                        contentDescription = "Aufnahme stoppen",
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Text(
                if (state.isPaused) "Fortsetzen oder stoppen" else "Pausieren oder stoppen",
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun FinalizingScreen(state: CaptureState.Finalizing) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.height(20.dp))
            Text(state.status)
            if (state.transcript.isNotBlank()) {
                Text(
                    state.transcript,
                    modifier = Modifier.padding(top = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DraftScreen(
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
                Text("Gedanke prüfen", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${draft.language.label} · ${formatDuration(draft.durationMs)} · ${draft.processingModel}",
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
                        Text("Verwerfen")
                    }
                    Button(onClick = onSave, modifier = Modifier.weight(1f)) {
                        Text("Speichern")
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
                                Text(
                                    when (kind) {
                                        EntryKind.INBOX -> "Inbox"
                                        EntryKind.NOTE -> "Notiz"
                                        EntryKind.TASK -> "Task"
                                        EntryKind.DREAM -> "Traum"
                                    },
                                )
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
                            label = { Text("Füllwörter prüfen") },
                        )
                    }
                    if (draft.cleanupUndoText != null) {
                        AssistChip(
                            onClick = onUndoFillerCleanup,
                            label = { Text("Bereinigung rückgängig") },
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = onUpdateTitle,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Titel") },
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
                            Text(if (showRaw) "Korrigierten Text zeigen" else "Live-Rohtext zeigen")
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
                    label = { Text(if (showRaw) "Live-Rohtext" else "Korrigiertes Transkript") },
                    readOnly = showRaw,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        }
    }
    if (showFillerPreview) {
        AlertDialog(
            onDismissRequest = { showFillerPreview = false },
            title = { Text("Füllwörter entfernen?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Vorschau", fontWeight = FontWeight.SemiBold)
                    Text(cleanedTranscript)
                    Text(
                        "Der Live-Rohtext bleibt unverändert.",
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
                ) { Text("Übernehmen") }
            },
            dismissButton = {
                TextButton(onClick = { showFillerPreview = false }) { Text("Abbrechen") }
            },
        )
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1_000
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun formatDate(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault())
        .format(Date(timestamp))

private fun formatTime(timestamp: Long): String =
    DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()).format(Date(timestamp))

private fun entryKindLabel(kind: EntryKind): String = when (kind) {
    EntryKind.INBOX -> "Inbox"
    EntryKind.NOTE -> "Notiz"
    EntryKind.TASK -> "Task"
    EntryKind.DREAM -> "Traum"
}

private fun formatDateSection(key: String): String {
    val date = LocalDate.parse(key)
    val today = LocalDate.now()
    return when (date) {
        today -> "Heute"
        today.minusDays(1) -> "Gestern"
        else -> DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault()).format(
            Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant()),
        )
    }
}

private fun safeFilename(title: String): String =
    title.trim()
        .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_")
        .trim('_')
        .ifBlank { "noice-export" }
        .take(80)

private fun formatExport(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    markdown: Boolean,
): String {
    val kind = when (entry.kind) {
        EntryKind.INBOX -> "Inbox"
        EntryKind.NOTE -> "Notiz"
        EntryKind.TASK -> "Task"
        EntryKind.DREAM -> "Traum"
    }
    return if (markdown) {
        buildString {
            appendLine("# ${entry.title}")
            appendLine()
            appendLine("- Typ: $kind")
            appendLine("- Sprache: ${entry.language.label}")
            appendLine("- Erstellt: ${formatDate(entry.createdAt)}")
            if (entry.kind == EntryKind.TASK) {
                appendLine("- Status: ${if (entry.taskState == TaskState.DONE) "Erledigt" else "Offen"}")
            }
            appendLine()
            appendLine(
                MarkedText.markdown(
                    entry.transcript,
                    marks.map {
                        MarkRange(
                            it.startOffset,
                            it.endOffset,
                            it.selectedText,
                            it.status != "ORPHANED",
                        )
                    },
                ),
            )
        }
    } else {
        buildString {
            appendLine(entry.title)
            appendLine()
            appendLine("Typ: $kind")
            appendLine("Sprache: ${entry.language.label}")
            appendLine("Erstellt: ${formatDate(entry.createdAt)}")
            if (entry.kind == EntryKind.TASK) {
                appendLine("Status: ${if (entry.taskState == TaskState.DONE) "Erledigt" else "Offen"}")
            }
            appendLine()
            appendLine(entry.transcript)
        }
    }
}
