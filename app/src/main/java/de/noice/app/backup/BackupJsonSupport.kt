package de.noice.app.backup

internal fun Map<String, Any?>.boolean(name: String): Boolean =
    this[name] as? Boolean ?: throw BackupValidationException("$name must be a boolean")
