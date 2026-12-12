package dev.baker272.vitals.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.R
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/**
 * Placeholder shown by the 0.0.x foundation builds. It proves the build, install and
 * theme path, and is replaced by the navigation host once W2 and W4 land.
 */
@Composable
fun FoundationScreen(versionName: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = stringResource(R.string.foundation_title), style = MaterialTheme.typography.headlineMedium)
            Text(text = stringResource(R.string.foundation_body), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.foundation_version, versionName),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(name = "Cover display", widthDp = 360, heightDp = 780)
@Preview(name = "Main display", widthDp = 840, heightDp = 760)
@Composable
private fun FoundationScreenPreview() {
    VitalsTheme {
        FoundationScreen(versionName = "0.0.1")
    }
}
