package de.noice.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class RecorderStateMachineTest {
    @Test
    fun `pause resume and stop are serialized transitions`() {
        val state = RecorderStateMachine()

        assertTrue(state.transition(RecorderState.IDLE, RecorderState.RECORDING))
        assertTrue(state.transition(RecorderState.RECORDING, RecorderState.PAUSED))
        assertFalse(state.transition(RecorderState.RECORDING, RecorderState.PAUSED))
        assertTrue(state.transition(RecorderState.PAUSED, RecorderState.RECORDING))
        assertEquals(RecorderState.RECORDING, state.stop())
        assertEquals(RecorderState.STOPPING, state.current())
    }

    @Test
    fun `recorder state survives java serialization`() {
        val bytes = ByteArrayOutputStream().also { target ->
            ObjectOutputStream(target).use { it.writeObject(RecorderState.PAUSED) }
        }.toByteArray()

        val restored = ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() }

        assertEquals(RecorderState.PAUSED, restored)
    }
}
