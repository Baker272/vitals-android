package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.motion.popIn
import dev.baker272.vitals.core.designsystem.theme.MetricHue
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme
import dev.baker272.vitals.core.designsystem.theme.cardBrush
import dev.baker272.vitals.core.designsystem.theme.heroBrush

/**
 * The big gradient block behind a screen's headline number, in the metric's own [hue] when given.
 * Text inside uses `onHero`, which this panel sets as the content color. Springs in once.
 */
@Composable
fun HeroPanel(modifier: Modifier = Modifier, hue: MetricHue? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().popIn(),
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent,
        contentColor = VitalsTheme.colors.onHero
    ) {
        Column(
            Modifier.background(hue?.cardBrush() ?: heroBrush()).padding(VitalsTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.xs),
            content = content
        )
    }
}

/** A rounded card that groups related rows under one section, so screens read as groups instead of a bare list. */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.padding(horizontal = VitalsTheme.spacing.lg, vertical = VitalsTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VitalsTheme.spacing.sm),
            content = content
        )
    }
}
