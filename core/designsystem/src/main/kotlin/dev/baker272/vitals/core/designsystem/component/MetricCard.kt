package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/**
 * Summary card for one metric on Today. [value] is already formatted for humans, for example "7 h 42 min".
 * [trend] is an optional slot for a small sparkline. [supporting] says where the value sits against the usual range.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MetricCard(
    title: String,
    value: String,
    info: InfoContent,
    status: MetricStatus,
    supporting: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    onClick: (() -> Unit)? = null,
    trend: @Composable () -> Unit = {}
) {
    val spacing = VitalsTheme.spacing
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(spacing.lg), verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                InfoBubble(info)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(value, style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
                if (unit != null) {
                    Text(
                        unit,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(status)
                trend()
            }
            Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val semanticsModifier = modifier.semantics(mergeDescendants = false) {
        contentDescription = listOfNotNull(title, value, unit, supporting).joinToString(", ")
    }
    if (onClick != null) {
        Card(onClick, semanticsModifier, shape = MaterialTheme.shapes.large, colors = colors, border = border) { body() }
    } else {
        Card(semanticsModifier, shape = MaterialTheme.shapes.large, colors = colors, border = border) { body() }
    }
}
