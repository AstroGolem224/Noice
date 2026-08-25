package de.noice.app.ai

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Property-Test (P41): `StrictJson.encode`/`parse` müssen für beliebige
 * Zeichenketten – inklusive Steuerzeichen, Unicode und Escape-Kandidaten –
 * einen verlustfreien Roundtrip liefern.
 */
class StrictJsonRoundtripPropertyTest {
    @Test
    fun encodeDecodeRoundtripPreservesArbitraryStrings() {
        val random = Random(1337)
        repeat(500) {
            val value = buildString {
                repeat(random.nextInt(0, 80)) {
                    append(
                        when (random.nextInt(8)) {
                            0 -> Char(random.nextInt(0x20)) // Steuerzeichen
                            1 -> Char(random.nextInt(0x80, 0x2FFF))
                            2 -> listOf('\\', '"', '/', '\b', '', '', '', '').random(random)
                            else -> Char(random.nextInt(0x20, 0x7F))
                        },
                    )
                }
            }
            val encoded = StrictJson.encode(value)
            val decoded = (StrictJson.parse(encoded) as JsonValue.StringValue).value
            assertEquals(value, decoded)
        }
    }

    @Test
    fun encodeDecodeRoundtripPreservesSupplementaryCodePoints() {
        val value = "Emoji 😀 und 🎉 plus äöü"

        val decoded = (StrictJson.parse(StrictJson.encode(value)) as JsonValue.StringValue).value

        assertEquals(value, decoded)
    }

    @Test
    fun encodeDecodeRoundtripPreservesNestedStructures() {
        val random = Random(9001)
        repeat(200) {
            val value = linkedMapOf(
                "text" to "Zeichen \"quoted\" und \\escaped\\",
                "count" to random.nextInt(),
                "flag" to random.nextBoolean(),
                "list" to List(random.nextInt(5)) { "e$it" },
                "nested" to mapOf("empty" to "", "nothing" to null),
            )
            val decoded = StrictJson.parse(StrictJson.encode(value)) as JsonValue.Object
            assertEquals(
                "Zeichen \"quoted\" und \\escaped\\",
                (decoded.values.getValue("text") as JsonValue.StringValue).value,
            )
            assertEquals(value["count"].toString(), (decoded.values.getValue("count") as JsonValue.NumberValue).value)
            assertEquals(
                value["flag"],
                (decoded.values.getValue("flag") as JsonValue.BooleanValue).value,
            )
        }
    }
}
