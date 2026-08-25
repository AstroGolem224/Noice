package de.noice.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.BuildConfig
import de.noice.app.NoiceApplication
import de.noice.app.backup.BackupRestorePlanner
import de.noice.app.backup.NoiceBackupArchive
import de.noice.app.backup.RestoreMode
import de.noice.app.backup.RestorePreview
import de.noice.app.backup.ValidatedBackup
import de.noice.app.time.AppClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BackupUiState {
    data object Idle : BackupUiState
    data class Working(val message: String) : BackupUiState
    data class RestoreReady(
        val backup: ValidatedBackup,
        val preview: RestorePreview,
    ) : BackupUiState
    data class Done(val message: String) : BackupUiState
    data class Error(val message: String) : BackupUiState
}

class BackupViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val clock: AppClock = (application as NoiceApplication).container.clock
    private val backupStore = (application as NoiceApplication).container.backupStore
    private val backupArchive = NoiceBackupArchive()
    private val backupPlanner = BackupRestorePlanner()
    private val _backupState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    fun exportBackup(uri: Uri) {
        _backupState.value = BackupUiState.Working("Sicherung wird erstellt …")
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val payload = backupStore.snapshot()
                    getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?.use { output ->
                            backupArchive.write(
                                payload = payload,
                                appVersion = BuildConfig.VERSION_NAME,
                                createdAt = clock.nowMillis(),
                                output = output,
                            )
                        } ?: error("Die Sicherungsdatei konnte nicht geöffnet werden.")
                }
            }.onSuccess {
                _backupState.value = BackupUiState.Done("Lokale Sicherung abgeschlossen.")
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _backupState.value = BackupUiState.Error(
                    error.message ?: "Sicherung fehlgeschlagen.",
                )
            }
        }
    }

    fun prepareRestore(uri: Uri) {
        _backupState.value = BackupUiState.Working("Sicherung wird geprüft …")
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val backup = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use(backupArchive::validate)
                        ?: error("Die Sicherungsdatei konnte nicht geöffnet werden.")
                    BackupUiState.RestoreReady(
                        backup = backup,
                        preview = backupPlanner.preview(
                            backup,
                            backupStore.existingIds(),
                            RestoreMode.MERGE,
                        ),
                    )
                }
            }.onSuccess { _backupState.value = it }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _backupState.value = BackupUiState.Error(
                        error.message ?: "Sicherung ist ungültig.",
                    )
                }
        }
    }

    fun confirmRestore(mode: RestoreMode) {
        val ready = _backupState.value as? BackupUiState.RestoreReady ?: return
        _backupState.value = BackupUiState.Working("Daten werden wiederhergestellt …")
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    backupPlanner.restore(ready.backup, backupStore, mode)
                }
            }.onSuccess { result ->
                _backupState.value = BackupUiState.Done(
                    "${result.restored.totalRecords} Datensätze wiederhergestellt.",
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _backupState.value = BackupUiState.Error(
                    error.message ?: "Wiederherstellung fehlgeschlagen.",
                )
            }
        }
    }

    fun dismissBackupState() {
        _backupState.value = BackupUiState.Idle
    }
}
