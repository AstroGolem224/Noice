package de.noice.app.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import de.noice.app.Limits
import de.noice.app.data.SpeechLanguage
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Fehlerursachen der Sprachausgabe; die UI übersetzt sie über stringResource. */
enum class TtsErrorReason {
    /** Keine TTS-Engine installiert oder Initialisierung fehlgeschlagen. */
    NO_ENGINE,

    /** Keine (Offline-)Stimme für die gewünschte Sprache vorhanden. */
    LANGUAGE_UNAVAILABLE,

    /** Die Synthese wurde von der Engine mit einem Fehler beendet. */
    SYNTHESIS_FAILED,
}

sealed interface TtsState {
    data object Idle : TtsState

    /** Laufende Ausgabe; `utteranceIndex` ist 1-basiert für die Anzeige. */
    data class Speaking(val utteranceIndex: Int, val utteranceCount: Int) : TtsState
    data class Error(val reason: TtsErrorReason) : TtsState
}

/**
 * Lokale Vorlese-Funktion (P47): Dünner Wrapper um die Android-TTS-Engine.
 * Arbeitet ausschließlich mit installierten (Offline-)Stimmen und meldet
 * fehlende Engine/Stimme als deutsch auflösbaren Fehlerzustand statt zu
 * crashen. Lange Texte werden über [UtteranceSplitter] an Satzgrenzen in
 * Utterances geteilt; der Fortschritt läuft über [state].
 *
 * Lebenszyklus: gehört dem AppContainer und wird in `close()` heruntergefahren.
 */
class NoiceSpeaker(context: Context) {
    private val _state = MutableStateFlow<TtsState>(TtsState.Idle)
    val state: StateFlow<TtsState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var engineReady = false
    private val utteranceTracker = UtteranceTracker()

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            // Callbacks verworfener Generationen (QUEUE_FLUSH) ignorieren.
            val index = utteranceTracker.currentIndexOf(utteranceId) ?: return
            _state.value = TtsState.Speaking(
                utteranceIndex = index + 1,
                utteranceCount = utteranceTracker.count(),
            )
        }

        override fun onDone(utteranceId: String?) {
            if (utteranceTracker.finishIfLast(utteranceId)) {
                _state.value = TtsState.Idle
            }
        }

        @Deprecated("Von UtteranceProgressListener vorgegeben; meldet nur den Fehler weiter.")
        override fun onError(utteranceId: String?) {
            onError(utteranceId, TextToSpeech.ERROR)
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            utteranceTracker.reset()
            _state.value = TtsState.Error(TtsErrorReason.SYNTHESIS_FAILED)
        }
    }

    init {
        val engine = TextToSpeech(context.applicationContext) { status ->
            engineReady = status == TextToSpeech.SUCCESS
            if (!engineReady) {
                _state.value = TtsState.Error(TtsErrorReason.NO_ENGINE)
            }
        }
        engine.setOnUtteranceProgressListener(progressListener)
        tts = engine
    }

    /**
     * Liest [text] in der Sprache des Eintrags vor. Läuft bereits eine
     * Ausgabe, wird sie ersetzt (QUEUE_FLUSH auf der ersten Utterance).
     */
    fun speak(text: String, language: SpeechLanguage) {
        val engine = tts?.takeIf { engineReady }
        if (engine == null) {
            _state.value = TtsState.Error(TtsErrorReason.NO_ENGINE)
            return
        }
        val locale = when (language) {
            SpeechLanguage.GERMAN -> Locale.GERMANY
            SpeechLanguage.ENGLISH -> Locale.US
        }
        if (engine.isLanguageAvailable(locale) < TextToSpeech.LANG_AVAILABLE) {
            _state.value = TtsState.Error(TtsErrorReason.LANGUAGE_UNAVAILABLE)
            return
        }
        val utterances = UtteranceSplitter.split(text, Limits.TTS_MAX_UTTERANCE_CHARS)
        if (utterances.isNotEmpty()) {
            engine.language = locale
            utteranceTracker.start(utterances.size)
            utterances.forEachIndexed { index, chunk ->
                val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                engine.speak(chunk, queueMode, SPEAK_PARAMS, utteranceTracker.utteranceId(index))
            }
        }
    }

    /** Bricht eine laufende Ausgabe ab; ohne laufende Ausgabe ein No-Op. */
    fun stop() {
        utteranceTracker.reset()
        tts?.stop()
        _state.value = TtsState.Idle
    }

    /** Gibt die Engine frei; danach ist die Instanz nicht mehr nutzbar. */
    fun shutdown() {
        utteranceTracker.reset()
        tts?.stop()
        tts?.shutdown()
        tts = null
        engineReady = false
        _state.value = TtsState.Idle
    }

    private companion object {
        val SPEAK_PARAMS = Bundle()
    }
}
