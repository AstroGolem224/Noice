package de.noice.app.text

import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class FillerWordCleanerTest {
    @Test
    fun removesOnlyConservativeGermanFillers() {
        assertEquals(
            "Also das ist, glaube ich, gut.",
            FillerWordCleaner.clean(
                "Also das ist, ähm, glaube ich, äh, gut.",
                SpeechLanguage.GERMAN,
            ),
        )
    }

    @Test
    fun preservesWordsContainingFillerSyllables() {
        assertEquals(
            "Die Rahmengeschichte handelt vom Ruhm.",
            FillerWordCleaner.clean(
                "Die Rahmengeschichte handelt vom Ruhm.",
                SpeechLanguage.GERMAN,
            ),
        )
    }

    @Test
    fun removesEnglishFillersButNotAmbiguousWords() {
        assertEquals(
            "I like this, so keep it.",
            FillerWordCleaner.clean(
                "Uh, I like this, um, so keep it.",
                SpeechLanguage.ENGLISH,
            ),
        )
    }

    @Test
    fun capitalizesLineStartAfterFillerRemoval() {
        assertEquals(
            "Das ist gut.",
            FillerWordCleaner.clean("Ähm, das ist gut.", SpeechLanguage.GERMAN),
        )
    }

    @Test
    fun keepsMidSentenceCasingUnchanged() {
        assertEquals(
            "Das ist wirklich gut, aber der Rest bleibt klein.",
            FillerWordCleaner.clean(
                "Das ist ähm wirklich gut, aber der Rest bleibt klein.",
                SpeechLanguage.GERMAN,
            ),
        )
    }
}
