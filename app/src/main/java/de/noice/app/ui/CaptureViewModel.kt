package de.noice.app.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.NoiceApplication
import de.noice.app.audio.AudioQuality
import de.noice.app.audio.Recorder
import de.noice.app.audio.RecorderCallbacks
import de.noice.app.audio.RecordingResult
import de.noice.app.data.CaptureDraftDao
import de.noice.app.data.CaptureDraftEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import de.noice.app.speaker.SpeakerSettingsStateHolder
import de.noice.app.speaker.TitaNetSpeakerTracker
import de.noice.app.stt.NearRealtimeSttEngine
import de.noice.app.stt.TaskCommandParser
import de.noice.app.text.FillerWordCleaner
import de.noice.app.text.TitleSuggester
import de.noice.app.time.AppClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

/**
 * Persistenz der laufenden Aufnahme als Entwurf (P27): Überlebt einen
 * Prozess-Tod während/nach der Aufnahme und wird beim nächsten Start
 * restauriert, damit der Entwurf gespeichert oder verworfen werden kann.
 */
internal class CaptureDraftStore(
    private val dao: CaptureDraftDao,
    private val clock: AppClock,
) {
    private var startedAt: Long? = null
    private var lastPersistedCommitted = ""

    /** Setzt Sitzungsstempel und Änderungsverfolgung für eine neue Aufnahme zurück. */
    fun beginSession() {
        startedAt = null
        lastPersistedCommitted = ""
    }

    /** `true` genau einmal pro neuem Transkript-Stand (Drosselung der Persistenz). */
    fun consumeChanged(committedText: String): Boolean {
        if (committedText == lastPersistedCommitted) return false
        lastPersistedCommitted = committedText
        return true
    }

    suspend fun persist(committedText: String, language: SpeechLanguage, kind: EntryKind) {
        val started = startedAt ?: clock.nowMillis().also { startedAt = it }
        dao.upsertDraft(
            CaptureDraftEntity(
                committedText = committedText,
                language = language.name,
                kind = kind.name,
                startedAt = started,
                updatedAt = clock.nowMillis(),
            ),
        )
    }

    /** Liest einen unterbrochenen Entwurf; leere Entwürfe werden entsorgt. */
    suspend fun restore(): CaptureDraft? {
        val draft = dao.draft()
        if (draft != null && draft.committedText.isBlank()) {
            dao.deleteDraft()
        }
        return draft
            ?.takeIf { it.committedText.isNotBlank() }
            ?.let { entity ->
                val language = runCatching { SpeechLanguage.valueOf(entity.language) }
                    .getOrDefault(SpeechLanguage.GERMAN)
                val kind = runCatching { EntryKind.valueOf(entity.kind) }
                    .getOrDefault(EntryKind.INBOX)
                CaptureDraft(
                    title = suggestedTitle(entity.committedText, language),
                    transcript = entity.committedText,
                    rawTranscript = entity.committedText,
                    processingModel = "Parakeet live (wiederhergestellt)",
                    language = language,
                    durationMs = 0,
                    kind = kind,
                )
            }
    }

    suspend fun clear() {
        dao.deleteDraft()
    }
}

/** Startparameter einer Aufnahme; Callback bei fehlschlagendem TitaNet-Start. */
internal data class RecordingPlan(
    val language: SpeechLanguage,
    val model: SttModel,
    val speakerTrackingEnabled: Boolean,
    val onTitaNetStartFailed: (String?) -> Unit,
)

/** Besitzt Recorder-Instanz und Timer; das ViewModel hält nur den UI-Zustand. */
internal class RecorderSession {
    private var recorder: Recorder? = null
    private var timerJob: Job? = null

    suspend fun start(
        context: Context,
        scope: CoroutineScope,
        plan: RecordingPlan,
        callbacks: RecorderCallbacks,
    ) {
        val speakerTracker = if (plan.speakerTrackingEnabled) {
            runCatching { TitaNetSpeakerTracker(context) }
                .onFailure { plan.onTitaNetStartFailed(it.message) }
                .getOrNull()
        } else {
            null
        }
        Recorder(
            context = context,
            sttEngine = NearRealtimeSttEngine(context, plan.model),
            sttModel = plan.model,
            speakerTracker = speakerTracker,
        ).also { recorder = it }.start(scope, plan.language, callbacks)
    }

    fun startTimer(scope: CoroutineScope, isRecording: () -> Boolean, tick: (Long?) -> Unit) {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (true) {
                delay(TIMER_TICK_MS)
                if (!isRecording()) break
                tick(recorder?.activeDurationMs())
            }
        }
    }

    fun stop() {
        timerJob?.cancel()
        recorder?.stop()
    }

    fun togglePause(currentlyPaused: Boolean): Boolean =
        if (currentlyPaused) recorder?.resume() == true else recorder?.pause() == true

    fun cancelTimer() {
        timerJob?.cancel()
    }

    fun cancel() {
        timerJob?.cancel()
        recorder?.cancel()
    }

    private companion object {
        const val TIMER_TICK_MS = 200L
    }
}

// Der Share-Target-Einstieg (P46) bringt die Klasse auf elf öffentliche
// Funktionen – eine über dem Detekt-Schwellwert; Aufsplitten des ohnehin
// schlanken Aufnahme-ViewModels wäre hier künstlich.
@Suppress("TooManyFunctions")
class CaptureViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val app = application as NoiceApplication
    private val clock: AppClock = app.container.clock
    private val entryDao = app.database.entryDao()
    private val speakerStateHolder = app.container.speakerStateHolder
    private val draftStore = CaptureDraftStore(app.database.captureDraftDao(), clock)
    private val session = RecorderSession()
    private val _captureState = MutableStateFlow<CaptureState>(CaptureState.Idle)
    val captureState: StateFlow<CaptureState> = _captureState.asStateFlow()

    /**
     * Einzige Schreibstelle für den Aufnahmezustand. Unerwartete Übergänge
     * (siehe [CaptureTransitions]) werden protokolliert statt still ignoriert.
     */
    private var captureStateValue: CaptureState
        get() = _captureState.value
        set(next) {
            if (!CaptureTransitions.isExpected(_captureState.value, next)) {
                Log.w(TAG, "Unerwarteter Aufnahme-Übergang: ${_captureState.value} -> $next")
            }
            _captureState.value = next
        }
    private val _language = MutableStateFlow(SpeechLanguage.GERMAN)
    val language: StateFlow<SpeechLanguage> = _language.asStateFlow()
    private var requestedKind = EntryKind.INBOX

    init {
        viewModelScope.launch {
            draftStore.restore()?.let { captureStateValue = CaptureState.Draft(it) }
        }
        // Der Recorder gehört diesem ViewModel und wird mit ihm aufgeräumt.
        viewModelScope.launch {
            try {
                awaitCancellation()
            } finally {
                session.cancel()
            }
        }
    }

    fun selectLanguage(language: SpeechLanguage) {
        if (_captureState.value is CaptureState.Idle || _captureState.value is CaptureState.Error) {
            _language.value = language
        }
    }

    /**
     * Share-Target (P46): Über „Teilen“ empfangener Text wird als Inbox-
     * Entwurf vorbefüllt und landet im bestehenden Draft-Screen. Läuft
     * bereits eine Aufnahme oder ein Entwurf, wird der Text verworfen,
     * statt den aktuellen Zustand zu überschreiben.
     */
    fun receiveSharedText(text: String) {
        if (_captureState.value !is CaptureState.Idle &&
            _captureState.value !is CaptureState.Error
        ) return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        captureStateValue = CaptureState.Draft(
            CaptureDraft(
                title = suggestedTitle(trimmed, _language.value),
                transcript = trimmed,
                rawTranscript = trimmed,
                processingModel = "Geteilter Text",
                language = _language.value,
                durationMs = 0,
                kind = EntryKind.INBOX,
            ),
        )
    }

    fun startRecording(kind: EntryKind = EntryKind.INBOX) {
        if (_captureState.value !is CaptureState.Idle &&
            _captureState.value !is CaptureState.Error
        ) return
        val selectedLanguage = _language.value
        val selectedModel = SttModel.PARAKEET
        requestedKind = kind
        draftStore.beginSession()
        captureStateValue = CaptureState.Loading
        val stateAccess = CaptureStateAccess(
            current = { captureStateValue },
            set = { captureStateValue = it },
        )
        val callbacks = buildRecorderCallbacks(
            state = stateAccess,
            onCommittedText = draftPersister(draftStore, viewModelScope, selectedLanguage) {
                requestedKind
            },
            onFinished = { result ->
                finishRecording(result, session, selectedLanguage, requestedKind, stateAccess.set)
            },
        )
        viewModelScope.launch {
            runCatching {
                session.start(
                    context = getApplication(),
                    scope = viewModelScope,
                    plan = RecordingPlan(
                        language = selectedLanguage,
                        model = selectedModel,
                        speakerTrackingEnabled = speakerStateHolder.state.value.enabled,
                        onTitaNetStartFailed = titaNetFailureHandler(speakerStateHolder),
                    ),
                    callbacks = callbacks,
                )
            }.onFailure { error ->
                stateAccess.set(
                    CaptureState.Error(
                        error.message ?: "Die Aufnahme konnte nicht gestartet werden.",
                    ),
                )
            }.onSuccess {
                if (_captureState.value is CaptureState.Loading) {
                    stateAccess.set(
                        CaptureState.Recording(
                            language = selectedLanguage,
                            sttModel = selectedModel,
                        ),
                    )
                }
                startElapsedTimer(session, viewModelScope, stateAccess, selectedLanguage)
            }
        }
    }

    fun stopRecording() {
        val current = _captureState.value as? CaptureState.Recording ?: return
        captureStateValue = CaptureState.Finalizing(
            transcript = listOf(current.committedText, current.partialText)
                .filter(String::isNotBlank)
                .joinToString(" "),
            language = current.language,
            sttModel = current.sttModel,
        )
        session.stop()
    }

    fun toggleRecordingPause() {
        val current = _captureState.value as? CaptureState.Recording ?: return
        if (session.togglePause(current.isPaused)) {
            captureStateValue = current.copy(
                isPaused = !current.isPaused,
                audioLevel = 0f,
                audioQuality = AudioQuality.TOO_QUIET,
            )
        }
    }

    fun updateDraft(
        title: String? = null,
        transcript: String? = null,
        kind: EntryKind? = null,
    ) {
        val current = (_captureState.value as? CaptureState.Draft)?.value ?: return
        captureStateValue = CaptureState.Draft(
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
        captureStateValue = CaptureState.Draft(
            current.copy(
                transcript = cleaned,
                cleanupUndoText = current.transcript,
            ),
        )
    }

    fun undoFillerCleanup() {
        val current = (_captureState.value as? CaptureState.Draft)?.value ?: return
        val previous = current.cleanupUndoText ?: return
        captureStateValue = CaptureState.Draft(
            current.copy(transcript = previous, cleanupUndoText = null),
        )
    }

    fun saveDraft() {
        val draft = (_captureState.value as? CaptureState.Draft)?.value ?: return
        viewModelScope.launch {
            entryDao.insert(
                EntryEntity(
                    title = draft.title.ifBlank {
                        suggestedTitle(draft.transcript, _language.value)
                    },
                    transcript = draft.transcript,
                    rawTranscript = draft.rawTranscript,
                    processingModel = draft.processingModel,
                    kind = draft.kind,
                    language = draft.language,
                    audioPath = "",
                    durationMs = draft.durationMs,
                ),
            )
            // Gespeicherter Entwurf darf nach einem Neustart nicht erneut
            // restauriert werden – wie in discardDraft() löschen.
            runCatching { draftStore.clear() }
            captureStateValue = CaptureState.Idle
        }
    }

    fun discardDraft() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { draftStore.clear() }
        }
        captureStateValue = CaptureState.Idle
    }

    fun dismissError() {
        captureStateValue = CaptureState.Idle
    }

    private companion object {
        const val TAG = "CaptureViewModel"
    }
}

private fun suggestedTitle(text: String, language: SpeechLanguage): String =
    TitleSuggester.suggest(text, language)

/** Persistiert neue Transkript-Stände gedrosselt auf tatsächliche Änderungen. */
private fun draftPersister(
    store: CaptureDraftStore,
    scope: CoroutineScope,
    language: SpeechLanguage,
    kind: () -> EntryKind,
): (String) -> Unit = { text ->
    if (store.consumeChanged(text)) {
        scope.launch(Dispatchers.IO) {
            runCatching { store.persist(text, language, kind()) }
        }
    }
}

/** Deaktiviert die Sprechererkennung sichtbar, wenn TitaNet nicht startet. */
private fun titaNetFailureHandler(
    holder: SpeakerSettingsStateHolder,
): (String?) -> Unit = { message ->
    holder.update {
        it.copy(
            enabled = false,
            message = "TitaNet konnte nicht gestartet werden: $message",
        )
    }
}

/** Tickt während der Aufnahme die verstrichene Zeit in den UI-Zustand. */
private fun startElapsedTimer(
    session: RecorderSession,
    scope: CoroutineScope,
    state: CaptureStateAccess,
    language: SpeechLanguage,
) {
    session.startTimer(
        scope = scope,
        isRecording = { state.current() is CaptureState.Recording },
    ) tick@{ elapsed ->
        val current = state.current() as? CaptureState.Recording ?: return@tick
        state.set(
            current.copy(
                elapsedMs = elapsed ?: current.elapsedMs,
                language = language,
            ),
        )
    }
}

/** Wandelt das Aufnahmeergebnis in einen Entwurf (oder Fehler) um. */
private fun finishRecording(
    result: Result<RecordingResult>,
    session: RecorderSession,
    language: SpeechLanguage,
    requestedKind: EntryKind,
    setState: (CaptureState) -> Unit,
) {
    session.cancelTimer()
    result.onSuccess { recording ->
        val rawTranscript = recording.transcript.trim()
        val transcript = recording.speakerTranscript?.trim()
            ?.takeIf(String::isNotBlank)
            ?: rawTranscript
        setState(
            CaptureState.Draft(
                CaptureDraft(
                    title = suggestedTitle(rawTranscript, language),
                    transcript = transcript,
                    rawTranscript = rawTranscript,
                    processingModel = if (recording.speakerTranscript != null) {
                        "Parakeet live · TitaNet Sprecher"
                    } else {
                        "Parakeet live"
                    },
                    language = language,
                    durationMs = recording.durationMs,
                    kind = if (
                        requestedKind == EntryKind.INBOX &&
                        TaskCommandParser.isTask(rawTranscript, language)
                    ) {
                        EntryKind.TASK
                    } else {
                        requestedKind
                    },
                ),
            ),
        )
    }.onFailure { error ->
        setState(
            CaptureState.Error(
                error.message ?: "Die Aufnahme wurde unerwartet beendet.",
            ),
        )
    }
}

/** Lese-/Schreibzugriff auf den Aufnahmezustand, gebündelt für die Callbacks. */
internal data class CaptureStateAccess(
    val current: () -> CaptureState,
    val set: (CaptureState) -> Unit,
)

internal fun buildRecorderCallbacks(
    state: CaptureStateAccess,
    onCommittedText: (String) -> Unit,
    onFinished: (Result<RecordingResult>) -> Unit,
): RecorderCallbacks = RecorderCallbacks(
    onUpdate = onUpdate@{ update ->
        // Der finale Text muss auch dann übernommen werden, wenn der State
        // bereits weiter ist (Finalizing/Draft) – Text-Persistenz zuerst.
        onCommittedText(update.committedText)
        // Verspätete Updates (z. B. session.finish() nach stopRecording())
        // dürfen Finalizing/Error nicht zurück nach Recording kippen (F39).
        val current = state.current() as? CaptureState.Recording ?: return@onUpdate
        state.set(
            current.copy(
                committedText = update.committedText,
                partialText = update.partialText,
            ),
        )
    },
    onAudioLevel = audioLevel@{ level ->
        val current = state.current() as? CaptureState.Recording
            ?: return@audioLevel
        state.set(
            current.copy(
                audioLevel = level.relativeRms,
                audioQuality = level.quality,
            ),
        )
    },
    onFinished = onFinished,
    onInterruption = {
        // Audio-Fokus verloren (z.B. Anruf): Recorder hat bereits
        // pausiert, UI-Zustand nachziehen.
        val current = state.current() as? CaptureState.Recording
        if (current != null && !current.isPaused) {
            state.set(
                current.copy(
                    isPaused = true,
                    audioLevel = 0f,
                    audioQuality = AudioQuality.TOO_QUIET,
                ),
            )
        }
    },
)
