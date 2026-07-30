package de.noice.app.ui

import de.noice.app.data.EntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class EntryDateSection(
    val key: String,
    val entries: List<EntryEntity>,
)

object EntryDateSections {
    fun group(
        entries: List<EntryEntity>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<EntryDateSection> = entries
        .sortedByDescending(EntryEntity::createdAt)
        .groupBy { key(it.createdAt, zoneId) }
        .map { (key, datedEntries) -> EntryDateSection(key, datedEntries) }

    fun key(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate().toString()

    fun todayKey(zoneId: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.now(zoneId).toString()
}
