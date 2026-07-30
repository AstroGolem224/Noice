package de.noice.app.ui

import de.noice.app.data.EntryEntity
import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class EntryDateSectionsTest {
    private val zone = ZoneId.of("Europe/Berlin")

    @Test
    fun groupsNewestDaysAndEntriesFirst() {
        val older = entry("older", at(2026, 7, 27, 18, 0))
        val morning = entry("morning", at(2026, 7, 28, 8, 0))
        val evening = entry("evening", at(2026, 7, 28, 20, 0))

        val sections = EntryDateSections.group(
            listOf(morning, older, evening),
            zone,
        )

        assertEquals(listOf("2026-07-28", "2026-07-27"), sections.map { it.key })
        assertEquals(listOf("evening", "morning"), sections.first().entries.map { it.id })
    }

    private fun entry(id: String, createdAt: Long) = EntryEntity(
        id = id,
        title = id,
        transcript = id,
        rawTranscript = id,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 0,
        createdAt = createdAt,
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
}
