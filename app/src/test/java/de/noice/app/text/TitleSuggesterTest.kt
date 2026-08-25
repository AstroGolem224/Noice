package de.noice.app.text

import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TitleSuggesterTest {
    @Test
    fun createsGermanTitleWithoutDateOrTaskPrefix() {
        val title = TitleSuggester.suggest(
            "Erstelle eine Aufgabe: Fahrradreifen morgen aufpumpen. Danach einkaufen.",
            SpeechLanguage.GERMAN,
        )

        assertEquals("Fahrradreifen morgen aufpumpen", title)
        assertTrue(title.length <= 48)
    }

    @Test
    fun supportsEnglishAndSkipsLeadingFillers() {
        assertEquals(
            "Buy oat milk",
            TitleSuggester.suggest("Um, buy oat milk!", SpeechLanguage.ENGLISH),
        )
    }

    @Test
    fun migratesOnlyExactLegacyGeneratedTitle() {
        val createdAt = LocalDateTime.of(2026, 7, 28, 16, 30)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        assertEquals(
            "Schöne neue Idee für Noice",
            TitleSuggester.migrateLegacyAutoTitle(
                "2026-07-28 16:30 Schöne neue",
                "Schöne neue Idee für Noice.",
                SpeechLanguage.GERMAN,
                createdAt,
            ),
        )
        assertNull(
            TitleSuggester.migrateLegacyAutoTitle(
                "2026-07-28 16:30 Mein eigener Titel",
                "Schöne neue Idee für Noice.",
                SpeechLanguage.GERMAN,
                createdAt,
            ),
        )
        assertNull(
            TitleSuggester.migrateLegacyAutoTitle(
                "2026-07-28 16:30 Schöne neue",
                "Schöne neue Idee für Noice.",
                SpeechLanguage.GERMAN,
                createdAt + 86_400_000,
            ),
        )
        assertEquals(
            "Schöne neue Idee für Noice",
            TitleSuggester.migrateLegacyAutoTitle(
                "2026-07-28 16:29 Schöne neue",
                "Schöne neue Idee für Noice.",
                SpeechLanguage.GERMAN,
                createdAt,
            ),
        )
    }

    @Test
    fun emptyCaptureUsesNeutralTitleWithoutDate() {
        assertEquals(
            "Neue Aufnahme",
            TitleSuggester.suggest("", SpeechLanguage.GERMAN),
        )
    }

    @Test
    fun stripsParserPrefixesViaSharedList() {
        // Bisher nur im TaskCommandParser bekannte Präfixe werden gestutzt.
        assertEquals(
            "Milch kaufen",
            TitleSuggester.suggest("todo milch kaufen", SpeechLanguage.GERMAN),
        )
        assertEquals(
            "Buy milk",
            TitleSuggester.suggest("Remember to buy milk", SpeechLanguage.ENGLISH),
        )
    }
}
