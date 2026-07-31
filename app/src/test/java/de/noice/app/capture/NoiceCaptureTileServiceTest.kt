package de.noice.app.capture

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import de.noice.app.MainActivity
import de.noice.app.data.EntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Robolectric-Test für die Quick-Settings-Kachel (P46): Der Tile-Intent muss
 * die MainActivity sichtbar mit einer normalen Aufnahme starten – kein
 * Hintergrund-Service, konsistent zur Widget-Entscheidung.
 */
@RunWith(RobolectricTestRunner::class)
class NoiceCaptureTileServiceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `tile intent opens main activity with normal capture request`() {
        val intent = tileCaptureIntent(context)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(
            EntryKind.INBOX.name,
            intent.getStringExtra(MainActivity.EXTRA_CAPTURE_KIND),
        )
    }

    @Test
    fun `tile intent starts the activity visibly in a fresh task`() {
        val intent = tileCaptureIntent(context)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
    }
}
