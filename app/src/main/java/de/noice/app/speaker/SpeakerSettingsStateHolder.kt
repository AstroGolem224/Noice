package de.noice.app.speaker

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-weit geteilter UI-Zustand der Sprechereinstellungen (P2): Das
 * `SettingsViewModel` schreibt ihn bei Nutzeraktionen, das `CaptureViewModel`
 * nur, wenn der TitaNet-Tracker beim Aufnahmestart scheitert. Liegt im
 * `AppContainer`, damit beide ViewModels unabhängig voneinander bleiben.
 */
class SpeakerSettingsStateHolder(
    context: Context,
    settings: SpeakerSettingsStore,
) {
    private val mutableState = MutableStateFlow(
        SpeakerSettingsState(
            enabled = settings.enabled && TitaNetModel.isInstalled(context),
            modelInstalled = TitaNetModel.isInstalled(context),
        ),
    )
    val state: StateFlow<SpeakerSettingsState> = mutableState.asStateFlow()

    fun update(transform: (SpeakerSettingsState) -> SpeakerSettingsState) {
        mutableState.value = transform(mutableState.value)
    }
}
