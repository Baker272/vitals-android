package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/** Synthetic sample used by previews and screenshot tests only. */
internal val SampleInfo = InfoContent(
    title = "Steps",
    what = "The number of steps counted today.",
    source = "Samsung Health, read through Health Connect.",
    how = "Health Connect adds steps from every app and removes overlaps."
)

/**
 * Every component once, with synthetic data. The previews and the screenshot tests both render this, so a styling
 * change shows up in both. [wide] puts the metric cards side by side like the unfolded Today grid.
 */
@Composable
internal fun ComponentCatalogue(wide: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader("Today")
        val steps: @Composable (Modifier) -> Unit = {
            MetricCard("Steps", "8,214", SampleInfo, MetricStatus.InRange, "Usual for a Tue is 6,900 to 9,400", it)
        }
        val sleep: @Composable (Modifier) -> Unit = {
            MetricCard("Sleep", "7 h 42 min", SampleInfo, MetricStatus.AboveUsual, "A little above your usual range", it)
        }
        val weight: @Composable (Modifier) -> Unit = {
            MetricCard("Weight", "172.4", SampleInfo, MetricStatus.BelowUsual, "A little below your usual range", it, unit = "lb")
        }
        val oxygen: @Composable (Modifier) -> Unit = {
            MetricCard("Blood oxygen", "97", SampleInfo, MetricStatus.NoBaseline, "Needs 14 days of data", it, unit = "%")
        }
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                steps(Modifier.weight(1f))
                sleep(Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                weight(Modifier.weight(1f))
                oxygen(Modifier.weight(1f))
            }
        } else {
            steps(Modifier.fillMaxWidth())
            sleep(Modifier.fillMaxWidth())
            weight(Modifier.fillMaxWidth())
            oxygen(Modifier.fillMaxWidth())
        }
        StatRow("30 day average", "8,030")
        LastUpdatedStamp("6:42 AM", originText = "Samsung Health")
        LoadingPlaceholder(height = 48.dp)
        EmptyState("No weight yet", "Nothing has been shared into Health Connect.")
        ErrorState("Could not update", "Showing what was saved earlier.", actionLabel = "Try again", onAction = {})
    }
}

@Preview(name = "Cover 360", widthDp = 360, heightDp = 1500)
@Preview(name = "Cover 360 dark", widthDp = 360, heightDp = 1500, uiMode = 32)
@Preview(name = "Cover 360 200%", widthDp = 360, heightDp = 2800, fontScale = 2f)
@Composable
internal fun ComponentCatalogueCoverPreview() {
    VitalsTheme { Surface { ComponentCatalogue(wide = false) } }
}

@Preview(name = "Main 840", widthDp = 840, heightDp = 1000)
@Composable
internal fun ComponentCatalogueMainPreview() {
    VitalsTheme { Surface { ComponentCatalogue(wide = true) } }
}
