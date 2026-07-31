package de.noice.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import de.noice.app.data.SpeechLanguage

@Composable
internal fun LanguageSelector(
    selected: SpeechLanguage,
    onSelected: (SpeechLanguage) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SpeechLanguage.entries.forEach { language ->
            FilterChip(
                selected = language == selected,
                onClick = { onSelected(language) },
                label = { Text(language.tag.uppercase()) },
            )
        }
    }
}
