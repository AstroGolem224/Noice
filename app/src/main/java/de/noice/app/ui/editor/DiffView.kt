package de.noice.app.ui.editor

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import de.noice.app.text.TextDiff

/**
 * Rendert den Wort-Diff zwischen zwei Textversionen (P33): hinzugefügte
 * Segmente in der Noice-Primärfarbe, entfernte durchgestrichen in der
 * Fehlerfarbe – jeweils mit dezentem Container-Hintergrund aus dem
 * Hot-Glass-Farbschema.
 */
@Composable
internal fun DiffView(
    oldText: String,
    newText: String,
    modifier: Modifier = Modifier,
) {
    val addedColor = MaterialTheme.colorScheme.onPrimaryContainer
    val addedBackground = MaterialTheme.colorScheme.primaryContainer
    val removedColor = MaterialTheme.colorScheme.onErrorContainer
    val removedBackground = MaterialTheme.colorScheme.errorContainer
    val annotated = remember(
        oldText,
        newText,
        addedColor,
        addedBackground,
        removedColor,
        removedBackground,
    ) {
        buildAnnotatedString {
            TextDiff.diff(oldText, newText).forEach { segment ->
                when (segment) {
                    is TextDiff.Segment.Unchanged -> append(segment.text)
                    is TextDiff.Segment.Added -> withStyle(
                        SpanStyle(color = addedColor, background = addedBackground),
                    ) { append(segment.text) }
                    is TextDiff.Segment.Removed -> withStyle(
                        SpanStyle(
                            color = removedColor,
                            background = removedBackground,
                            textDecoration = TextDecoration.LineThrough,
                        ),
                    ) { append(segment.text) }
                }
            }
        }
    }
    Text(annotated, modifier = modifier, style = MaterialTheme.typography.bodyMedium)
}
