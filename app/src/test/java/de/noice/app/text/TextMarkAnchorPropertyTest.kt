package de.noice.app.text

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Property-Tests (P41) mit seed-basiertem Generator: statt einzelner
 * Beispiele werden Invarianten über viele zufällige Eingaben geprüft.
 * Fehlschläge sind dank festem Seed reproduzierbar.
 */
class TextMarkAnchorPropertyTest {
    private val alphabet = ('a'..'z') + ('A'..'Z') + ('0'..'9') + listOf(' ', '.', ',', '\n', 'ä', 'ö', 'ü', 'ß')

    private fun randomText(random: Random, maxLength: Int = 200): String =
        (1..random.nextInt(1, maxLength))
            .map { alphabet[random.nextInt(alphabet.size)] }
            .joinToString("")

    @Test
    fun resolvedMarksAlwaysMatchTheirSelectedText() {
        val random = Random(20260731)
        repeat(500) {
            val text = randomText(random)
            if (text.isBlank()) return@repeat
            val start = random.nextInt(text.length)
            val end = random.nextInt(start + 1, text.length + 1)
            val anchor = TextMarkAnchors.create(text, start, end)

            // Zufällige Bearbeitung: Einfügen, Löschen oder Ersetzen.
            val edited = when (random.nextInt(3)) {
                0 -> {
                    val at = random.nextInt(text.length + 1)
                    text.take(at) + randomText(random, 20) + text.drop(at)
                }
                1 -> {
                    val from = random.nextInt(text.length)
                    val to = random.nextInt(from + 1, text.length + 1)
                    text.removeRange(from, to)
                }
                else -> {
                    val from = random.nextInt(text.length)
                    val to = random.nextInt(from + 1, text.length + 1)
                    text.replaceRange(from, to, randomText(random, 20))
                }
            }

            val resolved = TextMarkAnchors.resolve(edited, anchor)
            when (resolved.status) {
                ResolvedTextMark.Status.EXACT,
                ResolvedTextMark.Status.RELOCATED,
                -> {
                    assertTrue(resolved.startOffset >= 0)
                    assertTrue(resolved.endOffset > resolved.startOffset)
                    assertTrue(resolved.endOffset <= edited.length)
                    assertEquals(
                        anchor.selectedText,
                        edited.substring(resolved.startOffset, resolved.endOffset),
                    )
                }
                // Mehrdeutig/verwaist sind ehrliche Negativ-Ergebnisse –
                // sie dürfen nie geratene Offsets enthalten.
                ResolvedTextMark.Status.AMBIGUOUS,
                ResolvedTextMark.Status.ORPHANED,
                -> {
                    assertTrue(
                        resolved.startOffset < 0 ||
                            edited.substring(
                                resolved.startOffset,
                                resolved.endOffset.coerceAtMost(edited.length),
                            ) == anchor.selectedText,
                    )
                }
            }
        }
    }

    @Test
    fun createNeverProducesInvalidRanges() {
        val random = Random(42)
        repeat(500) {
            val text = randomText(random)
            if (text.isBlank()) return@repeat
            val start = random.nextInt(text.length)
            val end = random.nextInt(start + 1, text.length + 1)
            val anchor = TextMarkAnchors.create(text, start, end)
            assertTrue(anchor.startOffset in 0 until anchor.endOffset)
            assertTrue(anchor.endOffset <= text.length)
            assertEquals(
                anchor.selectedText,
                text.substring(anchor.startOffset, anchor.endOffset),
            )
            assertEquals(
                TextMarkAnchors.sha256(text),
                anchor.sourceHash,
            )
        }
    }
}
