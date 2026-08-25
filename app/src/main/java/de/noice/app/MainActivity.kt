package de.noice.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import de.noice.app.data.EntryKind
import de.noice.app.ui.NoiceApp
import de.noice.app.ui.theme.NoiceTheme

class MainActivity : ComponentActivity() {
    private val pendingCapture = mutableStateOf<EntryKind?>(null)
    private val pendingSharedText = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            NoiceTheme {
                NoiceApp(
                    initialCaptureKind = pendingCapture.value,
                    onInitialCaptureConsumed = {
                        pendingCapture.value = null
                        // Das Extra aus dem Intent entfernen, sonst wertet
                        // handleIntent nach einem Konfigurationswechsel
                        // denselben Startwunsch erneut aus (F38).
                        intent?.removeExtra(EXTRA_CAPTURE_KIND)
                    },
                    initialSharedText = pendingSharedText.value,
                    onInitialSharedTextConsumed = {
                        pendingSharedText.value = null
                        intent?.removeExtra(Intent.EXTRA_TEXT)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /**
     * Einzige Auswertestelle für eingehende Intents (onCreate und onNewIntent,
     * launchMode singleTop): Widget-/Kachel-Aufnahmewunsch und per „Teilen“
     * empfangener Text werden als einmalige Startwerte an die UI gereicht.
     */
    private fun handleIntent(intent: Intent?) {
        pendingCapture.value = CaptureLaunchRequest.parse(
            intent?.getStringExtra(EXTRA_CAPTURE_KIND),
        )
        pendingSharedText.value = SharedTextRequest.extract(intent)
    }

    companion object {
        const val EXTRA_CAPTURE_KIND = "de.noice.app.extra.CAPTURE_KIND"
    }
}

internal object CaptureLaunchRequest {
    fun parse(value: String?): EntryKind? = when (value) {
        EntryKind.INBOX.name -> EntryKind.INBOX
        EntryKind.DREAM.name -> EntryKind.DREAM
        else -> null
    }
}

/**
 * Wertet `ACTION_SEND`-Intents (Share-Target, P46) aus. Nur nicht-leerer
 * Klartext wird zum Inbox-Entwurf; alles andere wird ignoriert.
 */
internal object SharedTextRequest {
    fun extract(intent: Intent?): String? = intent
        ?.takeIf { it.action == Intent.ACTION_SEND }
        ?.takeIf { it.type?.startsWith("text/") == true }
        ?.getStringExtra(Intent.EXTRA_TEXT)
        ?.trim()
        ?.takeIf(String::isNotEmpty)
}
