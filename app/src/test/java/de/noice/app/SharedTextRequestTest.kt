package de.noice.app

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Robolectric-Tests für das Share-Target (P46): Nur `ACTION_SEND` mit
 * nicht-leerem Klartext wird zum Inbox-Entwurf, alles andere verworfen.
 */
@RunWith(RobolectricTestRunner::class)
class SharedTextRequestTest {
    @Test
    fun `send intent with text yields trimmed text`() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "  Geteilte Notiz  ")
        }
        assertEquals("Geteilte Notiz", SharedTextRequest.extract(intent))
    }

    @Test
    fun `send intent without text yields null`() {
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain" }
        assertNull(SharedTextRequest.extract(intent))
    }

    @Test
    fun `send intent with blank text yields null`() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "   ")
        }
        assertNull(SharedTextRequest.extract(intent))
    }

    @Test
    fun `non send action yields null`() {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Text")
        }
        assertNull(SharedTextRequest.extract(intent))
        assertNull(SharedTextRequest.extract(null))
    }

    @Test
    fun `non text mime type yields null`() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_TEXT, "Text")
        }
        assertNull(SharedTextRequest.extract(intent))
    }
}
