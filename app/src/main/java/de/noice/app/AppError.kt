package de.noice.app

/**
 * Typed application errors. Services throw [AppErrorException] instead of ad-hoc
 * `require`/`check`/`error` calls; the UI keeps showing [AppErrorException.message]
 * (German, user-facing) and can additionally branch on the typed [AppError].
 */
sealed interface AppError {
    val message: String

    data object ModelMissing : AppError {
        override val message: String = "Gemma 4 E2B ist nicht installiert."
    }

    data object GenerationTimeout : AppError {
        override val message: String =
            "Gemma hat innerhalb von 60 Sekunden nicht geantwortet. " +
                "Bitte versuche es erneut oder formuliere die Frage kürzer."
    }

    data object LowMemory : AppError {
        override val message: String =
            "Auf diesem Gerät steht nicht genug Arbeitsspeicher für Gemma 4 zur Verfügung. " +
                "Bitte schließe andere Apps und versuche es erneut oder nutze ein Cloud-Modell."
    }

    data class NetworkFailure(val httpStatus: Int?) : AppError {
        override val message: String = httpStatus
            ?.let { "Der Server antwortet mit HTTP $it." }
            ?: "Die Verbindung zum Server ist fehlgeschlagen."
    }

    data object EmptyAnswer : AppError {
        override val message: String = "Das Modell hat keine Antwort erzeugt."
    }

    data class ValidationFailed(val detail: String) : AppError {
        override val message: String get() = detail
    }

    data class BackupInvalid(val reason: String) : AppError {
        override val message: String get() = reason
    }
}

class AppErrorException(
    val error: AppError,
    override val message: String = error.message,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)
