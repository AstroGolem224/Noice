package de.noice.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.CleanupActionType
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.WorkspaceEntity
import de.noice.app.ui.GlassPane

@Composable
internal fun SavedAiContentSection(
    derivedTexts: List<DerivedTextEntity>,
    workspaces: List<WorkspaceEntity>,
    onOpenDerived: (DerivedTextEntity) -> Unit,
    onDeleteDerived: (DerivedTextEntity) -> Unit,
    onOpenWorkspace: (WorkspaceEntity) -> Unit,
    onDeleteWorkspace: (WorkspaceEntity) -> Unit,
    onCleanupAction: (DerivedTextEntity, CleanupActionType) -> Unit,
    onUndoCleanup: (DerivedTextEntity) -> Unit,
) {
    GlassPane(
        modifier = Modifier.fillMaxWidth(),
        radius = 24.dp,
        padding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.ai_saved_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (derivedTexts.isEmpty()) {
                Text(
                    stringResource(R.string.ai_saved_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            derivedTexts.forEach { artifact ->
                Surface(
                    onClick = { onOpenDerived(artifact) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (artifact.kind == "SUGGESTIONS") {
                                Icons.Default.TipsAndUpdates
                            } else {
                                Icons.Default.AutoAwesome
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(
                                stringResource(
                                    when (artifact.kind) {
                                        "SUMMARY" -> R.string.ai_summary_title
                                        "SUGGESTIONS" -> R.string.ai_suggestions_title
                                        else -> R.string.ai_essence_title
                                    },
                                ),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(R.string.ai_saved_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteDerived(artifact) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.ai_saved_delete),
                            )
                        }
                    }
                }
                if (artifact.kind == "ESSENCE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onCleanupAction(artifact, CleanupActionType.KEEP) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.essence_keep)) }
                        OutlinedButton(
                            onClick = { onUndoCleanup(artifact) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.essence_undo)) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = { onCleanupAction(artifact, CleanupActionType.MERGE) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.essence_merge)) }
                        TextButton(
                            onClick = { onCleanupAction(artifact, CleanupActionType.ARCHIVE) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.essence_archive)) }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(R.string.workspaces_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (workspaces.isEmpty()) {
                Text(
                    stringResource(R.string.workspaces_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            workspaces.forEach { workspace ->
                Surface(
                    onClick = { onOpenWorkspace(workspace) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (workspace.kind == "DECISION") {
                                Icons.Default.AccountTree
                            } else {
                                Icons.Default.Lightbulb
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(
                                stringResource(
                                    if (workspace.kind == "DECISION") {
                                        R.string.workspace_decision
                                    } else {
                                        R.string.workspace_brainstorm
                                    },
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                workspace.title,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(R.string.workspace_open_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onDeleteWorkspace(workspace) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.workspace_delete),
                            )
                        }
                    }
                }
            }
        }
    }
}
