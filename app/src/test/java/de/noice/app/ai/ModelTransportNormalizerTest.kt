package de.noice.app.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelTransportNormalizerTest {
    @Test
    fun unwrapsOnlySingleOuterJsonFence() {
        assertEquals(
            """{"ok":true}""",
            ModelTransportNormalizer.unwrapJsonFence("```json\n{\"ok\":true}\n```"),
        )
        assertEquals(
            "before\n```json\n{}\n```",
            ModelTransportNormalizer.unwrapJsonFence("before\n```json\n{}\n```"),
        )
    }

    @Test
    fun preservesPlainJson() {
        assertEquals(
            """{"ok":true}""",
            ModelTransportNormalizer.unwrapJsonFence("  {\"ok\":true}  "),
        )
    }
}
