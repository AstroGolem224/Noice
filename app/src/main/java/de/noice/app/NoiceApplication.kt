package de.noice.app

import android.app.Application
import de.noice.app.data.NoiceDatabase
import de.noice.app.data.VisibleSourceReferenceCleaner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class NoiceApplication : Application() {
    val database by lazy { NoiceDatabase.create(this) }
    private val containerLazy = lazy { AppContainer(this) }
    val container by containerLazy
    val entryRepository by lazy { container.entryRepository }
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        File(filesDir, "audio").deleteRecursively()
        registerContainerShutdown()
        applicationScope.launch {
            database.maintenanceDao().clearLegacyAudioPaths()
            cleanVisibleSourceReferencesOnce()
        }
    }

    /**
     * F4: container.close() war bislang tot. Bewusst KEIN
     * ProcessLifecycleOwner/ON_STOP: Die Container-Services sind `lazy`
     * Singletons und nach close() endgültig tot (NoiceSpeaker hat dann keine
     * Engine mehr, LocalGemmaEngine bleibt `closed`). Ein bloßer
     * Hintergrundwechsel dürfte also weder laufende TTS-Wiedergabe abbrechen
     * noch beim Zurückkehren defekte Services hinterlassen – ON_DESTROY
     * dispatcht ProcessLifecycleOwner dokumentiert nie. Da Android keinen
     * garantierten Prozess-Ende-Callback kennt, ist ein JVM-Shutdown-Hook die
     * sichere Best-Effort-Variante: Er läuft nur bei kontrolliertem
     * Runtime-Ende (z. B. System.exit); beim harten Kill durchs System räumt
     * das OS die nativen Ressourcen (TTS-Verbindung, Gemma) ohnehin ab.
     */
    private fun registerContainerShutdown() {
        Runtime.getRuntime().addShutdownHook(Thread {
            // Nur aufräumen, wenn der Container überhaupt aufgebaut wurde –
            // sonst würde der Hook die Services beim Beenden erst erzeugen.
            if (containerLazy.isInitialized()) containerLazy.value.close()
        })
    }

    /**
     * Die Bereinigung sichtbarer Quellenreferenzen ist eine einmalige
     * Migration; danach wird sie per Flag übersprungen, statt bei jedem
     * App-Start alle abgeleiteten Texte zu durchlaufen.
     */
    private suspend fun cleanVisibleSourceReferencesOnce() {
        val preferences = getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
        if (preferences.getBoolean(KEY_SOURCE_REFS_CLEANED, false)) return
        val featureDao = database.featureDao()
        featureDao.allDerivedTexts().forEach { value ->
            val cleaned = VisibleSourceReferenceCleaner.clean(value.content)
            if (cleaned != value.content) {
                featureDao.upsertDerivedText(value.copy(content = cleaned))
            }
        }
        preferences.edit().putBoolean(KEY_SOURCE_REFS_CLEANED, true).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "noice_app_state"
        const val KEY_SOURCE_REFS_CLEANED = "visible_source_refs_cleaned"
    }
}
