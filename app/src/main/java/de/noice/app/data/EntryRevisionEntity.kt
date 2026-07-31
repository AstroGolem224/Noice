package de.noice.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Bearbeitungs-Historie (P33): Snapshot des Stands VOR einer manuellen
 * Bearbeitung (Titel + Transkript). Wird ausschließlich in
 * `EntryRepository.updateEntry` geschrieben und per Ringpuffer auf die
 * neuesten Einträge je Notiz begrenzt.
 *
 * Bewusst flüchtig: nicht Teil des Backups – die Historie ist ein
 * lokaler Komfort-Verlauf, kein Archiv, und würde das Backup sonst
 * mit bis zu zehn Volltext-Kopien je Eintrag aufblähen.
 */
@Entity(
    tableName = "entry_revisions",
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("entryId")],
)
data class EntryRevisionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entryId: String,
    val title: String,
    val transcript: String,
    val editedAt: Long,
)
