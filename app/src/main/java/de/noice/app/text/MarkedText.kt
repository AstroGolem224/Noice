package de.noice.app.text

data class MarkRange(
    val start: Int,
    val end: Int,
    val selectedText: String,
    val active: Boolean = true,
)

object MarkedText {
    fun markdown(text: String, marks: List<MarkRange>): String {
        val valid = validRanges(text, marks)
        return buildString {
            var cursor = 0
            valid.forEach { mark ->
                append(text, cursor, mark.start)
                append("**")
                append(text, mark.start, mark.end)
                append("**")
                cursor = mark.end
            }
            append(text, cursor, text.length)
        }
    }

    fun validRanges(text: String, marks: List<MarkRange>): List<MarkRange> {
        var previousEnd = 0
        return marks.sortedWith(compareBy<MarkRange> { it.start }.thenBy { it.end })
            .filter { mark ->
                val valid = mark.active &&
                    mark.start >= previousEnd &&
                    mark.start in 0 until mark.end &&
                    mark.end <= text.length &&
                    text.substring(mark.start, mark.end) == mark.selectedText
                if (valid) previousEnd = mark.end
                valid
            }
    }
}
