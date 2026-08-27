package de.noice.app

import de.noice.app.ai.AiFeatureService
import de.noice.app.ai.CloudAiSettingsStore
import de.noice.app.backup.RoomBackupStore
import de.noice.app.data.CleanupActionStore
import de.noice.app.data.EntryRepository
import de.noice.app.data.EntryFeatureRepository
import de.noice.app.data.EntryEditingRepository
import de.noice.app.search.LocalSemanticSearch
import de.noice.app.speaker.SpeakerSettingsStateHolder
import de.noice.app.speaker.SpeakerSettingsStore
import de.noice.app.time.AppClock
import de.noice.app.tts.NoiceSpeaker
import de.noice.app.ui.AiRunController
import de.noice.app.ui.AiStateHolder

/**
 * Manueller DI-Container (P11): App-weite Services werden hier genau einmal
 * lazy erzeugt statt verstreut in ViewModels per Konstruktor. Besitzt auch
 * den Lebenszyklus der `Closeable`-Services; ViewModels schließen sie nicht
 * mehr selbst (sie überleben Konfigurationswechsel).
 */
class AppContainer(private val app: NoiceApplication) {
    /** Zentrale Uhr; ViewModels beziehen sie von hier (Reflexions-Konstruktoren bleiben frei von Zusatzparametern). */
    val clock: AppClock = AppClock.SYSTEM
    val database by lazy { app.database }
    val entryRepository by lazy { EntryRepository(database) }
    val entryFeatures by lazy { EntryFeatureRepository(database, clock) }
    val entryEditing by lazy { EntryEditingRepository(database, clock) }
    val backupStore by lazy { RoomBackupStore(database) }
    val cleanupActions by lazy { CleanupActionStore(database, clock) }
    val aiFeatureService by lazy { AiFeatureService(app, database) }
    val cloudAiSettings by lazy { CloudAiSettingsStore(app) }
    val speakerSettings by lazy { SpeakerSettingsStore(app) }
    val semanticSearch by lazy { LocalSemanticSearch(app, database) }

    // Geteilte UI-Zustände der aufgesplitterten ViewModels (P2): Sie koppeln
    // die ViewModels nicht aneinander, sondern an den Container.
    val aiRunController by lazy { AiRunController() }
    val aiStateHolder by lazy { AiStateHolder() }
    val speakerStateHolder by lazy { SpeakerSettingsStateHolder(app, speakerSettings) }

    /** Lokale Vorlese-Funktion (P47); wird hier mit dem Container beendet. */
    val noiceSpeaker by lazy { NoiceSpeaker(app) }

    /** Prozess-Ende-Aufräumen; Gemma entlädt sich zusätzlich selbst warm. */
    fun close() {
        runCatching { aiFeatureService.close() }
        runCatching { semanticSearch.close() }
        runCatching { noiceSpeaker.shutdown() }
    }
}
