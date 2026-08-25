package de.noice.app.stt

import de.noice.app.data.SpeechLanguage

object TaskCommandParser {
    fun isTask(text: String, language: SpeechLanguage): Boolean {
        val normalized = text
            .trimStart()
            .lowercase()
            .replace(Regex("^[\\p{Punct}\\s]+"), "")
        return TaskPrefixes.forLanguage(language).any { prefix ->
            normalized == prefix ||
                normalized.startsWith("$prefix:") ||
                normalized.startsWith("$prefix,") ||
                normalized.startsWith("$prefix ")
        }
    }
}
