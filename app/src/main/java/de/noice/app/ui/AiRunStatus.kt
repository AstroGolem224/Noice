package de.noice.app.ui

import de.noice.app.data.DerivedTextPersistencePolicy

data class AiRunStatus(
    val feature: String,
    val phase: String,
    val elapsedMs: Long,
)

internal class AiRunCoordinator(
    private val clockMillis: () -> Long,
) {
    private data class ActiveRun(
        val token: Long,
        val feature: String,
        val startedAtMs: Long,
        val phase: String,
    )

    private var nextToken = 1L
    private var active: ActiveRun? = null

    @Synchronized
    fun tryStart(feature: String, phase: String): Long? {
        if (active != null) return null
        val token = nextToken++
        active = ActiveRun(token, feature, clockMillis(), phase)
        return token
    }

    @Synchronized
    fun updatePhase(token: Long, phase: String): AiRunStatus? {
        val current = active?.takeIf { it.token == token } ?: return null
        active = current.copy(phase = phase)
        return status(active!!)
    }

    @Synchronized
    fun snapshot(token: Long): AiRunStatus? =
        active?.takeIf { it.token == token }?.let(::status)

    @Synchronized
    fun finish(token: Long): Boolean {
        if (active?.token != token) return false
        active = null
        return true
    }

    @Synchronized
    fun cancel(): Boolean {
        val hadActiveRun = active != null
        active = null
        return hadActiveRun
    }

    private fun status(run: ActiveRun) = AiRunStatus(
        feature = run.feature,
        phase = run.phase,
        elapsedMs = (clockMillis() - run.startedAtMs).coerceAtLeast(0),
    )
}

internal fun formatAiElapsed(elapsedMs: Long): String {
    val totalSeconds = (elapsedMs.coerceAtLeast(0) / 1_000)
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

internal fun artifactBelongsToEntry(
    entryId: String,
    artifactEntryId: String,
    sourceEntryIds: String,
): Boolean = artifactEntryId == entryId ||
    sourceEntryIds.split(DerivedTextPersistencePolicy.SOURCE_SEPARATOR).any { it == entryId }

internal fun workspaceBelongsToEntry(
    entryId: String,
    sourceEntryIds: String,
): Boolean = sourceEntryIds.split(DerivedTextPersistencePolicy.SOURCE_SEPARATOR).any { it == entryId }
