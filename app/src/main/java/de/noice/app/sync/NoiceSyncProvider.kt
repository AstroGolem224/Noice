package de.noice.app.sync

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.Base64
import de.noice.app.NoiceApplication
import de.noice.app.data.SyncUpdate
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
        return when (method) {
            METHOD_UPDATE -> if (arg.isNullOrBlank()) result("unsupported") else updateEntry(arg)
            METHOD_CHECKPOINT -> checkpoint()
            METHOD_DBINFO -> dbInfo()
            else -> result("unsupported")
        }
    }

    /**
     * WAL-Checkpoint, damit der per ADB gezogene tar-Snapshot der
     * Datenbank konsistent ist (P30). Best effort: Fehler werden als
     * Status gemeldet, der Desktop fällt dann auf den bisherigen Pfad
     * zurück.
     */
    private fun checkpoint(): Bundle = runCatching {
        val app = requireNotNull(context).applicationContext as NoiceApplication
        runBlocking(Dispatchers.IO) {
            app.database.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(FULL)").close()
        }
        result("checkpointed")
    }.getOrElse { result("error:${it.javaClass.simpleName}") }

    /**
     * Kompakter Fingerabdruck des Datenbestands (P24): Der Desktop
     * vergleicht ihn mit dem letzten Stand und überspringt den
     * Snapshot-Download, wenn nichts geändert wurde.
     */
    private fun dbInfo(): Bundle = runCatching {
        val app = requireNotNull(context).applicationContext as NoiceApplication
        val fingerprint = runBlocking(Dispatchers.IO) {
            val db = app.database.openHelper.readableDatabase
            fun scalar(sql: String): Long = db.query(sql).use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else 0L
            }
            listOf(
                scalar("SELECT COUNT(*) FROM entries"),
                scalar("SELECT IFNULL(MAX(updatedAt), 0) FROM entries"),
                scalar("SELECT COUNT(*) FROM derived_texts"),
                scalar("SELECT IFNULL(MAX(createdAt), 0) FROM derived_texts"),
                scalar("SELECT COUNT(*) FROM workspaces"),
                scalar("SELECT IFNULL(MAX(updatedAt), 0) FROM workspaces"),
            ).joinToString("-")
        }
        result("ok", fingerprint)
    }.getOrElse { result("error:${it.javaClass.simpleName}") }

    private fun updateEntry(arg: String): Bundle {
        return runCatching {
            val payload = decodePayload(arg)
            val app = requireNotNull(context).applicationContext as NoiceApplication
            runBlocking(Dispatchers.IO) {
                app.entryRepository.applySyncUpdate(
                    SyncUpdate(
                        id = payload.getString("id"),
                        title = payload.optNullableString("title"),
                        transcript = payload.optNullableString("transcript"),
                        kind = payload.optNullableString("kind"),
                        taskState = payload.optNullableString("taskState"),
                        updatedAt = payload.getLong("updatedAt"),
                    ),
                )
            }
        }.fold(
            onSuccess = ::result,
            onFailure = { result("error:${it.javaClass.simpleName}") },
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key)) optString(key) else null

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
        const val METHOD_CHECKPOINT = "checkpoint"
        const val METHOD_DBINFO = "dbinfo"
    }
}
