package de.noice.app.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.IdeaNodeEntity

@Composable
internal fun CriterionWeightEditor(
    node: IdeaNodeEntity,
    currentWeight: Int?,
    onSet: (Int?) -> Unit,
) {
    var text by remember(node.id, currentWeight) {
        mutableStateOf(currentWeight?.toString().orEmpty())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { candidate ->
                if (candidate.isEmpty() || candidate.toIntOrNull() in 0..100) text = candidate
            },
            label = { Text(stringResource(R.string.criterion_weight_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { onSet(text.toIntOrNull()) },
            enabled = text.isEmpty() || text.toIntOrNull() in 0..100,
        ) {
            Text(
                stringResource(
                    if (text.isEmpty()) R.string.action_delete else R.string.criterion_set,
                ),
            )
        }
    }
    Text(
        stringResource(R.string.criterion_weight_hint),
        style = MaterialTheme.typography.labelSmall,
    )
}
