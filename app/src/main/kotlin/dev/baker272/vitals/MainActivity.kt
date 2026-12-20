package dev.baker272.vitals

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.baker272.vitals.core.common.ThemeMode
import dev.baker272.vitals.core.common.ThemePalette
import dev.baker272.vitals.core.datastore.AppearanceStore
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.data.healthconnect.isPermissionRationaleIntent
import dev.baker272.vitals.ui.AppLockGate
import dev.baker272.vitals.ui.VitalsApp
import javax.inject.Inject
import kotlinx.coroutines.launch

/** The single activity. Navigation between screens happens inside Compose. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var settings: SettingsStore

    @Inject lateinit var appearance: AppearanceStore

    /** Counts requests from Health Connect to show the privacy screen. Zero means none. */
    private var privacyRequest by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // After a rotation or fold change the same intent is delivered again, so only act on a fresh launch.
        if (savedInstanceState == null) noteIntent(intent)
        // Keep the recent-apps preview blank until the lock setting is known, and whenever the lock is on.
        setRecentsScreenshotEnabled(false)
        lifecycleScope.launch { settings.appLockEnabled.collect { setRecentsScreenshotEnabled(!it) } }
        setContent {
            val mode by appearance.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            val palette by appearance.themePalette.collectAsState(initial = ThemePalette.CALM_PAPER)
            val dark =
                when (mode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            DisposableEffect(dark) {
                // Bar icons follow the app's own light or dark choice, not only the system setting.
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                )
                onDispose {}
            }
            VitalsTheme(darkTheme = dark, palette = palette) {
                val lockEnabled by settings.appLockEnabled.collectAsState(initial = null)
                AppLockGate(lockEnabled, ::authenticate, ::isChangingConfigurations) {
                    VitalsApp(privacyRequest = privacyRequest, onFinish = ::finish, onDataDeleted = ::restartFresh)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        noteIntent(intent)
    }

    /** Starts a new instance so every screen and ViewModel reads the emptied stores, as on a fresh install. */
    private fun restartFresh() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun authenticate(onResult: (Boolean) -> Unit) {
        val authenticators = BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            // No usable screen lock any more. Opening is safer than locking the owner out of their own app.
            onResult(true)
            return
        }
        val prompt =
            BiometricPrompt(
                this,
                ContextCompat.getMainExecutor(this),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
                }
            )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle(
                getString(R.string.lock_prompt_title)
            ).setAllowedAuthenticators(authenticators).build()
        )
    }

    private fun noteIntent(intent: Intent?) {
        if (isPermissionRationaleIntent(intent)) privacyRequest += 1
    }
}
