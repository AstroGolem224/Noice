package de.noice.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface EntryRevisionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(value: EntryRevisionEntity)

    /** Neueste Revision zuerst. */
    @Query("SELECT * FROM entry_revisions WHERE entryId = :entryId ORDER BY editedAt DESC")
    suspend fun revisionsFor(entryId: String): List<EntryRevisionEntity>

    /** Ringpuffer: behält die [keep] neuesten Revisionen je Eintrag. */
    @Query(
        """
        DELETE FROM entry_revisions WHERE entryId = :entryId AND id NOT IN (
            SELECT id FROM entry_revisions
            WHERE entryId = :entryId ORDER BY editedAt DESC LIMIT :keep
        )
        """,
    )
    suspend fun pruneToNewest(entryId: String, keep: Int)
}
