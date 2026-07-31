package de.noice.app.ai

import de.noice.app.AppError
import de.noice.app.AppErrorException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class CloudAiClientTest {
    @Test
    fun `bounded reader accepts answers up to the limit`() {
        val body = "x".repeat(SMALL_LIMIT)

        assertEquals(
            body,
            readBoundedResponse(ByteArrayInputStream(body.toByteArray()), SMALL_LIMIT),
        )
        assertEquals("", readBoundedResponse(null, SMALL_LIMIT))
    }

    @Test
    fun `bounded reader rejects answers beyond the limit`() {
        val body = ByteArray(SMALL_LIMIT + 1)

        val error = assertThrows(AppErrorException::class.java) {
            readBoundedResponse(ByteArrayInputStream(body), SMALL_LIMIT)
        }

        assertEquals(AppError.NetworkFailure(null), error.error)
        assertTrue(error.message.orEmpty().contains("Limit"))
    }

    @Test
    fun `http error maps to typed network failure with provider detail`() {
        FakeCloudServer(
            status = HTTP_ERROR,
            body = """{"error":{"message":"Ungültiger Schlüssel"}}""".toByteArray(),
        ).use { server ->
            val error = assertThrows(AppErrorException::class.java) {
                runBlocking { client(server.url).chat() }
            }

            assertEquals(AppError.NetworkFailure(HTTP_ERROR), error.error)
            assertEquals(
                "OpenAI antwortet mit HTTP $HTTP_ERROR: Ungültiger Schlüssel",
                error.message,
            )
        }
    }

    @Test
    fun `oversized response is rejected before parsing`() {
        FakeCloudServer(
            status = HTTP_OK,
            body = ByteArray(OVERSIZE_BYTES) { 'a'.code.toByte() },
        ).use { server ->
            val error = assertThrows(AppErrorException::class.java) {
                runBlocking { client(server.url).chat() }
            }

            assertEquals(AppError.NetworkFailure(null), error.error)
            assertTrue(error.message.orEmpty().contains("1 MB"))
        }
    }

    @Test
    fun `successful response is parsed`() {
        FakeCloudServer(
            status = HTTP_OK,
            body = """{"output":[{"type":"message","content":[{"type":"output_text","text":"Hallo"}]}]}"""
                .toByteArray(),
        ).use { server ->
            assertEquals("Hallo", runBlocking { client(server.url).chat() })
        }
    }

    @Test
    fun `cancelling the coroutine aborts the blocked request`() {
        FakeCloudServer(status = HTTP_OK, body = ByteArray(0), hang = true).use { server ->
            runBlocking {
                val job = launch { client(server.url).chat() }
                delay(CANCEL_DELAY_MS)
                val startedAt = System.currentTimeMillis()
                job.cancelAndJoin()

                assertTrue(job.isCancelled)
                assertTrue(System.currentTimeMillis() - startedAt < ABORT_BUDGET_MS)
            }
        }
    }

    private fun client(url: String) = CloudAiClient { url }

    private suspend fun CloudAiClient.chat(): String = answer(
        provider = CloudAiProvider.OPENAI,
        model = "test-model",
        apiKey = "test-key",
        system = "system",
        history = emptyList(),
        question = "frage",
    )

    /** Minimal one-shot HTTP server on java.net (no com.sun.net.httpserver on Android tests). */
    private class FakeCloudServer(
        private val status: Int,
        private val body: ByteArray,
        private val hang: Boolean = false,
    ) : Closeable {
        private val release = CountDownLatch(1)
        private val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val url = "http://127.0.0.1:${serverSocket.localPort}/v1"

        private val worker = thread {
            runCatching {
                serverSocket.accept().use { connection ->
                    readRequest(connection.getInputStream())
                    release.await(HANG_SECONDS, TimeUnit.SECONDS)
                    if (!hang) {
                        val head = "HTTP/1.1 $status X\r\n" +
                            "Content-Length: ${body.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        connection.getOutputStream().run {
                            write(head.toByteArray(Charsets.US_ASCII))
                            write(body)
                            flush()
                        }
                    }
                }
            }
        }

        override fun close() {
            release.countDown()
            serverSocket.close()
            worker.join(WORKER_JOIN_MS)
        }

        private fun readRequest(input: InputStream) {
            val head = StringBuilder()
            while (!head.endsWith("\r\n\r\n")) {
                val byte = input.read()
                if (byte < 0) return
                head.append(byte.toChar())
            }
            val contentLength = head.lines()
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.toIntOrNull()
                ?: 0
            var remaining = contentLength
            val buffer = ByteArray(BUFFER_SIZE)
            while (remaining > 0) {
                val count = input.read(buffer, 0, minOf(remaining, buffer.size))
                if (count < 0) return
                remaining -= count
            }
        }
    }

    private companion object {
        const val SMALL_LIMIT = 64
        const val HTTP_OK = 200
        const val HTTP_ERROR = 500
        const val OVERSIZE_BYTES = 1024 * 1024 + 1
        const val BUFFER_SIZE = 8192
        const val HANG_SECONDS = 30L
        const val CANCEL_DELAY_MS = 300L
        const val ABORT_BUDGET_MS = 10_000L
        const val WORKER_JOIN_MS = 5_000L
    }
}
