package de.noice.app.text

import java.security.MessageDigest

data class TextMarkAnchor(
    val startOffset: Int,
    val endOffset: Int,
    val selectedText: String,
    val prefix: String,
    val suffix: String,
    val sourceHash: String,
)

data class ResolvedTextMark(
    val startOffset: Int,
    val endOffset: Int,
    val status: Status,
) {
    enum class Status { EXACT, RELOCATED, AMBIGUOUS, ORPHANED }
}

object TextMarkAnchors {
    private const val CONTEXT_LENGTH = 32

    fun create(text: String, startOffset: Int, endOffset: Int): TextMarkAnchor {
        require(startOffset in 0..text.length)
        require(endOffset in startOffset..text.length)
        require(startOffset < endOffset)
        return TextMarkAnchor(
            startOffset = startOffset,
            endOffset = endOffset,
            selectedText = text.substring(startOffset, endOffset),
            prefix = text.substring(maxOf(0, startOffset - CONTEXT_LENGTH), startOffset),
            suffix = text.substring(endOffset, minOf(text.length, endOffset + CONTEXT_LENGTH)),
            sourceHash = sha256(text),
        )
    }

    fun resolve(text: String, anchor: TextMarkAnchor): ResolvedTextMark {
        if (
            sha256(text) == anchor.sourceHash &&
            anchor.startOffset >= 0 &&
            anchor.endOffset <= text.length &&
            text.substring(anchor.startOffset, anchor.endOffset) == anchor.selectedText
        ) {
            return ResolvedTextMark(
                anchor.startOffset,
                anchor.endOffset,
                ResolvedTextMark.Status.EXACT,
            )
        }

        val candidates = occurrenceOffsets(text, anchor.selectedText)
        if (candidates.isEmpty()) {
            return ResolvedTextMark(-1, -1, ResolvedTextMark.Status.ORPHANED)
        }
        val ranked = candidates
            .map { it to contextScore(text, it, anchor) }
            .sortedByDescending { it.second }
        if (ranked.size > 1 && ranked[0].second == ranked[1].second) {
            return ResolvedTextMark(-1, -1, ResolvedTextMark.Status.AMBIGUOUS)
        }
        val best = ranked.first().first
        return ResolvedTextMark(
            startOffset = best,
            endOffset = best + anchor.selectedText.length,
            status = ResolvedTextMark.Status.RELOCATED,
        )
    }

    fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun occurrenceOffsets(text: String, needle: String): List<Int> = buildList {
        var from = 0
        while (from <= text.length - needle.length) {
            val found = text.indexOf(needle, startIndex = from)
            if (found < 0) break
            add(found)
            from = found + maxOf(1, needle.length)
        }
    }

    private fun contextScore(text: String, offset: Int, anchor: TextMarkAnchor): Int {
        val before = text.substring(maxOf(0, offset - CONTEXT_LENGTH), offset)
        val afterStart = offset + anchor.selectedText.length
        val after = text.substring(afterStart, minOf(text.length, afterStart + CONTEXT_LENGTH))
        return commonSuffixLength(before, anchor.prefix) * 2 +
            commonPrefixLength(after, anchor.suffix) * 2 -
            kotlin.math.abs(offset - anchor.startOffset).coerceAtMost(CONTEXT_LENGTH)
    }

    private fun commonPrefixLength(left: String, right: String): Int =
        left.zip(right).takeWhile { (a, b) -> a == b }.size

    private fun commonSuffixLength(left: String, right: String): Int =
        commonPrefixLength(left.reversed(), right.reversed())
}
