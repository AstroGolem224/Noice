package de.noice.app.text

/**
 * Wort-Level-Diff (P33) für die Bearbeitungs-Historie: zerlegt beide
 * Texte in Wort- und Leerraum-Tokens und bestimmt per LCS die
 * gemeinsame Teilfolge. Das Ergebnis ist eine Segmentliste, deren
 * `Unchanged`+`Removed`-Texte exakt [TextDiff.diff]-`oldText` und deren
 * `Unchanged`+`Added`-Texte exakt `newText` ergeben.
 *
 * Rein algorithmisch, ohne Android-Abhängigkeiten – JVM-testbar.
 */
object TextDiff {

    /** Ein zusammenhängender Abschnitt des Diffs. */
    sealed interface Segment {
        val text: String

        /** In beiden Versionen identisch enthalten. */
        data class Unchanged(override val text: String) : Segment

        /** Nur in der neuen Version enthalten. */
        data class Added(override val text: String) : Segment

        /** Nur in der alten Version enthalten. */
        data class Removed(override val text: String) : Segment
    }

    // O(n·m)-Matrix: jenseits dieser Zellenzahl ist der Speicher-/Laufzeit-
    // aufwand für eine mobile Anzeige nicht mehr vertretbar. Dann Fallback
    // auf „alles entfernt, alles hinzugefügt" statt OOM zu riskieren.
    private const val MAX_MATRIX_CELLS = 4_000_000L

    private val TOKEN_PATTERN = Regex("""\s+|\S+""")

    fun diff(oldText: String, newText: String): List<Segment> {
        if (oldText == newText) {
            return if (oldText.isEmpty()) emptyList() else listOf(Segment.Unchanged(oldText))
        }
        val oldTokens = tokenize(oldText)
        val newTokens = tokenize(newText)
        return trivialSegments(oldText, newText, oldTokens, newTokens)
            ?: merge(backtrack(lcsLengths(oldTokens, newTokens), oldTokens, newTokens))
    }

    /** Fälle, die keine LCS-Matrix brauchen (oder für sie zu groß sind). */
    private fun trivialSegments(
        oldText: String,
        newText: String,
        oldTokens: List<String>,
        newTokens: List<String>,
    ): List<Segment>? = when {
        oldTokens.isEmpty() -> listOf(Segment.Added(newText))
        newTokens.isEmpty() -> listOf(Segment.Removed(oldText))
        oldTokens.size.toLong() * newTokens.size.toLong() > MAX_MATRIX_CELLS ->
            listOf(Segment.Removed(oldText), Segment.Added(newText))
        else -> null
    }

    private fun tokenize(text: String): List<String> =
        TOKEN_PATTERN.findAll(text).map { it.value }.toList()

    /** Klassische LCS-Längentabelle, Zeile `i` = Präfix von `old` der Länge `i`. */
    private fun lcsLengths(old: List<String>, new: List<String>): IntArray {
        val width = new.size + 1
        val table = IntArray((old.size + 1) * width)
        for (i in 1..old.size) {
            for (j in 1..new.size) {
                table[i * width + j] = if (old[i - 1] == new[j - 1]) {
                    table[(i - 1) * width + (j - 1)] + 1
                } else {
                    maxOf(table[(i - 1) * width + j], table[i * width + (j - 1)])
                }
            }
        }
        return table
    }

    /** Rückwärts durch die LCS-Tabelle; liefert Segmente in Text-Reihenfolge. */
    private fun backtrack(
        table: IntArray,
        old: List<String>,
        new: List<String>,
    ): List<Segment> {
        val width = new.size + 1
        val segments = ArrayDeque<Segment>()
        var i = old.size
        var j = new.size
        while (i > 0 && j > 0) {
            when {
                old[i - 1] == new[j - 1] -> {
                    segments.addFirst(Segment.Unchanged(old[i - 1]))
                    i--
                    j--
                }
                table[(i - 1) * width + j] >= table[i * width + (j - 1)] -> {
                    segments.addFirst(Segment.Removed(old[i - 1]))
                    i--
                }
                else -> {
                    segments.addFirst(Segment.Added(new[j - 1]))
                    j--
                }
            }
        }
        while (i > 0) {
            segments.addFirst(Segment.Removed(old[i - 1]))
            i--
        }
        while (j > 0) {
            segments.addFirst(Segment.Added(new[j - 1]))
            j--
        }
        return segments.toList()
    }

    /** Fasst benachbarte Segmente gleicher Art zu einem Segment zusammen. */
    private fun merge(segments: List<Segment>): List<Segment> {
        val merged = mutableListOf<Segment>()
        segments.forEach { segment ->
            val last = merged.lastOrNull()
            if (last != null && last::class == segment::class) {
                merged[merged.lastIndex] = combine(last, segment)
            } else {
                merged.add(segment)
            }
        }
        return merged
    }

    private fun combine(first: Segment, second: Segment): Segment = when (first) {
        is Segment.Unchanged -> Segment.Unchanged(first.text + second.text)
        is Segment.Added -> Segment.Added(first.text + second.text)
        is Segment.Removed -> Segment.Removed(first.text + second.text)
    }
}
