package dev.baker272.vitals

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.data.healthconnect.isPermissionRationaleIntent
import dev.baker272.vitals.ui.VitalsApp

/** The single activity. Navigation between screens happens inside Compose. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Counts requests from Health Connect to show the privacy screen. Zero means none. */
    private var privacyRequest by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // After a rotation or fold change the same intent is delivered again, so only act on a fresh launch.
        if (savedInstanceState == null) noteIntent(intent)
        setContent {
            VitalsTheme {
                VitalsApp(privacyRequest = privacyRequest, onFinish = ::finish)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        noteIntent(intent)
    }

    private fun noteIntent(intent: Intent?) {
        if (isPermissionRationaleIntent(intent)) privacyRequest += 1
    }
}
