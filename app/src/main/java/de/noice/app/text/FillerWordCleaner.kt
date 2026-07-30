package de.noice.app.text

import de.noice.app.data.SpeechLanguage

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
    }

    private fun words(language: SpeechLanguage): List<String> = when (language) {
        SpeechLanguage.GERMAN -> listOf("ähm", "äh")
        SpeechLanguage.ENGLISH -> listOf("uh", "um")
    }
}
