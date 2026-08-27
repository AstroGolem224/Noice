package de.noice.app.backup

internal object ManifestBackupJson {
    fun encode(value: BackupManifest): ByteArray = JsonCodec.stringify(
        linkedMapOf(
            "formatVersion" to value.formatVersion,
            "appVersion" to value.appVersion,
            "createdAt" to value.createdAt,
            "counts" to countsJson(value.counts),
            "files" to value.files.map {
                linkedMapOf("path" to it.path, "size" to it.size, "sha256" to it.sha256)
            },
        ),
    ).toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): BackupManifest {
        val root = JsonCodec.parse(bytes.toString(Charsets.UTF_8)).objectValue("manifest")
        val files = root.array("files").map { raw ->
            val item = raw.objectValue("manifest.files[]")
            BackupFileRecord(item.string("path"), item.long("size"), item.string("sha256"))
        }
        val counts = root.objectField("counts")
        return BackupManifest(
            formatVersion = root.int("formatVersion"), appVersion = root.string("appVersion"),
            createdAt = root.long("createdAt"), files = files,
            counts = BackupCounts(
                entries = counts.int("entries"), derivedTexts = counts.int("derivedTexts"),
                marks = counts.int("marks"), workspaces = counts.int("workspaces"),
                nodes = counts.int("nodes"), edges = counts.int("edges"),
                embeddings = counts.int("embeddings"), criterionWeights = counts.intOrZero("criterionWeights"),
                cleanupActions = counts.intOrZero("cleanupActions"),
                cleanupSnapshots = counts.intOrZero("cleanupSnapshots"),
                noteChatMessages = counts.intOrZero("noteChatMessages"),
                entryTags = counts.intOrZero("entryTags"),
            ),
        )
    }

    private fun countsJson(counts: BackupCounts) = linkedMapOf(
        "entries" to counts.entries,
        "derivedTexts" to counts.derivedTexts,
        "marks" to counts.marks,
        "workspaces" to counts.workspaces,
        "nodes" to counts.nodes,
        "edges" to counts.edges,
        "embeddings" to counts.embeddings,
        "criterionWeights" to counts.criterionWeights,
        "cleanupActions" to counts.cleanupActions,
        "cleanupSnapshots" to counts.cleanupSnapshots,
        "noteChatMessages" to counts.noteChatMessages,
        "entryTags" to counts.entryTags,
    )
}
