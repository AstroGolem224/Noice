package de.noice.app.stt

import de.noice.app.data.SpeechLanguage

/**
 * Conservative, fully local formatting for recognizer output.
 *
 * Legacy formatter retained for old raw transcripts and regression tests.
 * Current Parakeet recognition supplies its own punctuation.
 */
class TranscriptPostProcessor(private val language: SpeechLanguage) {
    fun partial(raw: String): String = capitalizeSentences(
        normalizeAcronyms(normalizeWhitespace(raw)),
    )

    fun committed(segments: List<String>): String = segments
        .map(::sentence)
        .filter(String::isNotBlank)
        .joinToString(" ")

    fun sentence(raw: String): String {
        var text = normalizeWhitespace(raw)
        if (text.isBlank()) return ""

        text = replaceExplicitPunctuationCommands(text)
        text = normalizeAcronyms(text)
        text = normalizePunctuationSpacing(text)
        text = capitalizeSentences(text)

        if (text.lastOrNull() !in TERMINAL_PUNCTUATION) text += "."
        return text
    }

    private fun replaceExplicitPunctuationCommands(input: String): String {
        var text = input
        punctuationWords(language).forEach { (spoken, symbol) ->
            text = Regex(
                pattern = """(?i)(?<![\p{L}\p{N}])${Regex.escape(spoken)}(?![\p{L}\p{N}])""",
            ).replace(text, symbol)
        }
        return text
    }

    private fun normalizeAcronyms(input: String): String =
        SPELLED_ACRONYM.replace(input) { match ->
            match.value.filter(Char::isLetter).uppercase()
        }

    private fun capitalizeSentences(input: String): String {
        val characters = input.toCharArray()
        var capitalizeNext = true
        characters.indices.forEach { index ->
            val current = characters[index]
            if (capitalizeNext && current.isLetter()) {
                characters[index] = current.uppercaseChar()
                capitalizeNext = false
            }
            if (current in TERMINAL_PUNCTUATION) capitalizeNext = true
        }
        return characters.concatToString()
    }

    private fun normalizePunctuationSpacing(input: String): String = input
        .replace(Regex("""\s+([,.!?;:])"""), "$1")
        .replace(Regex("""([,.!?;:])(?=\p{L})"""), "$1 ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun normalizeWhitespace(input: String): String =
        input.trim().replace(Regex("""\s+"""), " ")

    private companion object {
        val TERMINAL_PUNCTUATION = setOf('.', '?', '!')
        val SPELLED_ACRONYM = Regex(
            """(?<![\p{L}\p{N}])(?:[a-zA-Z]\s+){1,7}[a-zA-Z](?![\p{L}\p{N}])""",
        )

        fun punctuationWords(language: SpeechLanguage): List<Pair<String, String>> =
            when (language) {
                SpeechLanguage.GERMAN -> listOf(
                    "satzzeichen ausrufezeichen" to "!",
                    "satzzeichen fragezeichen" to "?",
                    "satzzeichen doppelpunkt" to ":",
                    "satzzeichen semikolon" to ";",
                    "satzzeichen komma" to ",",
                    "satzzeichen punkt" to ".",
                )
                SpeechLanguage.ENGLISH -> listOf(
                    "punctuation exclamation mark" to "!",
                    "punctuation question mark" to "?",
                    "punctuation full stop" to ".",
                    "punctuation semicolon" to ";",
                    "punctuation comma" to ",",
                    "punctuation colon" to ":",
                    "punctuation period" to ".",
                )
            }
    }
}
