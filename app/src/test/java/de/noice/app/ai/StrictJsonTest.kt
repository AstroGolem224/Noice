package de.noice.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class StrictJsonTest {
    @Test
    fun parsesEscapesNumbersBooleansAndNull() {
        val root = StrictJson.parse(
            """{"text":"a\n\u00e4","number":-12.5e2,"flag":true,"none":null}""",
        ).requireObject("root")

        assertEquals("a\nä", root.getValue("text").requireString("text"))
        assertEquals("-12.5e2", (root.getValue("number") as JsonValue.NumberValue).value)
        assertTrue(root.getValue("flag").requireBoolean("flag"))
        assertEquals(JsonValue.NullValue, root.getValue("none"))
    }

    @Test
    fun encoderRoundTripsSourcePayload() {
        val encoded = StrictJson.encode(
            listOf(mapOf("id" to "a", "text" to "quote \" slash \\ newline\n")),
        )
        val array = StrictJson.parse(encoded).requireArray("root")
        val item = array.single().requireObject("item")

        assertEquals("a", item.getValue("id").requireString("id"))
        assertEquals(
            "quote \" slash \\ newline\n",
            item.getValue("text").requireString("text"),
        )
    }

    @Test
    fun rejectsLeadingZeroBadEscapeAndUnterminatedInput() {
        listOf("""{"n":01}""", """{"x":"\q"}""", """{"x":[1,2}""").forEach { raw ->
            try {
                StrictJson.parse(raw)
                fail("Expected parser failure for $raw")
            } catch (_: ModelOutputException) {
                // expected
            }
        }
    }

    @Test
    fun acceptsSurrogatePairsInUnicodeEscapes() {
        val root = StrictJson.parse(
            """{"emoji":"😀🎉"}""",
        ).requireObject("root")

        assertEquals("😀🎉", root.getValue("emoji").requireString("emoji"))
    }

    @Test
    fun rejectsLoneAndMismatchedSurrogates() {
        listOf(
            """{"x":"\uD800"}""",
            """{"x":"\uDC00"}""",
            """{"x":"a\uD83D"}""",
            """{"x":"\uD83D\u0041"}""",
            """{"x":"\uD83D\n"}""",
        ).forEach { raw ->
            try {
                StrictJson.parse(raw)
                fail("Expected parser failure for $raw")
            } catch (_: ModelOutputException) {
                // expected
            }
        }
    }

    @Test
    fun rejectsExcessiveNestingAndOversizedOutput() {
        val nested = "[".repeat(34) + "0" + "]".repeat(34)
        val oversized = "\"" + "x".repeat(100_001) + "\""
        listOf(nested, oversized).forEach { raw ->
            try {
                StrictJson.parse(raw)
                fail("Expected parser failure")
            } catch (_: ModelOutputException) {
                // expected
            }
        }
    }
}
