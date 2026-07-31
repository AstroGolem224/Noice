package de.noice.app.ai

import de.noice.app.AppError
import de.noice.app.AppErrorException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorTest {
    @Test
    fun `every variant carries a german default message`() {
        val errors = listOf(
            AppError.ModelMissing,
            AppError.GenerationTimeout,
            AppError.LowMemory,
            AppError.NetworkFailure(null),
            AppError.NetworkFailure(503),
            AppError.EmptyAnswer,
            AppError.ValidationFailed("Detail"),
            AppError.BackupInvalid("Grund"),
        )

        errors.forEach { assertTrue(it.message.isNotBlank()) }
        assertEquals("Gemma 4 E2B ist nicht installiert.", AppError.ModelMissing.message)
        assertTrue(AppError.GenerationTimeout.message.contains("60 Sekunden"))
        assertTrue(AppError.LowMemory.message.contains("Arbeitsspeicher"))
        assertTrue(AppError.NetworkFailure(503).message.contains("503"))
        assertEquals("Detail", AppError.ValidationFailed("Detail").message)
    }

    @Test
    fun `exception defaults to the error message and stays typed`() {
        val error = AppErrorException(AppError.EmptyAnswer)

        assertEquals(AppError.EmptyAnswer, error.error)
        assertEquals("Das Modell hat keine Antwort erzeugt.", error.message)
    }

    @Test
    fun `exception accepts a provider specific message override`() {
        val error = AppErrorException(AppError.EmptyAnswer, "OpenAI hat keinen Text zurückgegeben.")

        assertEquals(AppError.EmptyAnswer, error.error)
        assertEquals("OpenAI hat keinen Text zurückgegeben.", error.message)
    }

    @Test
    fun `blank cloud answer maps to typed empty answer error`() {
        val blank = """{"choices":[{"message":{"role":"assistant","content":"  "}}]}"""

        val error = assertThrows(AppErrorException::class.java) {
            CloudAiProtocol.parseResponse(CloudAiProvider.NVIDIA, blank)
        }

        assertEquals(AppError.EmptyAnswer, error.error)
        assertEquals("NVIDIA Build hat keinen Text zurückgegeben.", error.message)
    }

    @Test
    fun `malformed cloud answer maps to typed network failure`() {
        val error = assertThrows(AppErrorException::class.java) {
            CloudAiProtocol.parseResponse(CloudAiProvider.ANTHROPIC, """{"unexpected":true}""")
        }

        assertEquals(AppError.NetworkFailure(null), error.error)
        assertEquals("Cloud-Antwort ohne 'content'.", error.message)
    }
}
