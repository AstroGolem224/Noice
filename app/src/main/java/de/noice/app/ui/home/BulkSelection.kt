package de.noice.app.ui.home

import de.noice.app.data.EntryEntity

/** UI-independent guardrail: cleanup-managed entries can never be individually bulk-archived. */
object BulkSelection {
    fun toggle(selected: Set<String>, id: String): Set<String> = if (id in selected) selected - id else selected + id
    fun eligibleForArchive(entries: Collection<EntryEntity>, cleanupLockedIds: Set<String>): List<EntryEntity> =
        entries.filter { it.archivedAt == null && it.id !in cleanupLockedIds }
}
