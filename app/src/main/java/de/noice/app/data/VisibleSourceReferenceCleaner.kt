package de.noice.app.data

/**
 * Removes legacy, human-visible source labels from generated Markdown.
 *
 * The actual relation stays in DerivedTextEntity.sourceEntryIds and related
 * structured records. This migration changes presentation only.
 */
object VisibleSourceReferenceCleaner {
    private val aiSuggestionSources = Regex(
        """\s+_\(KI-Vorschlag;\s*Quellen:\s*[^)]*\)_""",
    )
    private val plainSources = Regex(
        """\s+_\((?:Quellen|Ausgangspunkt)(?::\s*[^)]*)?\)_""",
    )
    private val assumptionSources = Regex(
        """_\(Annahme:\s*[^)]*\)_""",
    )

    fun clean(content: String): String = content
        .replace(aiSuggestionSources, " _(KI-Vorschlag)_")
        .replace(plainSources, "")
        .replace(assumptionSources, "_(Annahme)_")
}
