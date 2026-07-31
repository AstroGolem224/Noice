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
    val container by lazy { AppContainer(this) }
    val entryRepository by lazy { container.entryRepository }
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        File(filesDir, "audio").deleteRecursively()
        applicationScope.launch {
            database.entryDao().clearLegacyAudioPaths()
            cleanVisibleSourceReferencesOnce()
        }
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
