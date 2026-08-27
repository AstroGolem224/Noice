@file:Suppress("ReturnCount")

package de.noice.app.search

import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState
import java.text.Normalizer

/** Local-only facets. Keeping this separate from semantic ranking makes a facet
 * change deterministic and avoids another model invocation. */
data class SearchFacets(
    val kinds: Set<EntryKind> = emptySet(),
    val languages: Set<SpeechLanguage> = emptySet(),
    val taskStates: Set<TaskState> = emptySet(),
    val tags: Set<String> = emptySet(),
    val favoritesOnly: Boolean = false,
    val includeArchived: Boolean = false,
) {
    fun matches(entry: EntryEntity, entryTags: Set<String>): Boolean =
        (kinds.isEmpty() || entry.kind in kinds) &&
            (languages.isEmpty() || entry.language in languages) &&
            (taskStates.isEmpty() || entry.taskState in taskStates) &&
            (!favoritesOnly || entry.pinnedAt != null) &&
            (includeArchived || entry.archivedAt == null) &&
            (tags.isEmpty() || tags.all(entryTags::contains))
}

/** Range is expressed in UTF-16 offsets, exactly what Compose's AnnotatedString uses.
 * Searching by code points prevents a surrogate half from ever becoming a match. */
object SearchHighlight {
    fun ranges(source: String, query: String): List<IntRange> {
        val needle = fold(query)
        if (needle.isBlank()) return emptyList()
        val sourcePoints = source.codePoints().toArray()
        val folded = StringBuilder()
        val starts = mutableListOf<Int>()
        val ends = mutableListOf<Int>()
        var offset = 0
        sourcePoints.forEach { point ->
            val part = foldCodePoint(point)
            part.forEach {
                folded.append(it)
                starts += offset
                ends += offset + Character.charCount(point)
            }
            offset += Character.charCount(point)
        }
        if (folded.isEmpty()) return emptyList()
        return buildList {
            var start = folded.indexOf(needle)
            while (start >= 0) {
                val end = start + needle.length - 1
                add(starts[start] until ends[end])
                start = folded.indexOf(needle, start + needle.length)
            }
        }
    }

    private fun fold(value: String) = SearchText.normalize(value)
    private fun foldCodePoint(point: Int): String = fold(String(Character.toChars(point)))
}
