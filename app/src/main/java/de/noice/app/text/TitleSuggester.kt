package de.noice.app.text

import de.noice.app.data.SpeechLanguage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Small, deterministic title generator. It deliberately never mutates the
 * transcript and never includes capture time; the date is already represented
 * by the surrounding date section.
 */
object TitleSuggester {
    private const val MAX_LENGTH = 48
    private val leadingPunctuation = Regex("""^[\s\p{P}]+""")
    private val trailingPunctuation = Regex("""[\s\p{P}]+$""")
    private val whitespace = Regex("""\s+""")
    private val legacyPrefix = Regex("""^(\d{4}-\d{2}-\d{2} \d{2}:\d{2})(?:\s+(.*))?$""")

    fun suggest(text: String, language: SpeechLanguage): String {
        val firstSentence = text
            .trim()
            .split(Regex("""(?<=[.!?])\s+|\n+"""), limit = 2)
            .firstOrNull()
            .orEmpty()
        val withoutTaskPrefix = removeTaskPrefix(firstSentence, language)
        val usefulWords = withoutTaskPrefix
            .replace(leadingPunctuation, "")
            .replace(trailingPunctuation, "")
            .split(whitespace)
            .filter(String::isNotBlank)
            .dropWhile { token ->
                token.trim { !it.isLetterOrDigit() }.lowercase() in fillers(language)
            }
            .joinToString(" ")
            .trimStart(' ', ',', ';', ':', '-', '.')
            .ifBlank { firstSentence.trim().trimEnd('.', '!', '?') }

        if (usefulWords.isBlank()) {
            return if (language == SpeechLanguage.GERMAN) "Neue Aufnahme" else "New recording"
        }
        val capitalized = usefulWords.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase() else it.toString()
        }
        if (capitalized.length <= MAX_LENGTH) return capitalized
        return capitalized.take(MAX_LENGTH + 1)
            .substringBeforeLast(' ', capitalized.take(MAX_LENGTH))
            .trimEnd(',', ';', ':', '-', ' ')
            .ifBlank { capitalized.take(MAX_LENGTH) }
    }

    /**
     * Removes the legacy date only if the remaining title exactly matches the
     * old generator's first-two-word suffix. Anything a user could plausibly
     * have named manually is left untouched.
     */
    fun migrateLegacyAutoTitle(
        title: String,
        transcript: String,
        language: SpeechLanguage,
        createdAt: Long? = null,
    ): String? {
        val match = legacyPrefix.matchEntire(title.trim()) ?: return null
        if (createdAt != null) {
            val legacyMinute = runCatching {
                java.time.LocalDateTime.parse(match.groupValues[1], LEGACY_DATE_FORMAT)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull() ?: return null
            // Legacy titles were stamped when capture began, while createdAt
            // was written after the draft was saved. Keep the window narrow:
            // the matching generated suffix below remains the decisive guard.
            if (kotlin.math.abs(createdAt - legacyMinute) > 2 * 60_000L) return null
        }
        val suffix = match.groupValues.getOrNull(2).orEmpty().trim()
        if (suffix.isBlank()) {
            return if (transcript.isBlank()) suggest(transcript, language) else null
        }
        val oldSuffix = transcript.trim().split(whitespace).take(2).joinToString(" ")
        if (suffix != oldSuffix) return null
        return suggest(transcript, language)
    }

    private fun removeTaskPrefix(text: String, language: SpeechLanguage): String {
        val prefixes = when (language) {
            SpeechLanguage.GERMAN -> listOf(
                "erstelle eine aufgabe", "erstelle einen task", "neue aufgabe",
                "neuer task", "aufgabe", "task",
            )
            SpeechLanguage.ENGLISH -> listOf(
                "create a task", "add a task", "new task", "task",
            )
        }
        val normalized = text.trim()
        val prefix = prefixes.firstOrNull {
            normalized.startsWith(it, ignoreCase = true) &&
                normalized.drop(it.length).firstOrNull()?.let { char ->
                    char.isWhitespace() || char in charArrayOf(':', ',', '-', '.')
                } != false
        } ?: return normalized
        return normalized.drop(prefix.length).trimStart(' ', ':', ',', '-', '.')
    }

    private fun fillers(language: SpeechLanguage): Set<String> = when (language) {
        SpeechLanguage.GERMAN -> setOf("äh", "ähm")
        SpeechLanguage.ENGLISH -> setOf("uh", "um")
    }

    private val LEGACY_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
}
