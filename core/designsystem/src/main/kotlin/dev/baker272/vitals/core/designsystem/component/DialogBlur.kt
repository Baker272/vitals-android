package dev.baker272.vitals.core.designsystem.component

import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import dev.baker272.vitals.core.designsystem.layout.rememberGlassEnabled

private const val BLUR_BEHIND_PX = 48

/**
 * Frosts the app behind the surrounding dialog or sheet window. Call it inside the dialog's content. Does nothing when glass
 * is off (animations removed) or the device has cross-window blur disabled, where the normal dim scrim shows instead.
 */
@Composable
fun BlurBehindDialog() {
    val enabled = rememberGlassEnabled()
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect {
        if (enabled && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.setAttributes(window.attributes.apply { blurBehindRadius = BLUR_BEHIND_PX })
        }
    }
}
