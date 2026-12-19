package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.R
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/** Small label saying whether a value is in range or has drifted. Drift uses violet and words, never red. */
@Composable
fun StatusPill(status: MetricStatus, modifier: Modifier = Modifier) {
    val colors = VitalsTheme.colors
    val scheme = MaterialTheme.colorScheme
    val (container, content, label) = when (status) {
        MetricStatus.InRange -> Triple(colors.inRangeContainer, colors.onInRangeContainer, R.string.ds_status_in_range)
        MetricStatus.AboveUsual -> Triple(colors.driftContainer, colors.onDriftContainer, R.string.ds_status_above)
        MetricStatus.BelowUsual -> Triple(colors.driftContainer, colors.onDriftContainer, R.string.ds_status_below)
        MetricStatus.NoBaseline -> Triple(scheme.surfaceContainerHighest, scheme.onSurfaceVariant, R.string.ds_status_no_baseline)
    }
    Text(
        text = stringResource(label),
        style = MaterialTheme.typography.labelMedium,
        color = content,
        modifier = modifier.background(container, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp)
    )
}
