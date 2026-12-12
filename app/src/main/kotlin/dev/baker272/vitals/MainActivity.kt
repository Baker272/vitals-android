package dev.baker272.vitals

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.ui.FoundationScreen

/** The single activity. Navigation between screens happens inside Compose. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            VitalsTheme {
                FoundationScreen(versionName = BuildConfig.VERSION_NAME)
            }
        }
    }
}
