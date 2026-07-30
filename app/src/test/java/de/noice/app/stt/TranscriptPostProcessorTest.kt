package de.noice.app.stt

import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptPostProcessorTest {
    private val german = TranscriptPostProcessor(SpeechLanguage.GERMAN)
    private val english = TranscriptPostProcessor(SpeechLanguage.ENGLISH)

    @Test
    fun turnsPauseDelimitedGermanSegmentsIntoSentences() {
        val output = german.committed(
            listOf(
                "dies ist eine test aufnahme",
                "sie soll zeigen ob das s t t funktioniert",
            ),
        )

        assertEquals(
            "Dies ist eine test aufnahme. Sie soll zeigen ob das STT funktioniert.",
            output,
        )
    }

    @Test
    fun convertsSpokenGermanPunctuation() {
        assertEquals(
            "Das funktioniert, glaube ich. Wirklich?",
            german.sentence(
                "das funktioniert satzzeichen komma glaube ich " +
                    "satzzeichen punkt wirklich satzzeichen fragezeichen",
            ),
        )
    }

    @Test
    fun preservesPunktAsAnOrdinaryWord() {
        assertEquals(
            "Ein punkt ist weiterhin ein punkt.",
            german.sentence("ein punkt ist weiterhin ein punkt"),
        )
    }

    @Test
    fun convertsEnglishPunctuationAndAcronyms() {
        assertEquals(
            "The STT works, apparently.",
            english.sentence("the S T T works punctuation comma apparently"),
        )
    }

    @Test
    fun partialTextIsCapitalizedButHasNoInventedFullStop() {
        assertEquals("Ich spreche noch", german.partial("ich spreche noch"))
    }
}
