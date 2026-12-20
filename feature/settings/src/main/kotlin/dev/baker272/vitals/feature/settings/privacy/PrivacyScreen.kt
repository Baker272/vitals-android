package dev.baker272.vitals.feature.settings.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.layout.PushedScreenScaffold
import dev.baker272.vitals.core.designsystem.layout.glassBarPadding
import dev.baker272.vitals.core.designsystem.layout.glassTopPadding
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.feature.settings.R

/**
 * Lists every kind of data the app reads, why, and that it stays on the phone. Opened from Health Connect's privacy
 * policy link and its permission usage screen, and from Settings.
 */
@Composable
fun PrivacyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    dataTypes: List<PrivacyDataType> = V01_PRIVACY_DATA_TYPES,
    samsungTypes: List<PrivacyDataType> = emptyList(),
    showSamsungHistory: Boolean = false
) {
    val withSamsung = samsungTypes.isNotEmpty()
    val spacing = VitalsTheme.spacing
    PushedScreenScaffold(onBack = onBack, modifier = modifier, title = stringResource(R.string.privacy_title)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .glassTopPadding()
                .glassBarPadding()
                .padding(horizontal = spacing.xl, vertical = spacing.lg)
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
            horizontalAlignment = Alignment.Start
        ) {
            Heading(stringResource(R.string.privacy_title), MaterialTheme.typography.headlineMedium)
            Body(stringResource(if (withSamsung) R.string.privacy_intro_samsung else R.string.privacy_intro))

            Heading(stringResource(R.string.privacy_reads_heading))
            Body(stringResource(R.string.privacy_reads_window))
            dataTypes.forEach { type ->
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(stringResource(type.titleRes), style = MaterialTheme.typography.titleSmall)
                    Body(stringResource(type.whyRes))
                }
            }

            if (samsungTypes.isNotEmpty()) {
                Heading(stringResource(R.string.privacy_samsung_heading))
                Body(stringResource(R.string.privacy_samsung_intro))
                samsungTypes.forEach { type ->
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(stringResource(type.titleRes), style = MaterialTheme.typography.titleSmall)
                        Body(stringResource(type.whyRes))
                    }
                }
            }

            if (withSamsung && showSamsungHistory) Body(stringResource(R.string.privacy_samsung_history))

            Heading(stringResource(R.string.privacy_stays_heading))
            Body(stringResource(R.string.privacy_stays_body))
            Body(stringResource(R.string.privacy_stored_body))

            Heading(stringResource(R.string.privacy_revoke_heading))
            Body(stringResource(if (withSamsung) R.string.privacy_revoke_body_samsung else R.string.privacy_revoke_body))

            Text(
                stringResource(R.string.privacy_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Heading(text: String, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleLarge) {
    Text(text, style = style, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Preview(name = "Cover display", widthDp = 360, heightDp = 780)
@Preview(name = "Main display", widthDp = 840, heightDp = 760)
@Composable
private fun PrivacyScreenPreview() {
    VitalsTheme { PrivacyScreen(onBack = {}) }
}
