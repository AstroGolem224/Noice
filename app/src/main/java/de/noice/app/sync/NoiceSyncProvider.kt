package de.noice.app.sync

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.Base64
import de.noice.app.NoiceApplication
import de.noice.app.data.EntryKind
import de.noice.app.data.TaskState
import de.noice.app.text.TextMarkAnchor
import de.noice.app.text.TextMarkAnchors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * Minimal write bridge for the local desktop companion.
 *
 * The provider is protected by android.permission.DUMP in the manifest, which
 * is available to the ADB shell but not to regular third-party applications.
 * Reads continue to use a consistent, read-only database snapshot.
 */
class NoiceSyncProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        if (arg.isNullOrBlank()) return result("unsupported")
        return when (method) {
            METHOD_UPDATE -> updateEntry(arg)
            else -> result("unsupported")
        }
    }

    private fun updateEntry(arg: String): Bundle {
        return runCatching {
            val payload = decodePayload(arg)
            val id = payload.getString("id")
            val incomingUpdatedAt = payload.getLong("updatedAt")
            val database = (requireNotNull(context).applicationContext as NoiceApplication).database
            val dao = database.entryDao()
            val featureDao = database.featureDao()

            runBlocking(Dispatchers.IO) {
                val current = dao.getById(id) ?: return@runBlocking "missing"
                if (incomingUpdatedAt < current.updatedAt) return@runBlocking "stale"
                val nextTranscript = payload
                    .optString("transcript", current.transcript)
                    .take(MAX_TEXT_LENGTH)
                featureDao.marks(current.id).forEach { mark ->
                    val resolved = TextMarkAnchors.resolve(
                        nextTranscript,
                        TextMarkAnchor(
                            mark.startOffset,
                            mark.endOffset,
                            mark.selectedText,
                            mark.prefixAnchor,
                            mark.suffixAnchor,
                            mark.sourceHash,
                        ),
                    )
                    featureDao.upsertMark(
                        mark.copy(
                            startOffset = resolved.startOffset,
                            endOffset = resolved.endOffset,
                            status = resolved.status.name,
                            sourceHash = TextMarkAnchors.sha256(nextTranscript),
                        ),
                    )
                }
                dao.update(
                    current.copy(
                        title = payload.optString("title", current.title).take(MAX_TEXT_LENGTH),
                        transcript = nextTranscript,
                        kind = payload.optString("kind")
                            .takeIf(String::isNotBlank)
                            ?.let(EntryKind::valueOf)
                            ?: current.kind,
                        taskState = payload.optString("taskState")
                            .takeIf(String::isNotBlank)
                            ?.let(TaskState::valueOf)
                            ?: current.taskState,
                        updatedAt = incomingUpdatedAt,
                    ),
                )
                "updated"
            }
        }.fold(
            onSuccess = ::result,
            onFailure = { result("error:${it.javaClass.simpleName}") },
        )
    }

    private fun decodePayload(arg: String): JSONObject {
        val decoded = Base64.decode(arg, Base64.URL_SAFE or Base64.NO_WRAP)
            .toString(Charsets.UTF_8)
        return JSONObject(decoded)
    }

    private fun result(status: String, data: String? = null) = Bundle().apply {
        putString("status", status)
        data?.let { putString("data", it) }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = null

    companion object {
        const val AUTHORITY = "de.noice.app.sync"
        const val METHOD_UPDATE = "update"
        private const val MAX_TEXT_LENGTH = 1_000_000
    }
}
