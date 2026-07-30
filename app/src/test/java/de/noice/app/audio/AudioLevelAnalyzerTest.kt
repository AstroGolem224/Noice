package de.noice.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLevelAnalyzerTest {
    @Test
    fun detectsQuietSignal() {
        val level = AudioLevelAnalyzer.analyze(pcm16(100, -100, 80, -80), 8)
        assertEquals(AudioQuality.TOO_QUIET, level.quality)
    }

    @Test
    fun detectsHealthySignal() {
        val level = AudioLevelAnalyzer.analyze(pcm16(5_000, -5_000, 7_000, -7_000), 8)
        assertEquals(AudioQuality.GOOD, level.quality)
        assertTrue(level.relativeRms > 0.1f)
    }

    @Test
    fun detectsClipping() {
        val level = AudioLevelAnalyzer.analyze(
            pcm16(32_767, -32_768, 32_767, -32_768),
            8,
        )
        assertEquals(AudioQuality.CLIPPING, level.quality)
        assertEquals(1f, level.clippingRatio, 0.001f)
    }

    private fun pcm16(vararg samples: Int): ByteArray = ByteArray(samples.size * 2).also { bytes ->
        samples.forEachIndexed { index, sample ->
            bytes[index * 2] = (sample and 0xff).toByte()
            bytes[index * 2 + 1] = (sample shr 8).toByte()
        }
    }
}
