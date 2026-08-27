@file:Suppress("MaxLineLength")

package de.noice.app.ui

import android.content.Context
import de.noice.app.Limits
import de.noice.app.search.LocalEmbeddingGemma
import java.io.File

data class OfflineModelStatus(val label: String, val ready: Boolean, val hint: String)

/** Read-only inventory. It intentionally never starts a download or initializes a model runtime. */
object ModelReadiness {
    fun inspect(context: Context): List<OfflineModelStatus> {
        val models = File(context.applicationContext.filesDir, "models")
        val parakeet = File(models, "parakeet")
        val speechFiles = listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt")
        val speechReady = speechFiles.all { File(parakeet, it).isFile }
        val gemma = File(models, "gemma4/gemma-4-E2B-it.litertlm")
        // Reuse the runtime's exact filename and minimum-size checks; creating
        // the wrapper does not initialize ONNX (that is lazy until embedding).
        val semanticReady = LocalEmbeddingGemma(context).isInstalled
        return listOf(
            OfflineModelStatus("Parakeet Sprache", speechReady, "Fehlt? Aufnahme bleibt unverändert verfügbar."),
            OfflineModelStatus("Gemma 4", gemma.length() >= Limits.GEMMA_MINIMUM_MODEL_BYTES, "Fehlt? KI-Aktionen starten nicht."),
            OfflineModelStatus("Semantische Suche", semanticReady, "Fehlt? Suche bleibt lokal textbasiert."),
        )
    }
}
