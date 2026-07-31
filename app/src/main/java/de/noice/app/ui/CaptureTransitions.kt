package de.noice.app.ui

import kotlin.reflect.KClass

/**
 * Erwartete Übergänge der Aufnahme-Zustandsmaschine.
 *
 * Ersetzt die bisher verstreuten ad-hoc `is`-Prüfungen: Der ViewModel-Setter
 * protokolliert jeden Übergang, der nicht in dieser Tabelle steht. Ungültige
 * Übergänge werden weiterhin angewendet (kein Verhaltensbruch), sind aber
 * im Log sichtbar statt still.
 */
object CaptureTransitions {
    private val allowedTargets: Map<KClass<out CaptureState>, Set<KClass<out CaptureState>>> =
        mapOf(
            CaptureState.Idle::class to setOf(
                CaptureState.Loading::class,
                CaptureState.Draft::class,
                CaptureState.Idle::class,
            ),
            CaptureState.Loading::class to setOf(
                CaptureState.Recording::class,
                CaptureState.Error::class,
                CaptureState.Idle::class,
            ),
            CaptureState.Recording::class to setOf(
                CaptureState.Recording::class,
                CaptureState.Finalizing::class,
                CaptureState.Draft::class,
                CaptureState.Error::class,
                CaptureState.Idle::class,
            ),
            CaptureState.Finalizing::class to setOf(
                CaptureState.Draft::class,
                CaptureState.Error::class,
                CaptureState.Idle::class,
            ),
            CaptureState.Draft::class to setOf(
                CaptureState.Draft::class,
                CaptureState.Idle::class,
            ),
            CaptureState.Error::class to setOf(
                CaptureState.Idle::class,
                CaptureState.Loading::class,
            ),
        )

    fun isExpected(from: CaptureState, to: CaptureState): Boolean =
        allowedTargets[from::class]?.contains(to::class) == true
}
