package de.noice.app.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import de.noice.app.backup.BackupRestorePlanner
import de.noice.app.backup.NoiceBackupArchive
import de.noice.app.backup.RestoreMode
import de.noice.app.backup.RoomBackupStore
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.NoiceDatabase
import de.noice.app.data.SpeechLanguage
import kotlinx.coroutines.launch

/** Debug-only, isolated restore drill against an in-memory Room database. */
class BackupSmokeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        preferences.edit().clear().putString("status", "running").apply()
        lifecycleScope.launch {
            val database = Room.inMemoryDatabaseBuilder(
                this@BackupSmokeActivity,
                NoiceDatabase::class.java,
            ).build()
            runCatching {
                val store = RoomBackupStore(database)
                database.entryDao().insert(
                    EntryEntity(
                        id = "backup-smoke-entry",
                        title = "Sonderzeichen äöü",
                        transcript = "Text bleibt vollständig offline.",
                        rawTranscript = "Text bleibt vollständig offline.",
                        processingModel = "Parakeet live",
                        kind = EntryKind.DREAM,
                        language = SpeechLanguage.GERMAN,
                        audioPath = "",
                        durationMs = 1234,
                    ),
                )
                val archive = NoiceBackupArchive()
                val validated = archive.validate(
                    archive.writeToBytes(store.snapshot(), "debug-smoke", 42L),
                )
                store.inTransaction { clearAll() }
                check(database.entryDao().getAll().isEmpty())
                val result = BackupRestorePlanner().restore(
                    validated,
                    store,
                    RestoreMode.REPLACE,
                )
                val restored = database.entryDao().getAll().single()
                check(result.restored.entries == 1)
                check(restored.kind == EntryKind.DREAM)
                check(restored.title == "Sonderzeichen äöü")
                check(restored.audioPath.isEmpty())
            }.onSuccess {
                preferences.edit().putString("status", "ok").apply()
            }.onFailure { error ->
                preferences.edit()
                    .putString("status", "error")
                    .putString("error", error.javaClass.simpleName + ": " + error.message)
                    .apply()
            }
            database.close()
            finish()
        }
    }

    private companion object {
        const val PREFERENCES = "backup_smoke"
    }
}
