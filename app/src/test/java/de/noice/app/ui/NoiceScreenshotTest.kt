package de.noice.app.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import de.noice.app.data.TaskState
import de.noice.app.audio.AudioQuality
import de.noice.app.ui.capture.RecordingScreen
import de.noice.app.ui.theme.NoiceTheme
import de.noice.app.ui.home.EntryCard
import org.junit.Rule
import org.junit.Test

/**
 * Screenshot-Tests (P42) für die Kernscreens im Hot-Glass-Design.
 * Snapshots liegen unter `app/src/test/snapshots/`, Aufnahme via
 * `./gradlew recordPaparazziDebug`, Verifikation in CI via
 * `verifyPaparazziDebug`.
 */
class NoiceScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5,
    )

    @Test
    fun recordingScreenActive() {
        paparazzi.snapshot {
            NoiceTheme {
            RecordingScreen(
                state = CaptureState.Recording(
                    committedText = "Das ist ein bereits erkannter Satz.",
                    partialText = "und hier spricht man gerade",
                    elapsedMs = 65_000,
                    audioLevel = 0.4f,
                    audioQuality = AudioQuality.GOOD,
                    isPaused = false,
                    language = SpeechLanguage.GERMAN,
                    sttModel = SttModel.PARAKEET,
                ),
                onTogglePause = {},
                onStop = {},
            )
            }
        }
    }

    @Test
    fun recordingScreenPaused() {
        paparazzi.snapshot {
            NoiceTheme {
            RecordingScreen(
                state = CaptureState.Recording(
                    committedText = "Pausierte Aufnahme.",
                    elapsedMs = 12_000,
                    audioLevel = 0f,
                    audioQuality = AudioQuality.TOO_QUIET,
                    isPaused = true,
                    language = SpeechLanguage.GERMAN,
                    sttModel = SttModel.PARAKEET,
                ),
                onTogglePause = {},
                onStop = {},
            )
            }
        }
    }

    @Test
    fun entryCardTask() {
        paparazzi.snapshot {
            NoiceTheme {
            EntryCard(
                entry = EntryEntity(
                    id = "card-1",
                    title = "Milch und Hafermilch vergleichen",
                    transcript = "Task: Schaue dir an, ob Hafermilch im Kaffee besser schmeckt.",
                    rawTranscript = "Task: Schaue dir an, ob Hafermilch im Kaffee besser schmeckt.",
                    processingModel = "Parakeet live",
                    kind = EntryKind.TASK,
                    taskState = TaskState.OPEN,
                    language = SpeechLanguage.GERMAN,
                    audioPath = "",
                    durationMs = 8_000,
                    createdAt = 1_700_000_000_000,
                    updatedAt = 1_700_000_000_000,
                ),
                marks = emptyList(),
                onSetKind = { _, _ -> },
                onToggleDone = {},
                onDelete = {},
                onEdit = {},
                onExport = {},
            )
            }
        }
    }
}
