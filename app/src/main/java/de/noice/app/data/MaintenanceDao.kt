package de.noice.app.data

import androidx.room.Dao
import androidx.room.Query

@Dao
interface MaintenanceDao {
    @Query("UPDATE entries SET audioPath = '' WHERE audioPath != ''")
    suspend fun clearLegacyAudioPaths()
}
