package de.noice.app.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.NoiceApplication
import de.noice.app.BuildConfig
import de.noice.app.backup.BackupRestorePlanner
import de.noice.app.backup.NoiceBackupArchive
import de.noice.app.backup.RestoreMode
import de.noice.app.backup.RestorePreview
import de.noice.app.backup.RoomBackupStore
import de.noice.app.backup.ValidatedBackup
import de.noice.app.audio.Recorder
import de.noice.app.audio.RecordingResult
import de.noice.app.audio.AudioQuality
import de.noice.app.ai.AiFeatureResult
import de.noice.app.ai.AiFeatureService
import de.noice.app.ai.CloudAiConfiguration
import de.noice.app.ai.CloudAiProvider
import de.noice.app.ai.CloudAiSettingsStore
import de.noice.app.ai.WorkspaceInteractions
import de.noice.app.ai.WorkspaceMarkdownExporter
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.WorkspaceEntity
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.NoteChatMessageEntity
import de.noice.app.data.CriterionWeightEntity
import de.noice.app.data.CleanupActionStore
import de.noice.app.data.CleanupActionType
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState
import de.noice.app.data.SttModel
import de.noice.app.stt.NearRealtimeSttEngine
import de.noice.app.stt.TaskCommandParser
import de.noice.app.search.LocalSemanticSearch
import de.noice.app.speaker.SpeakerSettingsState
import de.noice.app.speaker.SpeakerSettingsStore
import de.noice.app.speaker.TitaNetModel
import de.noice.app.speaker.TitaNetSpeakerTracker
import de.noice.app.text.FillerWordCleaner
import de.noice.app.text.TitleSuggester
import de.noice.app.text.TextMarkAnchor
import de.noice.app.text.TextMarkAnchors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CaptureDraft(
    val title: String,
    val transcript: String,
    val rawTranscript: String,
    val processingModel: String,
    val language: SpeechLanguage,
    val durationMs: Long,
    val kind: EntryKind = EntryKind.INBOX,
    val cleanupUndoText: String? = null,
)

sealed interface CaptureState {
    data object Idle : CaptureState
    data object Loading : CaptureState
    data class Recording(
        val committedText: String = "",
        val partialText: String = "",
        val elapsedMs: Long = 0,
        val audioLevel: Float = 0f,
        val audioQuality: AudioQuality = AudioQuality.TOO_QUIET,
        val isPaused: Boolean = false,
        val language: SpeechLanguage,
        val sttModel: SttModel,
    ) : CaptureState
    data class Finalizing(
        val transcript: String,
        val language: SpeechLanguage,
        val sttModel: SttModel,
        val status: String = "Letzten Sprachabschnitt abschließen …",
    ) : CaptureState
    data class Draft(val value: CaptureDraft) : CaptureState
    data class Error(val message: String) : CaptureState
}

sealed interface BackupUiState {
    data object Idle : BackupUiState
    data class Working(val message: String) : BackupUiState
    data class RestoreReady(
        val backup: ValidatedBackup,
        val preview: RestorePreview,
    ) : BackupUiState
    data class Done(val message: String) : BackupUiState
    data class Error(val message: String) : BackupUiState
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Working(val feature: String) : AiUiState
    data class Result(val value: AiFeatureResult) : AiUiState
    data class WorkspaceEditor(
        val workspace: WorkspaceEntity,
        val nodes: List<IdeaNodeEntity>,
        val edges: List<IdeaEdgeEntity>,
        val markdown: String,
        val criterionWeights: List<CriterionWeightEntity> = emptyList(),
        val refiningNodeId: String? = null,
        val errorMessage: String? = null,
    ) : AiUiState
    data class Error(val feature: String, val message: String) : AiUiState
}

data class SearchUiState(
    val query: String = "",
    val entryIds: List<String> = emptyList(),
    val working: Boolean = false,
    val semanticRankingUsed: Boolean = false,
    val modelInstalled: Boolean = false,
    val message: String? = null,
)

data class NoteChatUiState(
    val working: Boolean = false,
    val errorMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NoiceApplication
    private val dao = app.database.entryDao()
    private val featureDao = app.database.featureDao()
    private val backupStore = RoomBackupStore(app.database)
    private val backupArchive = NoiceBackupArchive()
    private val backupPlanner = BackupRestorePlanner()
    private val aiFeatures = AiFeatureService(application, app.database)
    private val cloudAiSettings = CloudAiSettingsStore(application)
    private val speakerSettings = SpeakerSettingsStore(application)
    private val semanticSearch = LocalSemanticSearch(application, app.database)
    private val cleanupActions = CleanupActionStore(app.database)
    private var recorder: Recorder? = null
    private val _captureState = MutableStateFlow<CaptureState>(CaptureState.Idle)
    val captureState: StateFlow<CaptureState> = _captureState.asStateFlow()
    private val _language = MutableStateFlow(SpeechLanguage.GERMAN)
    val language: StateFlow<SpeechLanguage> = _language.asStateFlow()
    private var timerJob: Job? = null
    private var aiJob: Job? = null
    private var aiElapsedJob: Job? = null
    private val aiRunCoordinator = AiRunCoordinator(SystemClock::elapsedRealtime)
    private var requestedKind = EntryKind.INBOX

    init {
        migrateLegacyAutoTitles()
    }

    val entries: StateFlow<List<EntryEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val marks: StateFlow<List<EntryMarkEntity>> = featureDao.observeAllMarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val derivedTexts: StateFlow<List<DerivedTextEntity>> = featureDao.observeAllDerivedTexts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val workspaces: StateFlow<List<WorkspaceEntity>> = featureDao.observeWorkspaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val noteChatMessages: StateFlow<List<NoteChatMessageEntity>> =
        featureDao.observeAllNoteChatMessages()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _backupState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()
    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()
    private val _aiRunStatus = MutableStateFlow<AiRunStatus?>(null)
    val aiRunStatus: StateFlow<AiRunStatus?> = _aiRunStatus.asStateFlow()
    private val _noteChatState = MutableStateFlow(NoteChatUiState())
    val noteChatState: StateFlow<NoteChatUiState> = _noteChatState.asStateFlow()
    private val _cloudAiConfiguration = MutableStateFlow(cloudAiSettings.configuration())
    val cloudAiConfiguration: StateFlow<CloudAiConfiguration> =
        _cloudAiConfiguration.asStateFlow()
    private val _speakerSettingsState = MutableStateFlow(
        SpeakerSettingsState(
            enabled = speakerSettings.enabled && TitaNetModel.isInstalled(application),
            modelInstalled = TitaNetModel.isInstalled(application),
        ),
    )
    val speakerSettingsState: StateFlow<SpeakerSettingsState> =
        _speakerSettingsState.asStateFlow()
    private val _searchState = MutableStateFlow(
        SearchUiState(modelInstalled = semanticSearch.isInstalled),
    )
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()
    private var searchJob: Job? = null

    fun selectLanguage(language: SpeechLanguage) {
        if (_captureState.value is CaptureState.Idle || _captureState.value is CaptureState.Error) {
            _language.value = language
        }
    }

    fun startRecording(kind: EntryKind = EntryKind.INBOX) {
        if (_captureState.value !is CaptureState.Idle &&
            _captureState.value !is CaptureState.Error
        ) return
        val selectedLanguage = _language.value
        val selectedModel = SttModel.PARAKEET
        requestedKind = kind
        _captureState.value = CaptureState.Loading
        viewModelScope.launch {
            runCatching {
                Recorder(
                    context = getApplication(),
                    sttEngine = NearRealtimeSttEngine(getApplication(), selectedModel),
                    sttModel = selectedModel,
                    speakerTracker = if (_speakerSettingsState.value.enabled) {
                        runCatching { TitaNetSpeakerTracker(getApplication()) }
                            .onFailure {
                                _speakerSettingsState.value = _speakerSettingsState.value.copy(
                                    enabled = false,
                                    message = "TitaNet konnte nicht gestartet werden: ${it.message}",
                                )
                            }
                            .getOrNull()
                    } else {
                        null
                    },
                ).also { recorder = it }.start(
                    scope = viewModelScope,
                    language = selectedLanguage,
                    onUpdate = { update ->
                        val current = _captureState.value
                        val elapsed = (current as? CaptureState.Recording)?.elapsedMs ?: 0
                        _captureState.value = CaptureState.Recording(
                            committedText = update.committedText,
                            partialText = update.partialText,
                            elapsedMs = elapsed,
                            audioLevel = (current as? CaptureState.Recording)?.audioLevel ?: 0f,
                            audioQuality = (current as? CaptureState.Recording)?.audioQuality
                                ?: AudioQuality.TOO_QUIET,
                            isPaused = (current as? CaptureState.Recording)?.isPaused ?: false,
                            language = selectedLanguage,
                            sttModel = selectedModel,
                        )
                    },
                    onAudioLevel = { level ->
                        val current = _captureState.value as? CaptureState.Recording
                            ?: return@start
                        _captureState.value = current.copy(
                            audioLevel = level.relativeRms,
                            audioQuality = level.quality,
                        )
                    },
                    onFinished = ::onRecordingFinished,
                )
            }.onFailure { error ->
                _captureState.value = CaptureState.Error(
                    error.message ?: "Die Aufnahme konnte nicht gestartet werden.",
                )
            }.onSuccess {
                if (_captureState.value is CaptureState.Loading) {
                    _captureState.value = CaptureState.Recording(
                        language = selectedLanguage,
                        sttModel = selectedModel,
                    )
                }
                startTimer(selectedLanguage)
            }
        }
    }

    fun stopRecording() {
        val current = _captureState.value as? CaptureState.Recording ?: return
        _captureState.value = CaptureState.Finalizing(
            transcript = listOf(current.committedText, current.partialText)
                .filter(String::isNotBlank)
                .joinToString(" "),
            language = current.language,
            sttModel = current.sttModel,
        )
        timerJob?.cancel()
        recorder?.stop()
    }

    fun toggleRecordingPause() {
        val current = _captureState.value as? CaptureState.Recording ?: return
        val changed = if (current.isPaused) recorder?.resume() == true else recorder?.pause() == true
        if (changed) {
            _captureState.value = current.copy(
                isPaused = !current.isPaused,
                audioLevel = 0f,
                audioQuality = AudioQuality.TOO_QUIET,
            )
        }
    }

    private fun startTimer(language: SpeechLanguage) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(200)
                val current = _captureState.value as? CaptureState.Recording ?: break
                _captureState.value = current.copy(
                    elapsedMs = recorder?.activeDurationMs() ?: current.elapsedMs,
                    language = language,
                )
            }
        }
    }

    private fun onRecordingFinished(result: Result<RecordingResult>) {
        timerJob?.cancel()
        result.onSuccess { recording ->
            val rawTranscript = recording.transcript.trim()
            val transcript = recording.speakerTranscript?.trim()
                ?.takeIf(String::isNotBlank)
                ?: rawTranscript
            _captureState.value = CaptureState.Draft(
                CaptureDraft(
                    title = suggestedTitle(rawTranscript),
                    transcript = transcript,
                    rawTranscript = rawTranscript,
                    processingModel = if (recording.speakerTranscript != null) {
                        "Parakeet live · TitaNet Sprecher"
                    } else {
                        "Parakeet live"
                    },
                    language = _language.value,
                    durationMs = recording.durationMs,
                    kind = if (
                        requestedKind == EntryKind.INBOX &&
                        TaskCommandParser.isTask(rawTranscript, _language.value)
                    ) {
                        EntryKind.TASK
                    } else {
                        requestedKind
                    },
                ),
            )
        }.onFailure { error ->
            _captureState.value = CaptureState.Error(
                error.message ?: "Die Aufnahme wurde unerwartet beendet.",
            )
        }
    }

    fun updateDraft(
        title: String? = null,
        transcript: String? = null,
        kind: EntryKind? = null,
    ) {
        val current = (_captureState.value as? CaptureState.Draft)?.value ?: return
        _captureState.value = CaptureState.Draft(
            current.copy(
                title = title ?: current.title,
                transcript = transcript ?: current.transcript,
                kind = kind ?: current.kind,
                cleanupUndoText = if (transcript != null) null else current.cleanupUndoText,
            ),
        )
    }

    fun applyFillerCleanup() {
        val current = (_captureState.value as? CaptureState.Draft)?.value ?: return
        val cleaned = FillerWordCleaner.clean(current.transcript, current.language)
        if (cleaned == current.transcript) return
        _captureState.value = CaptureState.Draft(
            current.copy(
                transcript = cleaned,
                cleanupUndoText = current.transcript,
            ),
        )
    }

    fun undoFillerCleanup() {
        val current = (_captureState.value as? CaptureState.Draft)?.value ?: return
        val previous = current.cleanupUndoText ?: return
        _captureState.value = CaptureState.Draft(
            current.copy(transcript = previous, cleanupUndoText = null),
        )
    }

    fun saveDraft() {
        val draft = (_captureState.value as? CaptureState.Draft)?.value ?: return
        viewModelScope.launch {
            dao.insert(
                EntryEntity(
                    title = draft.title.ifBlank { suggestedTitle(draft.transcript) },
                    transcript = draft.transcript,
                    rawTranscript = draft.rawTranscript,
                    processingModel = draft.processingModel,
                    kind = draft.kind,
                    language = draft.language,
                    audioPath = "",
                    durationMs = draft.durationMs,
                ),
            )
            _captureState.value = CaptureState.Idle
        }
    }

    fun discardDraft() {
        _captureState.value = CaptureState.Idle
    }

    fun dismissError() {
        _captureState.value = CaptureState.Idle
    }

    fun setKind(entry: EntryEntity, kind: EntryKind) {
        viewModelScope.launch {
            dao.update(entry.copy(kind = kind, updatedAt = System.currentTimeMillis()))
        }
    }

    fun toggleDone(entry: EntryEntity) {
        viewModelScope.launch {
            val next = if (entry.taskState == TaskState.OPEN) TaskState.DONE else TaskState.OPEN
            dao.update(entry.copy(taskState = next, updatedAt = System.currentTimeMillis()))
        }
    }

    fun updateEntry(entry: EntryEntity, title: String, transcript: String) {
        viewModelScope.launch {
            val normalizedTranscript = transcript.trim()
            featureDao.marks(entry.id).forEach { mark ->
                val resolved = TextMarkAnchors.resolve(
                    normalizedTranscript,
                    TextMarkAnchor(
                        startOffset = mark.startOffset,
                        endOffset = mark.endOffset,
                        selectedText = mark.selectedText,
                        prefix = mark.prefixAnchor,
                        suffix = mark.suffixAnchor,
                        sourceHash = mark.sourceHash,
                    ),
                )
                featureDao.upsertMark(
                    mark.copy(
                        startOffset = resolved.startOffset,
                        endOffset = resolved.endOffset,
                        status = resolved.status.name,
                        sourceHash = TextMarkAnchors.sha256(normalizedTranscript),
                    ),
                )
            }
            dao.update(
                entry.copy(
                    title = title.ifBlank { suggestedTitle(normalizedTranscript, entry.language) },
                    transcript = normalizedTranscript,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun addMark(entry: EntryEntity, text: String, startOffset: Int, endOffset: Int) {
        viewModelScope.launch {
            runCatching { TextMarkAnchors.create(text, startOffset, endOffset) }
                .getOrNull()
                ?.let { anchor ->
                    featureDao.upsertMark(
                        EntryMarkEntity(
                            entryId = entry.id,
                            startOffset = anchor.startOffset,
                            endOffset = anchor.endOffset,
                            selectedText = anchor.selectedText,
                            prefixAnchor = anchor.prefix,
                            suffixAnchor = anchor.suffix,
                            sourceHash = anchor.sourceHash,
                        ),
                    )
                }
        }
    }

    fun deleteMark(mark: EntryMarkEntity) {
        viewModelScope.launch { featureDao.deleteMark(mark.id) }
    }

    fun exportBackup(uri: Uri) {
        _backupState.value = BackupUiState.Working("Sicherung wird erstellt …")
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val payload = backupStore.snapshot()
                    getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?.use { output ->
                            backupArchive.write(
                                payload = payload,
                                appVersion = BuildConfig.VERSION_NAME,
                                createdAt = System.currentTimeMillis(),
                                output = output,
                            )
                        } ?: error("Die Sicherungsdatei konnte nicht geöffnet werden.")
                }
            }.onSuccess {
                _backupState.value = BackupUiState.Done("Lokale Sicherung abgeschlossen.")
            }.onFailure { error ->
                _backupState.value = BackupUiState.Error(
                    error.message ?: "Sicherung fehlgeschlagen.",
                )
            }
        }
    }

    fun prepareRestore(uri: Uri) {
        _backupState.value = BackupUiState.Working("Sicherung wird geprüft …")
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val backup = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use(backupArchive::validate)
                        ?: error("Die Sicherungsdatei konnte nicht geöffnet werden.")
                    BackupUiState.RestoreReady(
                        backup = backup,
                        preview = backupPlanner.preview(
                            backup,
                            backupStore.existingIds(),
                            RestoreMode.MERGE,
                        ),
                    )
                }
            }.onSuccess { _backupState.value = it }
                .onFailure { error ->
                    _backupState.value = BackupUiState.Error(
                        error.message ?: "Sicherung ist ungültig.",
                    )
                }
        }
    }

    fun confirmRestore(mode: RestoreMode) {
        val ready = _backupState.value as? BackupUiState.RestoreReady ?: return
        _backupState.value = BackupUiState.Working("Daten werden wiederhergestellt …")
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    backupPlanner.restore(ready.backup, backupStore, mode)
                }
            }.onSuccess { result ->
                _backupState.value = BackupUiState.Done(
                    "${result.restored.totalRecords} Datensätze wiederhergestellt.",
                )
            }.onFailure { error ->
                _backupState.value = BackupUiState.Error(
                    error.message ?: "Wiederherstellung fehlgeschlagen.",
                )
            }
        }
    }

    fun dismissBackupState() {
        _backupState.value = BackupUiState.Idle
    }

    fun summarize(entry: EntryEntity) = runAiFeature("Zusammenfassung") { phase ->
        phase("Gemma 4 erzeugt und prüft die Kurzfassung")
        aiFeatures.summarize(entry)
    }

    fun suggestions(entry: EntryEntity) = runAiFeature("Vorschläge") { phase ->
        phase("Gemma 4 entwickelt passende nächste Schritte")
        aiFeatures.suggestions(entry)
    }

    fun askNote(entry: EntryEntity, question: String, useCloud: Boolean) {
        if (_noteChatState.value.working) return
        val token = beginAiRun("Notizgespräch") ?: return
        _noteChatState.value = NoteChatUiState(working = true)
        aiJob = viewModelScope.launch {
            try {
                val configuration = _cloudAiConfiguration.value
                updateAiPhase(
                    token,
                    if (useCloud) {
                        "Notiz an ${configuration.provider.label} senden"
                    } else {
                        "Gemma 4 diskutiert die Notiz lokal"
                    },
                )
                aiFeatures.discussNote(
                    entry = entry,
                    question = question,
                    cloud = useCloud,
                    cloudConfiguration = configuration,
                    cloudApiKey = if (useCloud) {
                        cloudAiSettings.apiKey(configuration.provider)
                    } else {
                        ""
                    },
                )
                _noteChatState.value = NoteChatUiState()
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) {
                    _noteChatState.value = NoteChatUiState(
                        errorMessage = "Die Antwort wurde abgebrochen. Du kannst die Frage erneut senden.",
                    )
                    throw error
                }
                _noteChatState.value = NoteChatUiState(
                    errorMessage = error.message ?: "Die Frage konnte nicht beantwortet werden.",
                )
            } finally {
                finishAiRun(token)
            }
        }
    }

    fun saveCloudAiConfiguration(
        provider: CloudAiProvider,
        model: String,
        replacementApiKey: String?,
    ) {
        runCatching {
            cloudAiSettings.selectProvider(provider)
            cloudAiSettings.saveModel(provider, model)
            replacementApiKey?.let { cloudAiSettings.saveApiKey(provider, it) }
            cloudAiSettings.configuration()
        }.onSuccess {
            _cloudAiConfiguration.value = it
            _noteChatState.value = NoteChatUiState()
        }.onFailure {
            _noteChatState.value = NoteChatUiState(
                errorMessage = it.message ?: "Cloud-AI-Einstellungen konnten nicht gespeichert werden.",
            )
        }
    }

    fun setSpeakerDiarizationEnabled(enabled: Boolean) {
        val installed = TitaNetModel.isInstalled(getApplication())
        val actual = enabled && installed
        speakerSettings.enabled = actual
        _speakerSettingsState.value = _speakerSettingsState.value.copy(
            enabled = actual,
            modelInstalled = installed,
            message = if (enabled && !installed) {
                "Installiere zuerst das TitaNet-Modell."
            } else {
                null
            },
        )
    }

    fun installTitaNet() {
        if (_speakerSettingsState.value.downloading) return
        _speakerSettingsState.value = _speakerSettingsState.value.copy(
            downloading = true,
            downloadProgress = 0f,
            message = null,
        )
        viewModelScope.launch {
            runCatching {
                TitaNetModel.install(getApplication()) { progress ->
                    _speakerSettingsState.value = _speakerSettingsState.value.copy(
                        downloadProgress = progress,
                    )
                }
            }.onSuccess {
                _speakerSettingsState.value = _speakerSettingsState.value.copy(
                    downloading = false,
                    downloadProgress = 1f,
                    modelInstalled = true,
                    message = "TitaNet ist installiert. Du kannst die Sprechererkennung aktivieren.",
                )
            }.onFailure {
                _speakerSettingsState.value = _speakerSettingsState.value.copy(
                    downloading = false,
                    downloadProgress = 0f,
                    modelInstalled = TitaNetModel.isInstalled(getApplication()),
                    message = it.message ?: "TitaNet konnte nicht installiert werden.",
                )
            }
        }
    }

    fun dismissSpeakerSettingsMessage() {
        _speakerSettingsState.value = _speakerSettingsState.value.copy(message = null)
    }

    fun clearNoteChat(entry: EntryEntity) {
        viewModelScope.launch {
            featureDao.deleteNoteChatMessages(entry.id)
            _noteChatState.value = NoteChatUiState()
        }
    }

    fun dismissNoteChatError() {
        _noteChatState.value = _noteChatState.value.copy(errorMessage = null)
    }

    fun brainstorm(entry: EntryEntity) = runAiFeature("Gedankenlandkarte") { phase ->
        phase("Gemma 4 erzeugt und prüft die Ideenstruktur")
        aiFeatures.brainstorm(entry)
    }

    fun decisionTree(entry: EntryEntity) = runAiFeature("Entscheidungsbaum") { phase ->
        phase("Gemma 4 erzeugt und prüft Entscheidungszweige")
        aiFeatures.decision(entry)
    }

    fun condense(entry: EntryEntity) = runAiFeature("Essenz") { phase ->
        phase("Ähnliche lokale Notizen auswählen")
        val candidates = dao.getAll()
        val ranked = semanticSearch.search(
            "${entry.title} ${entry.transcript}",
            candidates,
        )
        phase("Gemma 4 erzeugt und prüft die Essenz")
        aiFeatures.cleanup(entry, candidates, ranked.entryIds)
    }

    fun condenseSelected(entry: EntryEntity, sourceIds: List<String>) =
        runAiFeature("Essenz") { phase ->
            phase("Gewählte Quellen lokal prüfen")
            require(sourceIds.size in 1..CondenseSelection.MAX_ADDITIONAL_SOURCES) {
                "Wähle mindestens eine und höchstens " +
                    "${CondenseSelection.MAX_ADDITIONAL_SOURCES} weitere Quelle."
            }
            require(sourceIds.distinct().size == sourceIds.size && entry.id !in sourceIds) {
                "Die Quellenauswahl ist nicht eindeutig."
            }
            val selectedSources = sourceIds.map { id ->
                dao.getById(id) ?: error("Eine gewählte Quelle ist nicht mehr vorhanden.")
            }
            phase("Gemma 4 verdichtet ${selectedSources.size + 1} Quellen")
            aiFeatures.cleanupSelected(entry, selectedSources)
        }

    fun dismissAiState() {
        _aiState.value = AiUiState.Idle
    }

    fun search(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.value = SearchUiState(modelInstalled = semanticSearch.isInstalled)
            return
        }
        _searchState.value = _searchState.value.copy(query = query, working = true, message = null)
        searchJob = viewModelScope.launch {
            delay(180)
            runCatching { semanticSearch.search(query, dao.getAll()) }
                .onSuccess { result ->
                    _searchState.value = SearchUiState(
                        query = query,
                        entryIds = result.entryIds,
                        semanticRankingUsed = result.semanticRankingUsed,
                        modelInstalled = result.modelInstalled,
                        message = if (result.indexedEntries > 0) {
                            "${result.indexedEntries} Einträge lokal indexiert."
                        } else {
                            null
                        },
                    )
                }
                .onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) return@onFailure
                    _searchState.value = SearchUiState(
                        query = query,
                        modelInstalled = semanticSearch.isInstalled,
                        message = error.message ?: "Lokale Suche fehlgeschlagen.",
                    )
                }
        }
    }

    fun cancelAiGeneration() {
        val noteChatWasWorking = _noteChatState.value.working
        aiJob?.cancel()
        aiJob = null
        aiElapsedJob?.cancel()
        aiElapsedJob = null
        aiRunCoordinator.cancel()
        _aiRunStatus.value = null
        val editor = _aiState.value as? AiUiState.WorkspaceEditor
        if (editor?.refiningNodeId != null) {
            _aiState.value = editor.copy(refiningNodeId = null)
        }
        if (noteChatWasWorking) {
            _noteChatState.value = NoteChatUiState(
                errorMessage = "Die Antwort wurde abgebrochen. Du kannst die Frage erneut senden.",
            )
        }
    }

    fun openDerived(value: DerivedTextEntity) {
        viewModelScope.launch {
            val sourceIds = value.sourceEntryIds
                .split("\u001F")
                .filter { it.isNotBlank() }
            val sources = sourceIds.mapNotNull { dao.getById(it) }
            val content = buildString {
                append(value.content)
                if (sources.isNotEmpty()) {
                    appendLine()
                    appendLine()
                    appendLine("---")
                    appendLine()
                    appendLine("## Vollständige Quellen")
                    sources.forEach { source ->
                        appendLine()
                        appendLine("### ${source.title}")
                        appendLine(source.transcript)
                    }
                }
            }
            _aiState.value = AiUiState.Result(
                AiFeatureResult(
                    title = when (value.kind) {
                        "SUMMARY" -> "Zusammenfassung"
                        "SUGGESTIONS" -> "Vorschläge"
                        else -> "Essenz"
                    },
                    content = content,
                ),
            )
        }
    }

    fun deleteDerived(value: DerivedTextEntity) {
        viewModelScope.launch { featureDao.deleteDerivedText(value.id) }
    }

    fun openWorkspace(value: WorkspaceEntity) {
        viewModelScope.launch {
            showWorkspace(value)
        }
    }

    fun setWorkspaceNodeAccepted(node: IdeaNodeEntity, accepted: Boolean) {
        mutateWorkspace(node.workspaceId) { workspace ->
            featureDao.upsertNode(WorkspaceInteractions.setAccepted(node, accepted))
            featureDao.upsertWorkspace(workspace.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun editWorkspaceNode(node: IdeaNodeEntity, content: String) {
        mutateWorkspace(node.workspaceId) { workspace ->
            featureDao.upsertNode(WorkspaceInteractions.editNode(node, content))
            featureDao.upsertWorkspace(workspace.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun addDecisionOption(workspace: WorkspaceEntity, content: String) {
        mutateWorkspace(workspace.id) { current ->
            val addition = WorkspaceInteractions.addUserDecisionOption(
                workspace = current,
                nodes = featureDao.nodes(current.id),
                content = content,
            )
            featureDao.upsertNode(addition.node)
            featureDao.upsertEdges(listOf(addition.edge))
            featureDao.upsertWorkspace(current.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun setCriterionWeight(node: IdeaNodeEntity, weight: Int?) {
        if (node.type != "CRITERION" || weight?.let { it !in 0..100 } == true) return
        mutateWorkspace(node.workspaceId) { workspace ->
            if (weight == null) {
                featureDao.deleteCriterionWeight(node.id)
            } else {
                val existing = featureDao.criterionWeights(workspace.id)
                    .firstOrNull { it.criterionNodeId == node.id }
                featureDao.upsertCriterionWeight(
                    CriterionWeightEntity(
                        id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                        workspaceId = workspace.id,
                        criterionNodeId = node.id,
                        weight = weight,
                    ),
                )
            }
            featureDao.upsertWorkspace(workspace.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun applyCleanupAction(essence: DerivedTextEntity, type: CleanupActionType) {
        viewModelScope.launch {
            runCatching { cleanupActions.apply(essence, type) }
                .onSuccess {
                    _aiState.value = AiUiState.Result(
                        AiFeatureResult(
                            title = "Aktion bestätigt",
                            content = when (type) {
                                CleanupActionType.KEEP -> "Die Quellen bleiben unverändert erhalten."
                                CleanupActionType.MERGE ->
                                    "Die separate Essenz bleibt erhalten; ihre Quellen wurden archiviert."
                                CleanupActionType.ARCHIVE -> "Die Quellen wurden archiviert."
                            },
                        ),
                    )
                }
                .onFailure {
                    _aiState.value = AiUiState.Error(
                        "Notizen bereinigen",
                        it.message ?: "Die bestätigte Aktion konnte nicht gespeichert werden.",
                    )
                }
        }
    }

    fun undoCleanupAction(essence: DerivedTextEntity) {
        viewModelScope.launch {
            runCatching { cleanupActions.undo(essence.id) }
                .onSuccess { restored ->
                    _aiState.value = AiUiState.Result(
                        AiFeatureResult(
                            title = "Rückgängig",
                            content = if (restored) {
                                "Typ, Text, Aufgabenstatus und Archivstatus aller Quellen wurden wiederhergestellt."
                            } else {
                                "Für diese Essenz ist keine aktive Aktion vorhanden."
                            },
                        ),
                    )
                }
                .onFailure {
                    _aiState.value = AiUiState.Error(
                        "Rückgängig",
                        it.message ?: "Die Quellen konnten nicht wiederhergestellt werden.",
                    )
                }
        }
    }

    fun refineBrainstormNode(workspace: WorkspaceEntity, node: IdeaNodeEntity) {
        val editor = _aiState.value as? AiUiState.WorkspaceEditor ?: return
        if (editor.workspace.id != workspace.id || !node.accepted) return
        val token = beginAiRun("Idee raffinieren") ?: return
        _aiState.value = editor.copy(refiningNodeId = node.id, errorMessage = null)
        aiJob = viewModelScope.launch {
            try {
                updateAiPhase(token, "Gemma 4 erzeugt und prüft neue Unterideen")
                aiFeatures.refineBrainstormNode(workspace, node)
                val latest = featureDao.workspace(workspace.id) ?: workspace
                showWorkspace(latest)
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                val latest = _aiState.value as? AiUiState.WorkspaceEditor ?: editor
                _aiState.value = latest.copy(
                    refiningNodeId = null,
                    errorMessage = error.message
                        ?: "Die Idee konnte nicht raffiniert werden.",
                )
            } finally {
                finishAiRun(token)
            }
        }
    }

    private fun mutateWorkspace(
        workspaceId: String,
        action: suspend (WorkspaceEntity) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val workspace = featureDao.workspace(workspaceId)
                    ?: error("Workspace wurde nicht gefunden.")
                action(workspace)
                showWorkspace(featureDao.workspace(workspaceId) ?: workspace)
            }.onFailure { error ->
                _aiState.value = AiUiState.Error(
                    "Workspace bearbeiten",
                    error.message ?: "Änderung konnte nicht gespeichert werden.",
                )
            }
        }
    }

    private suspend fun showWorkspace(value: WorkspaceEntity) {
        val nodes = featureDao.nodes(value.id)
        val edges = featureDao.edges(value.id)
        _aiState.value = AiUiState.WorkspaceEditor(
            workspace = value,
            nodes = nodes,
            edges = edges,
            markdown = WorkspaceMarkdownExporter.export(value, nodes, edges),
            criterionWeights = featureDao.criterionWeights(value.id),
        )
    }

    fun deleteWorkspace(value: WorkspaceEntity) {
        viewModelScope.launch { featureDao.deleteWorkspace(value.id) }
    }

    private fun runAiFeature(
        label: String,
        action: suspend (setPhase: (String) -> Unit) -> AiFeatureResult,
    ) {
        val token = beginAiRun(label) ?: return
        aiJob = viewModelScope.launch {
            try {
                val result = action { phase -> updateAiPhase(token, phase) }
                _aiState.value = AiUiState.Result(
                    result.copy(
                        content = "✓ Dauerhaft lokal gespeichert.\n\n${result.content}",
                    )
                )
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                _aiState.value = AiUiState.Error(
                    label,
                    error.message ?: "Die lokale KI konnte das Ergebnis nicht erzeugen.",
                )
            } finally {
                finishAiRun(token)
            }
        }
    }

    private fun beginAiRun(feature: String): Long? {
        val token = aiRunCoordinator.tryStart(feature, "Anfrage lokal vorbereiten") ?: return null
        _aiRunStatus.value = aiRunCoordinator.snapshot(token)
        aiElapsedJob?.cancel()
        aiElapsedJob = viewModelScope.launch {
            while (true) {
                delay(1_000)
                val status = aiRunCoordinator.snapshot(token) ?: break
                _aiRunStatus.value = status
            }
        }
        return token
    }

    private fun updateAiPhase(token: Long, phase: String) {
        aiRunCoordinator.updatePhase(token, phase)?.let { _aiRunStatus.value = it }
    }

    private fun finishAiRun(token: Long) {
        if (aiRunCoordinator.finish(token)) {
            aiElapsedJob?.cancel()
            aiElapsedJob = null
            _aiRunStatus.value = null
            aiJob = null
        }
    }

    fun delete(entry: EntryEntity) {
        viewModelScope.launch {
            dao.delete(entry.id)
        }
    }

    override fun onCleared() {
        recorder?.cancel()
        aiFeatures.close()
        semanticSearch.close()
        super.onCleared()
    }

    private fun suggestedTitle(
        text: String,
        language: SpeechLanguage = _language.value,
    ): String = TitleSuggester.suggest(text, language)

    private fun migrateLegacyAutoTitles() {
        viewModelScope.launch {
            dao.getAll().forEach { entry ->
                val migrated = TitleSuggester.migrateLegacyAutoTitle(
                    title = entry.title,
                    transcript = entry.transcript,
                    language = entry.language,
                    createdAt = entry.createdAt,
                ) ?: return@forEach
                if (migrated != entry.title) {
                    dao.update(entry.copy(title = migrated))
                }
            }
        }
    }
}
