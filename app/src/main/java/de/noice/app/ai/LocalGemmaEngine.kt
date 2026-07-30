package de.noice.app.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import java.io.File
import java.io.Closeable
import java.util.concurrent.Executors

class LocalGemmaGenerationTimeoutException :
    IllegalStateException(
        "Gemma hat innerhalb von 60 Sekunden nicht geantwortet. " +
            "Bitte versuche es erneut oder formuliere die Frage kürzer.",
    )

class LocalGemmaEngine(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val modelFile = File(
        appContext.filesDir,
        "models/gemma4/gemma-4-E2B-it.litertlm",
    )
    private val engineDispatcher = Executors
        .newSingleThreadExecutor { runnable ->
            Thread(runnable, "noice-gemma").apply { isDaemon = true }
        }
        .asCoroutineDispatcher()
    private val engineScope = CoroutineScope(SupervisorJob() + engineDispatcher)
    private var engine: Engine? = null
    private var unloadJob: Job? = null
    @Volatile
    private var closed = false

    val isInstalled: Boolean
        get() = modelFile.isFile && modelFile.length() >= MINIMUM_MODEL_BYTES

    suspend fun generate(
        systemInstruction: String,
        prompt: String,
        maxOutputTokens: Int = 256,
    ): String = generationMutex.withLock {
        check(!closed) { "Gemma runtime is already closed." }
        check(isInstalled) { "Gemma 4 E2B ist nicht installiert." }
        withContext(engineDispatcher) {
            unloadJob?.cancel()
            unloadJob = null
            val activeEngine = engine ?: createEngine().also { engine = it }
            var succeeded = false
            try {
                activeEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(systemInstruction),
                        samplerConfig = SamplerConfig(
                            topK = 1,
                            topP = 1.0,
                            temperature = 0.0,
                            seed = 42,
                        ),
                    ),
                ).use { conversation ->
                    val output = StringBuilder()
                    try {
                        withTimeout(MAX_GENERATION_MS) {
                            conversation.sendMessageAsync(
                                "$prompt\n\nAntworte mit höchstens $maxOutputTokens Tokens.",
                            ).collect { message ->
                                message.contents.contents
                                    .filterIsInstance<Content.Text>()
                                    .forEach { output.append(it.text) }
                            }
                        }
                    } catch (error: TimeoutCancellationException) {
                        conversation.cancelProcess()
                        throw LocalGemmaGenerationTimeoutException()
                    } catch (error: CancellationException) {
                        conversation.cancelProcess()
                        throw error
                    }
                    output.toString().trim().also { succeeded = true }
                }
            } catch (error: Throwable) {
                closeEngine()
                throw error
            } finally {
                if (succeeded) scheduleUnload()
            }
        }
    }

    private fun createEngine(): Engine = Engine(
        EngineConfig(
            modelPath = modelFile.absolutePath,
            backend = Backend.CPU(),
            // The distributed Gemma artifact uses a fixed KV-cache shape;
            // arbitrary smaller values fail model invocation.
            maxNumTokens = MAX_CONTEXT_TOKENS,
            cacheDir = appContext.cacheDir.absolutePath,
        ),
    ).also { it.initialize() }

    private fun scheduleUnload() {
        unloadJob?.cancel()
        unloadJob = engineScope.launch {
            delay(KEEP_WARM_MS)
            generationMutex.withLock {
                closeEngine()
                unloadJob = null
            }
        }
    }

    private fun closeEngine() {
        engine?.close()
        engine = null
    }

    override fun close() {
        if (closed) return
        closed = true
        unloadJob?.cancel()
        unloadJob = null
        engineScope.launch {
            generationMutex.withLock { closeEngine() }
            engineScope.cancel()
            engineDispatcher.close()
        }
    }

    private companion object {
        const val MINIMUM_MODEL_BYTES = 2_000_000_000L
        const val MAX_CONTEXT_TOKENS = 2_048
        const val MAX_GENERATION_MS = 60_000L
        const val KEEP_WARM_MS = 120_000L
        val generationMutex = Mutex()
    }
}
