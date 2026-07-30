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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingCapture.value = CaptureLaunchRequest.parse(intent.getStringExtra(EXTRA_CAPTURE_KIND))
        enableEdgeToEdge()
        setContent {
            NoiceTheme {
                NoiceApp(
                    initialCaptureKind = pendingCapture.value,
                    onInitialCaptureConsumed = { pendingCapture.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingCapture.value = CaptureLaunchRequest.parse(
            intent.getStringExtra(EXTRA_CAPTURE_KIND),
        )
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
