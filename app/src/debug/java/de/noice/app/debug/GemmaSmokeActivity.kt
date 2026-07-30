package de.noice.app.debug

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import de.noice.app.ai.AiFeatureCore
import de.noice.app.ai.AiMarkdownExporter
import de.noice.app.ai.ContentLanguage
import de.noice.app.ai.GemmaTextGenerationAdapter
import de.noice.app.ai.LocalGemmaEngine
import de.noice.app.ai.NoteChatPrompt
import de.noice.app.ai.AiPromptTemplates
import de.noice.app.ai.SourceDocument
import kotlinx.coroutines.launch

/**
 * Debug-only device smoke test. It never reads user data and is absent from
 * release builds.
 */
class GemmaSmokeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        preferences.edit().clear().putString("status", "running").apply()
        lifecycleScope.launch {
            val core = AiFeatureCore(
                GemmaTextGenerationAdapter(LocalGemmaEngine(this@GemmaSmokeActivity)),
            )
            val sources = listOf(
                SourceDocument(
                    id = "smoke-1",
                    text = "Wir planen eine vollständig offline laufende Notiz-App.",
                ),
                SourceDocument(
                    id = "smoke-2",
                    text = "Datenschutz und schnelle Bedienung sind wichtige Ziele.",
                ),
            )
            val checks = listOf<Pair<String, suspend () -> String>>(
                "brainstorm" to {
                    core.brainstorm(sources.take(1), ContentLanguage.GERMAN).title
                },
                "decision" to {
                    core.decisionTree(sources.take(1), ContentLanguage.GERMAN)
                        .rootQuestion.text
                },
                "cleanup" to {
                    core.cleanup(sources, ContentLanguage.GERMAN).suggestedTitle
                },
                "suggestions" to {
                    val result = core.suggestions(
                        listOf(
                            SourceDocument(
                                id = "shopping",
                                text = "Einkaufen für einen Eintopf: Karotten und Fleisch.",
                            ),
                        ),
                        ContentLanguage.GERMAN,
                    )
                    AiMarkdownExporter.suggestions(result)
                },
            )
            val requestedFeature = intent.getStringExtra("feature")
            if (requestedFeature == "noteChatRaw") {
                val prompt = NoteChatPrompt.local(
                    noteTitle = "Obstsalat planen",
                    noteText = "Ich möchte einen Obstsalat machen.",
                    history = emptyList(),
                    question = "Was brauche ich für einen Obstsalat?",
                    language = ContentLanguage.GERMAN,
                )
                val startedAt = SystemClock.elapsedRealtime()
                runCatching {
                    LocalGemmaEngine(this@GemmaSmokeActivity).generate(
                        systemInstruction =
                            "You are a proactive note discussion partner. Give a useful direct answer.",
                        prompt = prompt,
                        maxOutputTokens = 160,
                    )
                }.onSuccess { output ->
                    preferences.edit()
                        .putString("noteChatRawStatus", "ok")
                        .putLong(
                            "noteChatRawDurationMs",
                            SystemClock.elapsedRealtime() - startedAt,
                        )
                        .putString("noteChatRawOutput", output.take(4_000))
                        .putString("status", "ok")
                        .apply()
                }.onFailure { error ->
                    preferences.edit()
                        .putString("noteChatRawStatus", "error")
                        .putLong(
                            "noteChatRawDurationMs",
                            SystemClock.elapsedRealtime() - startedAt,
                        )
                        .putString(
                            "noteChatRawError",
                            "${error.javaClass.simpleName}: ${error.message}",
                        )
                        .putString("status", "error")
                        .apply()
                }
                finish()
                return@launch
            }
            if (requestedFeature == "suggestionsRaw") {
                val prompt = AiPromptTemplates.suggestions(
                    listOf(
                        SourceDocument(
                            id = "shopping",
                            text = "Einkaufen für einen Eintopf: Karotten und Fleisch.",
                        ),
                    ),
                    ContentLanguage.GERMAN,
                )
                runCatching {
                    LocalGemmaEngine(this@GemmaSmokeActivity).generate(
                        prompt.systemInstruction,
                        prompt.userPrompt,
                        256,
                    )
                }.onSuccess { output ->
                    preferences.edit()
                        .putString("suggestionsRawStatus", "ok")
                        .putString("suggestionsRawOutput", output.take(8_000))
                        .putString("status", "ok")
                        .apply()
                }.onFailure { error ->
                    preferences.edit()
                        .putString("suggestionsRawStatus", "error")
                        .putString(
                            "suggestionsRawError",
                            "${error.javaClass.simpleName}: ${error.message}",
                        )
                        .putString("status", "error")
                        .apply()
                }
                finish()
                return@launch
            }
            if (requestedFeature == "decisionRaw") {
                val prompt = AiPromptTemplates.decision(sources.take(1), ContentLanguage.GERMAN)
                runCatching {
                    LocalGemmaEngine(this@GemmaSmokeActivity).generate(
                        prompt.systemInstruction,
                        prompt.userPrompt,
                        576,
                    )
                }.onSuccess { output ->
                    preferences.edit()
                        .putString("decisionRawStatus", "ok")
                        .putString("decisionRawOutput", output.take(8_000))
                        .putString("status", "ok")
                        .apply()
                }.onFailure { error ->
                    preferences.edit()
                        .putString("decisionRawStatus", "error")
                        .putString("decisionRawError", "${error.javaClass.simpleName}: ${error.message}")
                        .putString("status", "error")
                        .apply()
                }
                finish()
                return@launch
            }
            var allPassed = true
            checks.filter { requestedFeature == null || it.first == requestedFeature }
                .forEach { (name, check) ->
                val startedAt = SystemClock.elapsedRealtime()
                runCatching { check() }
                    .onSuccess { output ->
                        preferences.edit()
                            .putString("${name}Status", "ok")
                            .putLong("${name}DurationMs", SystemClock.elapsedRealtime() - startedAt)
                            .putString("${name}Output", output.take(4_000))
                            .apply()
                    }
                    .onFailure { error ->
                        allPassed = false
                        preferences.edit()
                            .putString("${name}Status", "error")
                            .putLong("${name}DurationMs", SystemClock.elapsedRealtime() - startedAt)
                            .putString(
                                "${name}Error",
                                error.javaClass.simpleName + ": " + error.message,
                            )
                            .apply()
                    }
            }
            preferences.edit().putString("status", if (allPassed) "ok" else "error").apply()
            finish()
        }
    }

    private companion object {
        const val PREFERENCES = "gemma_smoke"
    }
}
