package de.noice.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.NoiceApplication
import de.noice.app.speaker.SpeakerSettingsState
import de.noice.app.speaker.TitaNetModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NoiceApplication).container
    private val speakerSettings = container.speakerSettings
    private val speakerStateHolder = container.speakerStateHolder

    val speakerSettingsState: StateFlow<SpeakerSettingsState> = speakerStateHolder.state

    fun setSpeakerDiarizationEnabled(enabled: Boolean) {
        val installed = TitaNetModel.isInstalled(getApplication())
        val actual = enabled && installed
        speakerSettings.enabled = actual
        speakerStateHolder.update {
            it.copy(
                enabled = actual,
                modelInstalled = installed,
                message = if (enabled && !installed) {
                    "Installiere zuerst das TitaNet-Modell."
                } else {
                    null
                },
            )
        }
    }

    fun installTitaNet() {
        if (speakerStateHolder.state.value.downloading) return
        speakerStateHolder.update {
            it.copy(downloading = true, downloadProgress = 0f, message = null)
        }
        viewModelScope.launch {
            runCatching {
                TitaNetModel.install(getApplication()) { progress ->
                    speakerStateHolder.update { it.copy(downloadProgress = progress) }
                }
            }.onSuccess {
                speakerStateHolder.update {
                    it.copy(
                        downloading = false,
                        downloadProgress = 1f,
                        modelInstalled = true,
                        message = "TitaNet ist installiert. Du kannst die Sprechererkennung aktivieren.",
                    )
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                speakerStateHolder.update {
                    it.copy(
                        downloading = false,
                        downloadProgress = 0f,
                        modelInstalled = TitaNetModel.isInstalled(getApplication()),
                        message = error.message ?: "TitaNet konnte nicht installiert werden.",
                    )
                }
            }
        }
    }

    fun dismissSpeakerSettingsMessage() {
        speakerStateHolder.update { it.copy(message = null) }
    }
}
