package de.noice.app.stt

import de.noice.app.data.SpeechLanguage

object TaskCommandParser {
    private val germanPrefixes = listOf(
        "aufgabe",
        "task",
        "todo",
        "to-do",
        "zu erledigen",
        "ich muss",
        "ich sollte",
        "nicht vergessen",
        "nächster schritt",
        "aktionspunkt",
        "action item",
    )
    private val englishPrefixes = listOf(
        "task",
        "todo",
        "to-do",
        "action item",
        "i need to",
        "i must",
        "i should",
        "remember to",
        "next step",
    )

    fun isTask(text: String, language: SpeechLanguage): Boolean {
        val normalized = text
            .trimStart()
            .lowercase()
            .replace(Regex("^[\\p{Punct}\\s]+"), "")
        val prefixes = when (language) {
            SpeechLanguage.GERMAN -> germanPrefixes
            SpeechLanguage.ENGLISH -> englishPrefixes
        }
        return prefixes.any { prefix ->
            normalized == prefix ||
                normalized.startsWith("$prefix:") ||
                normalized.startsWith("$prefix,") ||
                normalized.startsWith("$prefix ")
        }
    }
}
