package de.noice.app.text

import de.noice.app.text.TextDiff.Segment
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextDiffTest {

    @Test
    fun identicalTextsYieldSingleUnchangedSegment() {
        assertEquals(
            listOf(Segment.Unchanged("Hallo Welt")),
            TextDiff.diff("Hallo Welt", "Hallo Welt"),
        )
    }

    @Test
    fun emptyTextsYieldNoSegments() {
        assertEquals(emptyList(), TextDiff.diff("", ""))
    }

    @Test
    fun emptyOldTextYieldsSingleAddedSegment() {
        assertEquals(
            listOf(Segment.Added("Neuer Text")),
            TextDiff.diff("", "Neuer Text"),
        )
    }

    @Test
    fun emptyNewTextYieldsSingleRemovedSegment() {
        assertEquals(
            listOf(Segment.Removed("Alter Text")),
            TextDiff.diff("Alter Text", ""),
        )
    }

    @Test
    fun wordInsertionIsMarkedAsAdded() {
        assertEquals(
            listOf(
                Segment.Unchanged("Hallo"),
                Segment.Added(" weite"),
                Segment.Unchanged(" Welt"),
            ),
            TextDiff.diff("Hallo Welt", "Hallo weite Welt"),
        )
    }

    @Test
    fun wordRemovalIsMarkedAsRemoved() {
        assertEquals(
            listOf(
                Segment.Unchanged("Hallo"),
                Segment.Removed(" weite"),
                Segment.Unchanged(" Welt"),
            ),
            TextDiff.diff("Hallo weite Welt", "Hallo Welt"),
        )
    }

    @Test
    fun replacedWordYieldsAddedThenRemoved() {
        val segments = TextDiff.diff("Der Hund schläft", "Der Kater schläft")
        assertEquals(
            listOf(
                Segment.Unchanged("Der "),
                Segment.Added("Kater"),
                Segment.Removed("Hund"),
                Segment.Unchanged(" schläft"),
            ),
            segments,
        )
    }

    @Test
    fun completelyDifferentWordsKeepSharedWhitespaceUnchanged() {
        assertEquals(
            listOf(
                Segment.Added("gamma"),
                Segment.Removed("alpha"),
                Segment.Unchanged(" "),
                Segment.Added("delta"),
                Segment.Removed("beta"),
            ),
            TextDiff.diff("alpha beta", "gamma delta"),
        )
    }

    /**
     * Property-Test (Seed fixiert, Fehlschläge reproduzierbar): Aus den
     * Segmenten lassen sich beide Eingabetexte exakt rekonstruieren.
     */
    @Test
    fun segmentsAlwaysReconstructBothInputs() {
        val random = Random(20260731)
        val vocabulary = listOf("der", "die", "Notiz", "Hund", "läuft", "schnell", "und", "ähnlich")
        repeat(300) {
            val oldText = randomSentence(random, vocabulary)
            val newText = mutate(random, oldText, vocabulary)

            val segments = TextDiff.diff(oldText, newText)

            val reconstructedOld = segments
                .filter { it !is Segment.Added }
                .joinToString("") { it.text }
            val reconstructedNew = segments
                .filter { it !is Segment.Removed }
                .joinToString("") { it.text }
            assertEquals(oldText, reconstructedOld, "Alter Text nicht rekonstruierbar")
            assertEquals(newText, reconstructedNew, "Neuer Text nicht rekonstruierbar")
            // Keine leeren Segmente und keine unverbundenen Gleichartigen.
            assertTrue(segments.none { it.text.isEmpty() })
            assertTrue(
                segments.zipWithNext().none { (first, second) ->
                    first::class == second::class
                },
            )
        }
    }

    private fun randomSentence(random: Random, vocabulary: List<String>): String =
        (1..random.nextInt(1, 12)).joinToString(" ") { vocabulary[random.nextInt(vocabulary.size)] }

    private fun mutate(random: Random, text: String, vocabulary: List<String>): String {
        val words = text.split(" ").toMutableList()
        repeat(random.nextInt(1, 4)) {
            when {
                words.isEmpty() || random.nextInt(3) == 0 ->
                    words.add(random.nextInt(words.size + 1), vocabulary[random.nextInt(vocabulary.size)])
                random.nextInt(2) == 0 -> words.removeAt(random.nextInt(words.size))
                else -> words[random.nextInt(words.size)] = vocabulary[random.nextInt(vocabulary.size)]
            }
        }
        return words.joinToString(" ")
    }
}
