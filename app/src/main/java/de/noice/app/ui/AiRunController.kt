package de.noice.app.ui

import de.noice.app.time.AppClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * App-weit geteilte Steuerung für KI-Läufe (P2): Besitzt den [AiRunCoordinator],
 * den aktiven Lauf-Job und den Status-Flow. Liegt im `AppContainer`, damit
 * `AiViewModel`, `WorkspaceViewModel` und `NoteChatViewModel` denselben Lauf
 * sehen und abbrechen können, ohne voneinander abzuhängen. Jobs laufen im
 * `viewModelScope` des jeweiligen Aufrufers und enden mit dessen Lebenszyklus.
 */
class AiRunController(clock: AppClock = AppClock.SYSTEM) {
    private val coordinator = AiRunCoordinator(clock::elapsedRealtime)
    private val _status = MutableStateFlow<AiRunStatus?>(null)
    val status: StateFlow<AiRunStatus?> = _status.asStateFlow()
    private var runJob: Job? = null
    private var tickerJob: Job? = null

    /** Startet einen Lauf samt Status-Ticker; `null`, wenn bereits einer läuft. */
    fun begin(scope: CoroutineScope, feature: String): Long? {
        val token = coordinator.tryStart(feature, "Anfrage lokal vorbereiten") ?: return null
        _status.value = coordinator.snapshot(token)
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                delay(STATUS_TICK_MS)
                _status.value = coordinator.snapshot(token) ?: break
            }
        }
        return token
    }

    /** Registriert die Coroutine des Laufs, damit [cancel] sie abbrechen kann. */
    fun track(job: Job) {
        runJob = job
    }

    fun updatePhase(token: Long, phase: String) {
        coordinator.updatePhase(token, phase)?.let { _status.value = it }
    }

    fun finish(token: Long) {
        if (coordinator.finish(token)) {
            tickerJob?.cancel()
            tickerJob = null
            _status.value = null
            runJob = null
        }
    }

    fun cancel() {
        runJob?.cancel()
        runJob = null
        tickerJob?.cancel()
        tickerJob = null
        coordinator.cancel()
        _status.value = null
    }

    private companion object {
        const val STATUS_TICK_MS = 1_000L
    }
}
