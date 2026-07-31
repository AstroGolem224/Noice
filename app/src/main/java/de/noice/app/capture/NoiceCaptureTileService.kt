package de.noice.app.capture

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import de.noice.app.MainActivity
import de.noice.app.data.EntryKind

/**
 * Quick-Settings-Kachel (P46): Öffnet sichtbar die normale Aufnahme in der
 * MainActivity. Bewusst keine Hintergrund-Mikrofonaufnahme aus dem Tile
 * heraus – konsistent zur Widget-Entscheidung beginnt die Aufnahme erst in
 * der geöffneten App.
 */
class NoiceCaptureTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            // Nur ein Einstiegspunkt, kein Umschalter: Die Kachel bleibt
            // inaktiv und dient ausschließlich als Startknopf.
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated") // Intent-Variante nur bis API 33.
    override fun onClick() {
        super.onClick()
        val intent = tileCaptureIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private companion object {
        const val REQUEST_CODE = 20
    }
}

/** Intent der Kachel: sichtbarer Start der MainActivity mit normalem Aufnahmewunsch. */
internal fun tileCaptureIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(MainActivity.EXTRA_CAPTURE_KIND, EntryKind.INBOX.name)
    }
