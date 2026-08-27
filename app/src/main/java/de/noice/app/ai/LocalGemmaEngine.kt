package de.noice.app.ai

import android.content.Context
import de.noice.app.AppError
import de.noice.app.AppErrorException
import de.noice.app.Limits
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
    @Volatile
    private var lowMemoryDetected = false

    val isInstalled: Boolean
        get() = modelFile.isFile && modelFile.length() >= Limits.GEMMA_MINIMUM_MODEL_BYTES

    suspend fun generate(
        systemInstruction: String,
        prompt: String,
        maxOutputTokens: Int = 256,
    ): String = generationMutex.withLock {
        requireAvailable()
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
                        withTimeout(Limits.GEMMA_MAX_GENERATION_MS) {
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
                        throw AppErrorException(AppError.GenerationTimeout)
                    } catch (error: CancellationException) {
                        conversation.cancelProcess()
                        throw error
                    }
                    output.toString().trim().also { succeeded = true }
                }
            } catch (error: OutOfMemoryError) {
                lowMemoryDetected = true
                closeEngine()
                throw AppErrorException(AppError.LowMemory, cause = error)
            } catch (error: AppErrorException) {
                // Fachliche Fehler (GenerationTimeout, geschlossene Engine,
                // LowMemory aus createEngine) sind kein Engine-Defekt: Die
                // Instanz bleibt bestehen, sonst erzwingt jeder 60-s-Timeout
                // einen kompletten Modell-Neuaufbau.
                throw error
            } catch (error: CancellationException) {
                // Abbruch der aufrufenden Coroutine ist kein Engine-Fehler.
                throw error
            } catch (error: Throwable) {
                closeEngine()
                throw error
            } finally {
                if (succeeded) scheduleUnload()
            }
        }
    }

    private fun requireAvailable() {
        val error = when {
            closed -> AppError.ValidationFailed(CLOSED_MESSAGE)
            !isInstalled -> AppError.ModelMissing
            lowMemoryDetected -> AppError.LowMemory
            else -> null
        }
        if (error != null) throw AppErrorException(error)
    }

    @Suppress("TooGenericExceptionCaught")
    private fun createEngine(): Engine = try {
        Engine(
            EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = Backend.CPU(),
                // The distributed Gemma artifact uses a fixed KV-cache shape;
                // arbitrary smaller values fail model invocation.
                maxNumTokens = Limits.GEMMA_MAX_CONTEXT_TOKENS,
                cacheDir = appContext.cacheDir.absolutePath,
            ),
        ).also { it.initialize() }
    } catch (error: OutOfMemoryError) {
        lowMemoryDetected = true
        throw AppErrorException(AppError.LowMemory, cause = error)
    } catch (error: RuntimeException) {
        // LiteRT-LM reports allocation failures during initialization as
        // RuntimeException; on the target devices these are memory-bound.
        throw AppErrorException(AppError.LowMemory, cause = error)
    }

    private fun scheduleUnload() {
        unloadJob?.cancel()
        unloadJob = engineScope.launch {
            delay(Limits.GEMMA_KEEP_WARM_MS)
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
        // Zentrale Werte: de.noice.app.Limits
        const val CLOSED_MESSAGE = "Gemma runtime is already closed."
        val generationMutex = Mutex()
    }
}
