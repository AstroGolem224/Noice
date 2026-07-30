package de.noice.app.speaker

import de.noice.app.stt.TranscriptUpdate
import kotlin.test.Test
import kotlin.test.assertEquals

class SpeakerDiarizationTest {
    @Test
    fun classifierKeepsSimilarEmbeddingsTogether() {
        val classifier = OnlineSpeakerClassifier(threshold = 0.8f)
        assertEquals(1, classifier.classify(floatArrayOf(1f, 0f, 0f)))
        assertEquals(1, classifier.classify(floatArrayOf(0.99f, 0.05f, 0f)))
        assertEquals(2, classifier.classify(floatArrayOf(0f, 1f, 0f)))
    }

    @Test
    fun transcriptAddsLabelsOnlyWhenSpeakerChanges() {
        val attributor = SpeakerTranscriptAttributor()
        assertEquals(
            "Sprecher 1: Hallo",
            attributor.apply(TranscriptUpdate("Hallo", ""), 1).committedText,
        )
        assertEquals(
            "Sprecher 1: Hallo zusammen",
            attributor.apply(TranscriptUpdate("Hallo zusammen", ""), 1).committedText,
        )
        assertEquals(
            "Sprecher 1: Hallo zusammen\nSprecher 2: Guten Tag",
            attributor.apply(
                TranscriptUpdate("Hallo zusammen Guten Tag", ""),
                2,
            ).committedText,
        )
    }
}
