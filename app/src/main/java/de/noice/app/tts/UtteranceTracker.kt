package de.noice.app.tts

/**
 * Thread-sichere Verwaltung der Utterance-IDs einer TTS-Ausgabe (F28).
 *
 * Jede Ausgabe bildet eine Generation; IDs tragen Generation und Index
 * (`"<generation>:<index>"`). Callbacks veralteter Generationen – z. B.
 * `onDone` von Utterances, die ein neues `speak()` per QUEUE_FLUSH verworfen
 * hat – werden so erkannt und ignoriert, statt den State fälschlich auf
 * Idle zu setzen. Wird vom UI-Thread und den TTS-Binder-Threads genutzt.
 */
internal class UtteranceTracker {
    private val lock = Any()
    private var generation = 0
    private var count = 0

    /** Startet eine neue Generation mit [utteranceCount] Utterances. */
    fun start(utteranceCount: Int) = synchronized(lock) {
        generation += 1
        count = utteranceCount
    }

    /** Beendet die aktuelle Generation; ausstehende Callbacks werden verworfen. */
    fun reset() = synchronized(lock) {
        generation += 1
        count = 0
    }

    /** ID der [index]-ten Utterance der aktuellen Generation. */
    fun utteranceId(index: Int): String = synchronized(lock) { "$generation:$index" }

    /** Anzahl der Utterances der aktuellen Generation. */
    fun count(): Int = synchronized(lock) { count }

    /**
     * 0-basierter Index, wenn [utteranceId] zur aktuellen Generation gehört,
     * sonst null (veralteter oder fremder Callback).
     */
    fun currentIndexOf(utteranceId: String?): Int? = synchronized(lock) {
        indexOfLocked(utteranceId)
    }

    /**
     * true, wenn [utteranceId] die letzte Utterance der aktuellen Generation
     * abschließt; beendet die Generation dann (späte Callbacks werden verworfen).
     */
    fun finishIfLast(utteranceId: String?): Boolean = synchronized(lock) {
        val index = indexOfLocked(utteranceId) ?: return@synchronized false
        if (index < count - 1) return@synchronized false
        generation += 1
        count = 0
        true
    }

    private fun indexOfLocked(utteranceId: String?): Int? {
        val separator = utteranceId?.indexOf(':') ?: return null
        if (separator < 0) return null
        val idGeneration = utteranceId.substring(0, separator).toIntOrNull() ?: return null
        val index = utteranceId.substring(separator + 1).toIntOrNull() ?: return null
        return if (idGeneration == generation && index in 0 until count) index else null
    }
}
