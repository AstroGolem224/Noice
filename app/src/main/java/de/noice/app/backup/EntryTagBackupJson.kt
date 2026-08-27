package de.noice.app.backup

import de.noice.app.data.EntryTagEntity

internal object EntryTagBackupJson {
    fun encode(values: List<EntryTagEntity>) = JsonCodec.stringify(
        values.map { linkedMapOf("entryId" to it.entryId, "normalizedName" to it.normalizedName) },
    ).toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): List<EntryTagEntity> = JsonCodec.parse(
        bytes.toString(Charsets.UTF_8),
    ).arrayValue("entryTags").map { raw ->
        val value = raw.objectValue("entryTags[]")
        EntryTagEntity(value.string("entryId"), value.string("normalizedName"))
    }
}
