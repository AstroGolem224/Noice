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
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        File(filesDir, "audio").deleteRecursively()
        applicationScope.launch {
            database.entryDao().clearLegacyAudioPaths()
            val featureDao = database.featureDao()
            featureDao.allDerivedTexts().forEach { value ->
                val cleaned = VisibleSourceReferenceCleaner.clean(value.content)
                if (cleaned != value.content) {
                    featureDao.upsertDerivedText(value.copy(content = cleaned))
                }
            }
        }
    }
}
