package de.noice.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.Limits
import de.noice.app.NoiceApplication
import de.noice.app.ai.CloudAiConfiguration
import de.noice.app.ai.CloudAiProvider
import de.noice.app.data.EntryEntity
import de.noice.app.data.NoteChatMessageEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NoteChatUiState(
    val working: Boolean = false,
    val errorMessage: String? = null,
)

private const val NOTE_CHAT_CANCELLED_MESSAGE =
    "Die Antwort wurde abgebrochen. Du kannst die Frage erneut senden."

class NoteChatViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NoiceApplication).container
    private val featureDao = container.database.featureDao()
    private val aiFeatures = container.aiFeatureService
    private val cloudAiSettings = container.cloudAiSettings
    private val aiRuns = container.aiRunController

    private val _noteChatState = MutableStateFlow(NoteChatUiState())
    val noteChatState: StateFlow<NoteChatUiState> = _noteChatState.asStateFlow()
    private val _cloudAiConfiguration = MutableStateFlow(cloudAiSettings.configuration())
    val cloudAiConfiguration: StateFlow<CloudAiConfiguration> =
        _cloudAiConfiguration.asStateFlow()
    val noteChatMessages: StateFlow<List<NoteChatMessageEntity>> =
        featureDao.observeAllNoteChatMessages()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(Limits.STATE_FLOW_STOP_TIMEOUT_MS),
                emptyList(),
            )

    fun askNote(entry: EntryEntity, question: String, useCloud: Boolean) {
        if (_noteChatState.value.working) return
        val token = aiRuns.begin(viewModelScope, "Notizgespräch") ?: return
        _noteChatState.value = NoteChatUiState(working = true)
        aiRuns.track(
            viewModelScope.launch {
                try {
                    runCatching {
                        val configuration = _cloudAiConfiguration.value
                        aiRuns.updatePhase(
                            token,
                            if (useCloud) {
                                "Notiz an ${configuration.provider.label} senden"
                            } else {
                                "Gemma 4 diskutiert die Notiz lokal"
                            },
                        )
                        aiFeatures.discussNote(
                            entry = entry,
                            question = question,
                            cloud = useCloud,
                            cloudConfiguration = configuration,
                            cloudApiKey = if (useCloud) {
                                cloudAiSettings.apiKey(configuration.provider)
                            } else {
                                ""
                            },
                        )
                    }.onSuccess {
                        _noteChatState.value = NoteChatUiState()
                    }.onFailure { error ->
                        if (error is CancellationException) {
                            _noteChatState.value = NoteChatUiState(
                                errorMessage = NOTE_CHAT_CANCELLED_MESSAGE,
                            )
                            throw error
                        }
                        _noteChatState.value = NoteChatUiState(
                            errorMessage = error.message
                                ?: "Die Frage konnte nicht beantwortet werden.",
                        )
                    }
                } finally {
                    aiRuns.finish(token)
                }
            },
        )
    }

    fun cancelAiGeneration() {
        val noteChatWasWorking = _noteChatState.value.working
        aiRuns.cancel()
        if (noteChatWasWorking) {
            _noteChatState.value = NoteChatUiState(
                errorMessage = NOTE_CHAT_CANCELLED_MESSAGE,
            )
        }
    }

    fun clearNoteChat(entry: EntryEntity) {
        viewModelScope.launch {
            featureDao.deleteNoteChatMessages(entry.id)
            _noteChatState.value = NoteChatUiState()
        }
    }

    fun dismissNoteChatError() {
        _noteChatState.value = _noteChatState.value.copy(errorMessage = null)
    }

    fun saveCloudAiConfiguration(
        provider: CloudAiProvider,
        model: String,
        replacementApiKey: String?,
    ) {
        runCatching {
            cloudAiSettings.selectProvider(provider)
            cloudAiSettings.saveModel(provider, model)
            replacementApiKey?.let { cloudAiSettings.saveApiKey(provider, it) }
            cloudAiSettings.configuration()
        }.onSuccess {
            _cloudAiConfiguration.value = it
            _noteChatState.value = NoteChatUiState()
        }.onFailure {
            _noteChatState.value = NoteChatUiState(
                errorMessage = it.message
                    ?: "Cloud-AI-Einstellungen konnten nicht gespeichert werden.",
            )
        }
    }
}
