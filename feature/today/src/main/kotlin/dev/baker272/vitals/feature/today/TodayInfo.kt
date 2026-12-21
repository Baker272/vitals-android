package dev.baker272.vitals.feature.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

private val COMBINED_TOTALS = setOf(TodayCardId.STEPS, TodayCardId.DISTANCE)

private val SAMSUNG_ONLY = setOf(
    TodayCardId.ENERGY_SCORE,
    TodayCardId.SLEEP_SCORE,
    TodayCardId.SKIN_TEMPERATURE,
    TodayCardId.ACTIVE_TIME,
    TodayCardId.FLOORS_CLIMBED
)

@Composable
internal fun InfoButton(onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.primary) {
    val label = stringResource(R.string.info_button)
    Box(
        modifier =
            Modifier
                .sizeIn(minWidth = VitalsTheme.spacing.minTouchTarget, minHeight = VitalsTheme.spacing.minTouchTarget)
                .clickable(onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Text("?", style = MaterialTheme.typography.titleMedium, color = tint)
    }
}

@Composable
internal fun InfoDialog(card: TodayCard, title: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.info_close)) }
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm)) {
                Text(stringResource(card.id.infoRes()), style = MaterialTheme.typography.bodyMedium)
                Text(sourceText(card), style = MaterialTheme.typography.bodyMedium)
                card.drift?.let { drift ->
                    Text(
                        drift.usual?.let { stringResource(R.string.info_usual, it, drift.windowDays) }
                            ?: stringResource(R.string.info_usual_learning),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    )
}

@Composable
internal fun sourceText(card: TodayCard): String = when {
    card.source != null -> stringResource(R.string.info_source, card.source)
    card.target is OpenTarget.Metric && card.id in COMBINED_TOTALS -> stringResource(R.string.info_source_combined)
    card.id in SAMSUNG_ONLY -> stringResource(R.string.info_source_none_samsung)
    else -> stringResource(R.string.info_source_none)
}
