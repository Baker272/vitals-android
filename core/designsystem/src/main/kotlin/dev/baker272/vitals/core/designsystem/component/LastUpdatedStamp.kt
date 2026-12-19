package dev.baker272.vitals.core.designsystem.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.baker272.vitals.core.designsystem.R

/**
 * "Updated 6:42 AM · Samsung Health". [updatedText] is already formatted for humans. [originText] names the app that
 * wrote the data, never a device.
 */
@Composable
fun LastUpdatedStamp(updatedText: String, modifier: Modifier = Modifier, originText: String? = null) {
    val text = if (originText == null) {
        stringResource(R.string.ds_last_updated, updatedText)
    } else {
        stringResource(R.string.ds_last_updated_source, updatedText, originText)
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}
