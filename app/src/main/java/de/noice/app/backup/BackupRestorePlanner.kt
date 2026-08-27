package de.noice.app.backup

import de.noice.app.data.DerivedTextPersistencePolicy

class BackupRestorePlanner {
    fun preview(
        backup: ValidatedBackup,
        existing: BackupIdSet,
        mode: RestoreMode,
    ): RestorePreview {
        val payload = backup.payload
        return RestorePreview(
            formatVersion = backup.manifest.formatVersion,
            appVersion = backup.manifest.appVersion,
            createdAt = backup.manifest.createdAt,
            archiveBytes = backup.archiveBytes,
            counts = backup.manifest.counts,
            entryKinds = payload.entries.groupingBy { it.kind.name }.eachCount().toSortedMap(),
            conflicts = RestoreConflicts(
                entries = payload.entries.count { it.id in existing.entryIds },
                derivedTexts = payload.derivedTexts.count { it.id in existing.derivedTextIds },
                marks = payload.marks.count { it.id in existing.markIds },
                workspaces = payload.workspaces.count { it.id in existing.workspaceIds },
                nodes = payload.nodes.count { it.id in existing.nodeIds },
                edges = payload.edges.count { it.id in existing.edgeIds },
                embeddings = payload.embeddings.count { it.entryId in existing.embeddingEntryIds },
                criterionWeights = payload.criterionWeights.count { it.id in existing.criterionWeightIds },
                cleanupActions = payload.cleanupActions.count { it.id in existing.cleanupActionIds },
                cleanupSnapshots = payload.cleanupSnapshots.count {
                    val snapshotId = it.actionId +
                        DerivedTextPersistencePolicy.SOURCE_SEPARATOR + it.entryId
                    snapshotId in existing.cleanupSnapshotIds
                },
                noteChatMessages = payload.noteChatMessages.count {
                    it.id in existing.noteChatMessageIds
                },
                entryTags = payload.entryTags.count {
                    (it.entryId + DerivedTextPersistencePolicy.SOURCE_SEPARATOR + it.normalizedName) in
                        existing.entryTagIds
                },
            ),
            mode = mode,
        )
    }

    suspend fun restore(
        backup: ValidatedBackup,
        store: BackupRestoreStore,
        mode: RestoreMode,
    ): RestoreResult {
        val payload = backup.payload
        val preview = store.inTransaction {
            val existing = existingIds()
            val transactionPreview = preview(backup, existing, mode)
            if (mode == RestoreMode.REPLACE) {
                clearAll()
                upsertEntries(payload.entries)
                upsertEntryTags(payload.entryTags)
            } else {
                mergeEntries(payload.entries, payload.entryTags)
            }
            // Parent rows are always inserted before their dependent rows.
            upsertWorkspaces(payload.workspaces)
            upsertDerivedTexts(payload.derivedTexts)
            upsertMarks(payload.marks)
            upsertNodes(payload.nodes)
            upsertEdges(payload.edges)
            upsertEmbeddings(payload.embeddings)
            upsertCriterionWeights(payload.criterionWeights)
            upsertCleanupActions(payload.cleanupActions)
            upsertCleanupSnapshots(payload.cleanupSnapshots)
            upsertNoteChatMessages(payload.noteChatMessages)
            transactionPreview
        }
        return RestoreResult(
            mode = mode,
            restored = payload.counts(),
            replacedConflicts = if (mode == RestoreMode.MERGE) preview.conflicts.total else 0,
        )
    }
}
