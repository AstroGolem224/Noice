package de.noice.app.ui

import de.noice.app.data.EntryEntity

internal object CondenseSelection {
    const val MAX_ADDITIONAL_SOURCES = de.noice.app.Limits.MAX_CLEANUP_ADDITIONAL_SOURCES

    fun candidates(base: EntryEntity, entries: List<EntryEntity>): List<EntryEntity> =
        entries.asSequence()
            .filter {
                it.id != base.id &&
                    it.archivedAt == null &&
                    it.transcript.isNotBlank()
            }
            .sortedByDescending { it.updatedAt }
            .toList()

    fun filter(entries: List<EntryEntity>, query: String): List<EntryEntity> {
        val normalized = query.trim()
        if (normalized.isEmpty()) return entries
        return entries.filter {
            it.title.contains(normalized, ignoreCase = true) ||
                it.transcript.contains(normalized, ignoreCase = true) ||
                it.kind.name.contains(normalized, ignoreCase = true)
        }
    }

    fun toggle(selectedIds: Set<String>, id: String): Set<String> = when {
        id in selectedIds -> selectedIds - id
        selectedIds.size >= MAX_ADDITIONAL_SOURCES -> selectedIds
        else -> selectedIds + id
    }
}
