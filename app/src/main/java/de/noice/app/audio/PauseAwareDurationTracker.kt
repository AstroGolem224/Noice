package de.noice.app.audio

import de.noice.app.time.AppClock

/**
 * Buchhaltung der aktiven Aufnahmedauer (F30): Pausen werden herausgerechnet,
 * `stop()` aus pausiertem Zustand addiert nichts. Thread-sicher; wird von
 * [Recorder] genutzt und ist damit ohne AudioRecord JVM-testbar.
 */
internal class PauseAwareDurationTracker(private val clock: AppClock) {
    private val lock = Any()
    private var startedAt = 0L
    private var accumulatedMs = 0L
    private var running = false

    /** Setzt die Buchhaltung zurück und startet eine neue Aufnahme. */
    fun start() = synchronized(lock) {
        startedAt = clock.nowMillis()
        accumulatedMs = 0L
        running = true
    }

    /** Pausiert die Zählung; ein doppeltes pause() ist ein No-op. */
    fun pause() = synchronized(lock) {
        if (!running) return
        accumulatedMs += clock.nowMillis() - startedAt
        running = false
    }

    /** Setzt die Zählung nach einer Pause fort; ohne Pause ein No-op. */
    fun resume() = synchronized(lock) {
        if (running) return
        startedAt = clock.nowMillis()
        running = true
    }

    /** Beendet die Zählung; aus pausiertem Zustand wird nichts mehr addiert. */
    fun stop() = synchronized(lock) {
        if (running) {
            accumulatedMs += clock.nowMillis() - startedAt
            running = false
        }
    }

    /** Aktive Aufnahmedauer inklusive einer laufenden (nicht pausierten) Strecke. */
    fun activeDurationMs(now: Long = clock.nowMillis()): Long = synchronized(lock) {
        accumulatedMs + if (running) now - startedAt else 0L
    }
}
