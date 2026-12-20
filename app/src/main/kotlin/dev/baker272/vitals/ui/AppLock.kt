package dev.baker272.vitals.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.baker272.vitals.R
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/**
 * Guards [content] with the system biometric prompt when [lockEnabled] is true. [lockEnabled] is null while the setting loads,
 * and nothing is shown until it is known so locked content never flashes. The app relocks each time it leaves the screen,
 * but not for a rotation or fold change ([isChangingConfigurations]).
 *
 * [authenticate] shows the prompt and reports whether the owner passed. It reports true when the phone can no longer
 * authenticate at all, so a removed screen lock never locks the owner out of their own app.
 */
@Composable
fun AppLockGate(
    lockEnabled: Boolean?,
    authenticate: (onResult: (Boolean) -> Unit) -> Unit,
    isChangingConfigurations: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var unlocked by rememberSaveable { mutableStateOf(false) }
    // Not saved: a recreated activity loses the prompt's callback, so a restored true would leave the Unlock button dead.
    var prompting by remember { mutableStateOf(false) }
    val request: () -> Unit = {
        if (!prompting) {
            prompting = true
            authenticate { passed ->
                prompting = false
                if (passed) unlocked = true
            }
        }
    }
    // Keyed on the setting only. Keying on [unlocked] disposed the effect the moment a prompt passed, and its pause
    // callback then relocked the app at once, which looped the prompt forever.
    LifecycleResumeEffect(lockEnabled) {
        if (lockEnabled == true && !unlocked) request()
        onPauseOrDispose { if (lockEnabled == true && !isChangingConfigurations()) unlocked = false }
    }
    when {
        lockEnabled == null -> Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        !lockEnabled || unlocked -> content()
        else -> LockScreen(onUnlock = request, modifier = modifier)
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(VitalsTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.md, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.lock_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onUnlock, modifier = Modifier.heightIn(min = VitalsTheme.spacing.minTouchTarget)) {
                Text(stringResource(R.string.lock_unlock))
            }
        }
    }
}
