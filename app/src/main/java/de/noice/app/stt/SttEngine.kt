package de.noice.app.stt

import de.noice.app.data.SpeechLanguage

data class TranscriptUpdate(
    val committedText: String,
    val partialText: String,
)

interface SttSession : AutoCloseable {
    fun acceptPcm(buffer: ByteArray, length: Int): TranscriptUpdate
    fun flushSegment(): TranscriptUpdate
    fun finish(): TranscriptUpdate
}

interface SttEngine {
    suspend fun open(language: SpeechLanguage): SttSession
}

class MissingModelException(language: SpeechLanguage) :
    IllegalStateException("Das Offline-Modell für ${language.label} fehlt.")
