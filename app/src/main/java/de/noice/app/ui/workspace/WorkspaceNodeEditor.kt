package de.noice.app.ui.workspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
internal fun WorkspaceNodeEditor(
    node: IdeaNodeEntity,
    canRefine: Boolean,
    isRefining: Boolean,
    onAcceptedChange: (Boolean) -> Unit,
    onSave: (String) -> Unit,
    onRefine: () -> Unit,
) {
    var content by remember(node.id, node.content) { mutableStateOf(node.content) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${node.type} · " +
                        stringResource(
                            if (node.generated) {
                                R.string.node_origin_ai
                            } else {
                                R.string.node_origin_user
                            },
                        ),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                )
                FilterChip(
                    selected = node.accepted,
                    onClick = { onAcceptedChange(!node.accepted) },
                    label = {
                        Text(
                            stringResource(
                                if (node.accepted) R.string.node_accepted else R.string.node_rejected,
                            ),
                        )
                    },
                )
            }
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.node_text_label)) },
            )
            TextButton(
                onClick = { onSave(content) },
                enabled = content.isNotBlank() && content.trim() != node.content,
            ) {
                Text(stringResource(R.string.node_text_save))
            }
            if (canRefine || isRefining) {
                TextButton(
                    onClick = onRefine,
                    enabled = canRefine && !isRefining,
                ) {
                    if (isRefining) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.idea_refining))
                    } else {
                        Text(stringResource(R.string.idea_refine))
                    }
                }
            }
        }
    }
}
