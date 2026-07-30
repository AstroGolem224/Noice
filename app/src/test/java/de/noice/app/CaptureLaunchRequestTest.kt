package de.noice.app

import de.noice.app.data.EntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureLaunchRequestTest {
    @Test
    fun `accepts only widget capture kinds`() {
        assertEquals(EntryKind.INBOX, CaptureLaunchRequest.parse("INBOX"))
        assertEquals(EntryKind.DREAM, CaptureLaunchRequest.parse("DREAM"))
        assertNull(CaptureLaunchRequest.parse("TASK"))
        assertNull(CaptureLaunchRequest.parse(null))
    }
}
