package de.noice.app.ai

/**
 * The only bridge from pure feature logic to the Android Gemma runtime.
 * Lifecycle owners can serialize Gemma and Parakeet use before calling this.
 */
class GemmaTextGenerationAdapter(
    private val engine: LocalGemmaEngine,
) : AiTextGenerator {
    override suspend fun generate(prompt: AiPrompt, maxOutputTokens: Int): String =
        ModelTransportNormalizer.unwrapJsonFence(
            engine.generate(
                systemInstruction = prompt.systemInstruction,
                prompt = prompt.userPrompt,
                maxOutputTokens = maxOutputTokens,
            ),
        )
}

/**
 * Gemma occasionally wraps an otherwise valid JSON object in one conventional
 * Markdown transport fence. Only that exact outer wrapper is removed; prose,
 * nested fences and malformed output still reach the strict parser unchanged.
 */
object ModelTransportNormalizer {
    private val jsonFence = Regex(
        """\A```(?:json)?[ \t]*\r?\n([\s\S]*?)\r?\n```[ \t]*\z""",
        RegexOption.IGNORE_CASE,
    )

    fun unwrapJsonFence(value: String): String {
        val trimmed = value.trim()
        return jsonFence.matchEntire(trimmed)?.groupValues?.get(1)?.trim() ?: trimmed
    }
}
