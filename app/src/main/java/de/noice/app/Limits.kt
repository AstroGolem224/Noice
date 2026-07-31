package de.noice.app

/**
 * Zentrale Tuning-Konstanten der App.
 *
 * Werte, die bisher als Magic Numbers über die Pakete verstreut waren.
 * Änderungen hier wirken appweit – Kommentare begründen die Herkunft.
 */
object Limits {
    // Aufnahme (audio/Recorder.kt)
    /** Intervall, in dem der geglättete Mikrofonpegel an die UI gemeldet wird. */
    const val LEVEL_UPDATE_INTERVAL_MS = 100L

    /** Aufeinanderfolgende leere AudioRecord-Reads, bevor die Aufnahme fehlschlägt. */
    const val RECORDER_MAX_EMPTY_READS = 500

    // Lokale Gemma-Engine (ai/LocalGemmaEngine.kt)
    /** Mindestgröße des Modellartefakts; darunter gilt die Installation als unvollständig. */
    const val GEMMA_MINIMUM_MODEL_BYTES = 2_000_000_000L

    /** Das verteilte Gemma-Artefakt hat eine feste KV-Cache-Form; kleinere Werte schlagen fehl. */
    const val GEMMA_MAX_CONTEXT_TOKENS = 2_048

    /** Interaktives Limit je Generierung, bevor abgebrochen wird. */
    const val GEMMA_MAX_GENERATION_MS = 60_000L

    /** Warmhaltefenster der initialisierten Engine nach erfolgreicher Generierung. */
    const val GEMMA_KEEP_WARM_MS = 120_000L

    // Notizgespräch (ai/AiFeatureService.kt, ai/NoteChat.kt)
    const val MAX_CHAT_HISTORY_MESSAGES = 12
    const val MAX_CHAT_MESSAGE_CHARS = 4_000
    const val MAX_CHAT_ANSWER_CHARS = 12_000
    const val CLOUD_CONNECT_TIMEOUT_MS = 20_000
    const val CLOUD_READ_TIMEOUT_MS = 90_000
    const val CLOUD_MAX_OUTPUT_TOKENS = 600

    // Verdichtung (ai/AiFeatureService.kt)
    /** Zusätzliche Quellen neben der Basisnotiz. */
    const val MAX_CLEANUP_ADDITIONAL_SOURCES = 7

    // Suche (search/LocalSemanticSearch.kt, ui/SearchViewModel.kt)
    /** Obergrenze des lokalen Embedding-Index. */
    const val MAX_INDEXED_ENTRIES = 5_000

    /** Debounce zwischen Tastenschlag und Suchlauf. */
    const val SEARCH_DEBOUNCE_MS = 180L

    // UI (ui/EntryListViewModel.kt)
    /** Zeitfenster, in dem ein gelöschter Eintrag per „Rückgängig“ zurückkommt. */
    const val UNDO_DELETE_WINDOW_MS = 10_000L

    /** Inaktivitätsfenster, nach dem `stateIn`-Upstream-Flows abbestellt werden. */
    const val STATE_FLOW_STOP_TIMEOUT_MS = 5_000L

    // Desktop-Sync (sync/NoiceSyncProvider.kt)
    /** Schutzgrenze für über den SyncProvider eingehende Texte. */
    const val SYNC_MAX_TEXT_LENGTH = 1_000_000

    // Bearbeitungs-Historie (data/EntryRepository.kt)
    /** Ringpuffer-Größe der Bearbeitungs-Historie je Eintrag (P33). */
    const val MAX_REVISIONS_PER_ENTRY = 10

    // Sprachausgabe (tts/NoiceSpeaker.kt, tts/UtteranceSplitter.kt)
    /** Maximallänge einer TTS-Utterance; längere Texte werden an Satzgrenzen geteilt (P47). */
    const val TTS_MAX_UTTERANCE_CHARS = 3_500
}
