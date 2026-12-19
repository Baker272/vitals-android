package dev.baker272.vitals.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun strokeIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = addPathNodes(pathData),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        .build()

/** Navigation icons drawn as 1.8 dp strokes to match the Calm paper direction. */
object VitalsIcons {
    val Today: ImageVector = strokeIcon("Today", "M3 11l9-8 9 8v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z")
    val Sleep: ImageVector = strokeIcon("Sleep", "M20 14a8 8 0 1 1-10-10 6 6 0 0 0 10 10z")
    val Workouts: ImageVector = strokeIcon("Workouts", "M4 12h3l2-6 4 12 2-6h5")
    val Insights: ImageVector = strokeIcon("Insights", "M4 20V10M10 20V4M16 20v-8M21 20H2")
    val Settings: ImageVector = strokeIcon("Settings", "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z")
}
