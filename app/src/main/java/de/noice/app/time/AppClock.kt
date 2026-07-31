package de.noice.app.time

import android.os.SystemClock

/**
 * Injizierbare Zeitquelle. Produktiv [SYSTEM], in Tests eine Fake-
 * Implementierung – ersetzt verstreute `System.currentTimeMillis()`- und
 * `SystemClock.elapsedRealtime()`-Aufrufe.
 */
interface AppClock {
    fun nowMillis(): Long
    fun elapsedRealtime(): Long

    companion object {
        val SYSTEM: AppClock = object : AppClock {
            override fun nowMillis(): Long = System.currentTimeMillis()
            override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
        }
    }
}
