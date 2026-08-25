package de.noice.app.text

import de.noice.app.data.SpeechLanguage
import java.util.Locale

object FillerWordCleaner {
    fun clean(text: String, language: SpeechLanguage): String {
        var result = text
        words(language).forEach { word ->
            result = Regex(
                """(?iu)(?<![\p{L}\p{N}])${Regex.escape(word)}(?![\p{L}\p{N}])""",
            ).replace(result, "")
        }
        return result
            .replace(Regex("""[ \t]+([,.;:!?])"""), "$1")
            .replace(Regex("""([,;:])(?:\s*[,;:])+"""), "$1")
            .replace(Regex("""^[,;:]+\s*"""), "")
            .replace(Regex("""[ \t]{2,}"""), " ")
            .replace(Regex("""(?m)^[ \t]+|[ \t]+$"""), "")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
            .capitalizeLineStarts(language)
    }

    /**
     * Nach dem Zusammenräumen beginnt jede Zeile groß, sofern sie mit einem
     * Buchstaben beginnt. Der Rest der Zeile bleibt unverändert.
     */
    private fun String.capitalizeLineStarts(language: SpeechLanguage): String {
        val locale = when (language) {
            SpeechLanguage.GERMAN -> Locale.GERMAN
            SpeechLanguage.ENGLISH -> Locale.ENGLISH
        }
        return split('\n').joinToString("\n") { line ->
            line.replaceFirstChar { first ->
                if (first.isLetter()) first.titlecase(locale) else first.toString()
            }
        }
    }

    private fun words(language: SpeechLanguage): List<String> = when (language) {
        SpeechLanguage.GERMAN -> listOf("ähm", "äh")
        SpeechLanguage.ENGLISH -> listOf("uh", "um")
    }
}
