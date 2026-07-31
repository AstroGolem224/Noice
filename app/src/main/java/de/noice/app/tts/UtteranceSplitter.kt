package de.noice.app.tts

/**
 * Zerlegt lange Texte in TTS-verträgliche Utterances (P47). Reine Funktion
 * ohne Android-Abhängigkeiten, damit das Splitting als JVM-Test läuft.
 *
 * Reihenfolge der Bruchstellen: Satzende, dann Absatz/Leerzeichen, zuletzt
 * harter Schnitt. Kein Stück überschreitet `maxChars` (außer maxChars < 1,
 * dann wird ein hartes Stück der Länge 1 erzwungen, um Fortschritt zu
 * garantieren).
 */
object UtteranceSplitter {
    private val sentenceEnd = Regex("""(?<=[.!?…:;])\s+|\n+""")

    fun split(text: String, maxChars: Int): List<String> {
        val normalized = text.trim()
        return when {
            normalized.isEmpty() -> emptyList()
            normalized.length <= maxChars -> listOf(normalized)
            else -> splitLong(normalized, maxChars)
        }
    }

    private fun splitLong(normalized: String, maxChars: Int): List<String> {
        val sentences = normalized.split(sentenceEnd).filter(String::isNotBlank)
        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isNotEmpty()) {
                chunks.add(current.toString())
                current.clear()
            }
        }

        sentences.forEach { sentence ->
            if (sentence.length > maxChars) {
                flush()
                chunks.addAll(splitOversized(sentence, maxChars))
            } else if (current.length + sentence.length + 1 > maxChars && current.isNotEmpty()) {
                flush()
                current.append(sentence)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(sentence)
            }
        }
        flush()
        return chunks
    }

    /** Übergroße Einzelsätze werden am letzten Leerzeichen vor dem Limit geteilt. */
    private fun splitOversized(sentence: String, maxChars: Int): List<String> {
        val safeMax = maxChars.coerceAtLeast(1)
        val parts = mutableListOf<String>()
        var rest = sentence
        while (rest.length > safeMax) {
            val window = rest.take(safeMax)
            val cutAt = window.lastIndexOf(' ').takeIf { it > 0 } ?: safeMax
            parts.add(rest.take(cutAt).trim())
            rest = rest.drop(cutAt).trim()
        }
        if (rest.isNotEmpty()) parts.add(rest)
        return parts.filter(String::isNotEmpty)
    }
}
