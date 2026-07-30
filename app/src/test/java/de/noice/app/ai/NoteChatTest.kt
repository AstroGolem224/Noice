package de.noice.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteChatTest {
    @Test
    fun `local prompt keeps note and conversation roles explicit`() {
        val prompt = NoteChatPrompt.local(
            noteTitle = "Einkauf",
            noteText = "Kartoffeln und Karotten",
            history = listOf(
                NoteChatTurn("user", "Was fehlt?"),
                NoteChatTurn("assistant", "Die Notiz nennt kein Rezept."),
            ),
            question = "Brauche ich Zwiebeln?",
            language = ContentLanguage.GERMAN,
        )

        assertTrue(prompt.contains("NOTE_TEXT:\nKartoffeln und Karotten"))
        assertTrue(prompt.contains("USER: Was fehlt?"))
        assertTrue(prompt.contains("You may use general knowledge"))
        assertTrue(prompt.contains("Do not respond only that"))
        assertTrue(prompt.contains("at most 120 words"))
        assertTrue(prompt.endsWith("USER: Brauche ich Zwiebeln?\nASSISTANT:"))
    }

    @Test
    fun `cloud requests use provider specific endpoint and never contain key`() {
        val request = CloudAiProtocol.request(
            provider = CloudAiProvider.ANTHROPIC,
            model = "claude-test",
            system = "system",
            history = emptyList(),
            question = "frage",
        )

        assertEquals("https://api.anthropic.com/v1/messages", request.endpoint)
        assertTrue(request.body.contains("\"model\":\"claude-test\""))
        assertFalse(request.body.contains("secret-key"))
        assertEquals("secret-key", request.headers("secret-key").getValue("x-api-key"))
    }

    @Test
    fun `responses from every cloud protocol are parsed`() {
        val openAi = """
            {"output":[{"type":"message","content":[{"type":"output_text","text":"OpenAI"}]}]}
        """.trimIndent()
        val anthropic = """{"content":[{"type":"text","text":"Claude"}]}"""
        val compatible = """{"choices":[{"message":{"role":"assistant","content":"Chat"}}]}"""

        assertEquals("OpenAI", CloudAiProtocol.parseResponse(CloudAiProvider.OPENAI, openAi))
        assertEquals(
            "Claude",
            CloudAiProtocol.parseResponse(CloudAiProvider.ANTHROPIC, anthropic),
        )
        assertEquals(
            "Chat",
            CloudAiProtocol.parseResponse(CloudAiProvider.NVIDIA, compatible),
        )
        assertEquals(
            "Chat",
            CloudAiProtocol.parseResponse(CloudAiProvider.OPENROUTER, compatible),
        )
    }

    @Test
    fun `provider error extracts bounded message`() {
        assertEquals(
            "Ungültiger Schlüssel",
            CloudAiProtocol.errorMessage(
                """{"error":{"message":"Ungültiger Schlüssel","type":"authentication"}}""",
            ),
        )
    }
}
