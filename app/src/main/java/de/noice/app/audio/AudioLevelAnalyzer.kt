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
    fun analyze(buffer: ByteArray, length: Int): AudioLevel {
        var squares = 0.0
        var clipped = 0
        var count = 0
        var index = 0
        while (index + 1 < length) {
            val sample = ((buffer[index].toInt() and 0xff) or
                (buffer[index + 1].toInt() shl 8)).toShort().toInt()
            val normalized = sample / 32768.0
            squares += normalized * normalized
            if (kotlin.math.abs(sample) >= 32_440) clipped += 1
            count += 1
            index += 2
        }
        val rms = if (count == 0) 0f else sqrt(squares / count).toFloat().coerceIn(0f, 1f)
        val clipping = if (count == 0) 0f else clipped.toFloat() / count
        val quality = when {
            clipping >= 0.01f -> AudioQuality.CLIPPING
            rms < 0.018f -> AudioQuality.TOO_QUIET
            else -> AudioQuality.GOOD
        }
        return AudioLevel(rms, clipping, quality)
    }
}
