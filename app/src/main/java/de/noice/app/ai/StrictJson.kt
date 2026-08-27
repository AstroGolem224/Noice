package de.noice.app.ai

/**
 * Small dependency-free JSON implementation for model responses.
 *
 * It intentionally accepts less than a general purpose JSON parser: duplicate
 * object keys, excessive nesting, trailing data and non-finite numbers are
 * rejected. This keeps the AI boundary deterministic in local unit tests and
 * on Android.
 */
internal sealed interface JsonValue {
    data class Object(val values: Map<String, JsonValue>) : JsonValue
    data class Array(val values: List<JsonValue>) : JsonValue
    data class StringValue(val value: String) : JsonValue
    data class NumberValue(val value: String) : JsonValue
    data class BooleanValue(val value: Boolean) : JsonValue
    data object NullValue : JsonValue
}

internal class ModelOutputException(message: String) : IllegalArgumentException(message)

internal object StrictJson {
    private const val MAX_INPUT_CHARS = 100_000
    private const val MAX_DEPTH = 32
    private const val UNICODE_ESCAPE_LENGTH = 6

    fun parse(input: String): JsonValue {
        if (input.length > MAX_INPUT_CHARS) {
            throw ModelOutputException("Model output exceeds $MAX_INPUT_CHARS characters")
        }
        return Parser(input).parse()
    }

    fun encode(value: Any?): String = buildString { appendEncoded(value) }

    private fun StringBuilder.appendEncoded(value: Any?) {
        when (value) {
            null -> append("null")
            is String -> {
                append('"')
                value.forEach { char ->
                    when (char) {
                        '"' -> append("\\\"")
                        '\\' -> append("\\\\")
                        '\b' -> append("\\b")
                        '\u000C' -> append("\\f")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        else -> if (char.code < 0x20) {
                            append("\\u%04x".format(char.code))
                        } else {
                            append(char)
                        }
                    }
                }
                append('"')
            }
            is Boolean, is Int, is Long -> append(value)
            is Map<*, *> -> {
                append('{')
                value.entries.forEachIndexed { index, entry ->
                    require(entry.key is String) { "JSON object keys must be strings" }
                    if (index > 0) append(',')
                    appendEncoded(entry.key)
                    append(':')
                    appendEncoded(entry.value)
                }
                append('}')
            }
            is Iterable<*> -> {
                append('[')
                value.forEachIndexed { index, item ->
                    if (index > 0) append(',')
                    appendEncoded(item)
                }
                append(']')
            }
            else -> error("Unsupported JSON value: ${value::class.java.simpleName}")
        }
    }

    private class Parser(private val input: String) {
        private var position = 0

        fun parse(): JsonValue {
            skipWhitespace()
            val value = parseValue(0)
            skipWhitespace()
            if (position != input.length) fail("Trailing content")
            return value
        }

        private fun parseValue(depth: Int): JsonValue {
            if (depth > MAX_DEPTH) fail("Maximum nesting depth exceeded")
            if (position >= input.length) fail("Unexpected end of input")
            return when (input[position]) {
                '{' -> parseObject(depth + 1)
                '[' -> parseArray(depth + 1)
                '"' -> JsonValue.StringValue(parseString())
                't' -> parseLiteral("true", JsonValue.BooleanValue(true))
                'f' -> parseLiteral("false", JsonValue.BooleanValue(false))
                'n' -> parseLiteral("null", JsonValue.NullValue)
                '-', in '0'..'9' -> parseNumber()
                else -> fail("Unexpected character '${input[position]}'")
            }
        }

        private fun parseObject(depth: Int): JsonValue.Object {
            position++
            skipWhitespace()
            val values = linkedMapOf<String, JsonValue>()
            if (consume('}')) return JsonValue.Object(values)
            while (true) {
                if (position >= input.length || input[position] != '"') {
                    fail("Object key must be a string")
                }
                val key = parseString()
                if (values.containsKey(key)) fail("Duplicate object key '$key'")
                skipWhitespace()
                expect(':')
                skipWhitespace()
                values[key] = parseValue(depth)
                skipWhitespace()
                if (consume('}')) break
                expect(',')
                skipWhitespace()
            }
            return JsonValue.Object(values)
        }

        private fun parseArray(depth: Int): JsonValue.Array {
            position++
            skipWhitespace()
            val values = mutableListOf<JsonValue>()
            if (consume(']')) return JsonValue.Array(values)
            while (true) {
                values += parseValue(depth)
                skipWhitespace()
                if (consume(']')) break
                expect(',')
                skipWhitespace()
            }
            return JsonValue.Array(values)
        }

        private fun parseString(): String {
            expect('"')
            val result = StringBuilder()
            while (position < input.length) {
                val char = input[position++]
                when (char) {
                    '"' -> return result.toString()
                    '\\' -> {
                        if (position >= input.length) fail("Unterminated escape")
                        when (val escaped = input[position++]) {
                            '"', '\\', '/' -> result.append(escaped)
                            'b' -> result.append('\b')
                            'f' -> result.append('\u000C')
                            'n' -> result.append('\n')
                            'r' -> result.append('\r')
                            't' -> result.append('\t')
                            'u' -> appendUnicodeEscape(result)
                            else -> fail("Invalid escape '\\$escaped'")
                        }
                    }
                    else -> {
                        if (char.code < 0x20) fail("Control character in string")
                        result.append(char)
                    }
                }
            }
            fail("Unterminated string")
        }

        /**
         * Übernimmt ein `\uXXXX`-Escape. High-Surrogates müssen unmittelbar
         * von einem `\u`-Low-Surrogate gefolgt sein; einsame Surrogates würden
         * einen ungültigen String erzeugen und werden abgelehnt.
         */
        private fun appendUnicodeEscape(result: StringBuilder) {
            when (val first = parseUnicodeEscape()) {
                in '\uD800'..'\uDBFF' -> {
                    if (position + UNICODE_ESCAPE_LENGTH > input.length ||
                        input[position] != '\\' || input[position + 1] != 'u'
                    ) {
                        fail("Lone high surrogate in unicode escape")
                    }
                    position += 2
                    val second = parseUnicodeEscape()
                    if (second !in '\uDC00'..'\uDFFF') {
                        fail("High surrogate must be followed by a low surrogate")
                    }
                    result.append(first)
                    result.append(second)
                }
                in '\uDC00'..'\uDFFF' -> fail("Lone low surrogate in unicode escape")
                else -> result.append(first)
            }
        }

        private fun parseUnicodeEscape(): Char {
            if (position + 4 > input.length) fail("Incomplete unicode escape")
            val digits = input.substring(position, position + 4)
            val code = digits.toIntOrNull(16) ?: fail("Invalid unicode escape")
            position += 4
            return code.toChar()
        }

        private fun parseNumber(): JsonValue.NumberValue {
            val start = position
            consume('-')
            if (consume('0')) {
                if (position < input.length && input[position].isDigit()) {
                    fail("Leading zero in number")
                }
            } else {
                requireDigits()
            }
            if (consume('.')) requireDigits()
            if (position < input.length && input[position] in "eE") {
                position++
                if (position < input.length && input[position] in "+-") position++
                requireDigits()
            }
            return JsonValue.NumberValue(input.substring(start, position))
        }

        private fun requireDigits() {
            val start = position
            while (position < input.length && input[position].isDigit()) position++
            if (position == start) fail("Expected digit")
        }

        private fun <T : JsonValue> parseLiteral(token: String, value: T): T {
            if (!input.startsWith(token, position)) fail("Invalid literal")
            position += token.length
            return value
        }

        private fun expect(char: Char) {
            if (!consume(char)) fail("Expected '$char'")
        }

        private fun consume(char: Char): Boolean {
            if (position < input.length && input[position] == char) {
                position++
                return true
            }
            return false
        }

        private fun skipWhitespace() {
            while (position < input.length && input[position] in " \t\r\n") position++
        }

        private fun fail(message: String): Nothing =
            throw ModelOutputException("$message at character $position")
    }
}

internal fun JsonValue.requireObject(context: String): Map<String, JsonValue> =
    (this as? JsonValue.Object)?.values
        ?: throw ModelOutputException("$context must be an object")

internal fun JsonValue.requireArray(context: String): List<JsonValue> =
    (this as? JsonValue.Array)?.values
        ?: throw ModelOutputException("$context must be an array")

internal fun JsonValue.requireString(context: String): String =
    (this as? JsonValue.StringValue)?.value
        ?: throw ModelOutputException("$context must be a string")

internal fun JsonValue.requireBoolean(context: String): Boolean =
    (this as? JsonValue.BooleanValue)?.value
        ?: throw ModelOutputException("$context must be a boolean")

internal fun Map<String, JsonValue>.requireExactKeys(
    context: String,
    required: Set<String>,
) {
    val missing = required - keys
    val unknown = keys - required
    if (missing.isNotEmpty()) {
        throw ModelOutputException("$context is missing keys: ${missing.sorted().joinToString()}")
    }
    if (unknown.isNotEmpty()) {
        throw ModelOutputException("$context contains unknown keys: ${unknown.sorted().joinToString()}")
    }
}
