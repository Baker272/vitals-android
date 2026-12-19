package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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

@Preview(name = "Cover 360", widthDp = 360, heightDp = 900)
@Preview(name = "Cover 360 dark", widthDp = 360, heightDp = 900, uiMode = 32)
@Preview(name = "Cover 360 200%", widthDp = 360, heightDp = 1400, fontScale = 2f)
@Preview(name = "Main 840", widthDp = 840, heightDp = 760)
@Composable
internal fun ComponentCataloguePreview() {
    VitalsTheme {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader("Today")
                MetricCard("Steps", "8,214", SampleInfo, MetricStatus.InRange, "Usual for a Tue is 6,900 to 9,400")
                MetricCard("Sleep", "7 h 42 min", SampleInfo, MetricStatus.AboveUsual, "A little above your usual range")
                StatRow("30 day average", "8,030")
                LastUpdatedStamp("6:42 AM", originText = "Samsung Health")
                LoadingPlaceholder(height = 48.dp)
                EmptyState("No weight yet", "Nothing has been shared into Health Connect.")
                ErrorState("Could not update", "Showing what was saved earlier.", actionLabel = "Try again", onAction = {})
            }
        }
    }
}
