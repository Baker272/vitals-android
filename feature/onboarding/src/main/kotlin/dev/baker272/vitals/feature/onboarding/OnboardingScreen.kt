package dev.baker272.vitals.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.component.EmptyState
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

private val TYPE_LABELS =
    listOf(
        R.string.onboarding_type_steps,
        R.string.onboarding_type_distance,
        R.string.onboarding_type_heart_rate,
        R.string.onboarding_type_oxygen,
        R.string.onboarding_type_sleep,
        R.string.onboarding_type_weight,
        R.string.onboarding_type_exercise
    )

private val MAX_CONTENT_WIDTH = 560.dp

/**
 * The onboarding gate's screens. Stateless so previews and screenshot tests can show every state. [OnboardingUiState.Checking]
 * and [OnboardingUiState.Done] draw nothing here.
 */
@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onContinue: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onUpdate: () -> Unit,
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            when (state) {
                OnboardingUiState.Welcome -> Welcome(onContinue, onOpenPrivacy)

                OnboardingUiState.UpdateRequired ->
                    Message(R.string.onboarding_update_title, R.string.onboarding_update_body, R.string.onboarding_update_action, onUpdate)

                OnboardingUiState.Unavailable ->
                    Message(
                        R.string.onboarding_unavailable_title,
                        R.string.onboarding_unavailable_body,
                        R.string.onboarding_check_again,
                        onCheckAgain
                    )

                OnboardingUiState.Checking, OnboardingUiState.Done -> Unit
            }
        }
    }
}

@Composable
private fun Message(titleRes: Int, bodyRes: Int, actionRes: Int, onAction: () -> Unit) {
    EmptyState(
        title = stringResource(titleRes),
        body = stringResource(bodyRes),
        modifier = Modifier.widthIn(max = MAX_CONTENT_WIDTH),
        actionLabel = stringResource(actionRes),
        onAction = onAction
    )
}

@Composable
private fun Welcome(onContinue: () -> Unit, onOpenPrivacy: () -> Unit) {
    Column(
        Modifier.widthIn(max = MAX_CONTENT_WIDTH).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            stringResource(R.string.onboarding_welcome_title),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.semantics { heading() }
        )
        Text(stringResource(R.string.onboarding_welcome_intro), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TYPE_LABELS.forEach { label ->
                Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Text(
            stringResource(R.string.onboarding_local_only),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            stringResource(R.string.onboarding_choose),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onOpenPrivacy, Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.onboarding_privacy_link))
        }
        Button(onClick = onContinue, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.onboarding_continue))
        }
    }
}

@Preview(name = "Cover", widthDp = 360, heightDp = 780)
@Preview(name = "Main", widthDp = 840, heightDp = 760)
@Composable
private fun WelcomePreview() {
    VitalsTheme { OnboardingScreen(OnboardingUiState.Welcome, {}, {}, {}, {}) }
}
