package de.noice.app.audio

import kotlin.math.sqrt

enum class AudioQuality(val label: String) {
    TOO_QUIET("Zu leise"),
    GOOD("Gut"),
    CLIPPING("Übersteuert"),
}

data class AudioLevel(
    val relativeRms: Float,
    val clippingRatio: Float,
    val quality: AudioQuality,
)

object AudioLevelAnalyzer {
    // Absolutwert, ab dem ein Sample als übersteuert gilt (~99 % von 32767).
    private const val CLIPPING_SAMPLE_THRESHOLD = 32_440

    // Anteil übersteuerter Samples, ab dem die Aufnahme als „Übersteuert“ gilt.
    private const val CLIPPING_RATIO_THRESHOLD = 0.01f

    // RMS-Schwelle (normalisiert auf 0..1), darunter gilt die Aufnahme als „Zu leise“.
    private const val QUIET_RMS_THRESHOLD = 0.018f

    fun analyze(buffer: ByteArray, length: Int): AudioLevel {
        var squares = 0.0
        var clipped = 0
        var count = 0
        Pcm16.forEachSample(buffer, length) { sample ->
            val normalized = sample / 32768.0
            squares += normalized * normalized
            if (kotlin.math.abs(sample.toInt()) >= CLIPPING_SAMPLE_THRESHOLD) clipped += 1
            count += 1
        }
        val rms = if (count == 0) 0f else sqrt(squares / count).toFloat().coerceIn(0f, 1f)
        val clipping = if (count == 0) 0f else clipped.toFloat() / count
        val quality = when {
            clipping >= CLIPPING_RATIO_THRESHOLD -> AudioQuality.CLIPPING
            rms < QUIET_RMS_THRESHOLD -> AudioQuality.TOO_QUIET
            else -> AudioQuality.GOOD
        }
        return AudioLevel(rms, clipping, quality)
    }
}
