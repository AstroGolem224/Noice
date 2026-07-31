package de.noice.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** Zugriff auf den flüchtigen Aufnahme-Entwurf (P27). */
@Dao
interface CaptureDraftDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraft(draft: CaptureDraftEntity)

    @Query("SELECT * FROM capture_drafts WHERE id = 'current' LIMIT 1")
    suspend fun draft(): CaptureDraftEntity?

    @Query("DELETE FROM capture_drafts WHERE id = 'current'")
    suspend fun deleteDraft()
}
