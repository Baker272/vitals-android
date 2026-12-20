package dev.baker272.vitals.feature.workouts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.model.WorkoutCategory

private val BADGE_SIZE = 40.dp
private val ICON_SIZE = 24.dp
private const val ICON_VIEWPORT = 24f
private const val STROKE_WIDTH = 1.8f

private fun stroke(name: String, pathData: String): ImageVector =
    ImageVector.Builder(name, ICON_SIZE, ICON_SIZE, ICON_VIEWPORT, ICON_VIEWPORT)
        .addPath(
            pathData = addPathNodes(pathData),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        .build()

/** Line icons for each workout kind, drawn as 1.8 strokes to match the navigation icons. */
internal fun WorkoutCategory.icon(): ImageVector = when (this) {
    WorkoutCategory.WALKING -> stroke(
        "walking",
        "M12.5 4.5a1.5 1.5 0 1 0 3.0 0a1.5 1.5 0 1 0 -3.0 0M13 8.5" +
            "l-2.5 3.5 2 2.5-1 5.5M10.5 12L8 15M13 8.5l3 3 2.5-.5" +
            "M12.5 14.5l3 3v3"
    )

    WorkoutCategory.RUNNING -> stroke(
        "running",
        "M13.5 4.5a1.5 1.5 0 1 0 3.0 0a1.5 1.5 0 1 0 -3.0 0M13.5 8.5" +
            "l-3.5 3 2.5 2.5-2.5 5.5M10 11.5L6.5 11M13.5 8.5l3.5 2.5 3 0" +
            "M12.5 14l3.5 1.5 1 4"
    )

    WorkoutCategory.CYCLING -> stroke(
        "cycling",
        "M2.5 16.5a3.5 3.5 0 1 0 7.0 0a3.5 3.5 0 1 0 -7.0 0M14.5 16.5" +
            "a3.5 3.5 0 1 0 7.0 0a3.5 3.5 0 1 0 -7.0 0M6 16.5L10 9h4.5" +
            "l3.5 7.5M10 9l2.5 7.5M14.5 9l1.5-2h2"
    )

    WorkoutCategory.SWIMMING -> stroke(
        "swimming",
        "M14.0 7a1.5 1.5 0 1 0 3.0 0a1.5 1.5 0 1 0 -3.0 0M5 12" +
            "l5-3 3.5 2.5M3 16c2 0 2-1.2 4.5-1.2S10 16 12 16" +
            "s2.5-1.2 4.5-1.2S19 16 21 16M3 20c2 0 2-1.2 4.5-1.2" +
            "S10 20 12 20s2.5-1.2 4.5-1.2S19 20 21 20"
    )

    WorkoutCategory.HIKING -> stroke("hiking", "M3 19L9.5 8l3.5 6 2-3 6 8z")

    WorkoutCategory.STRENGTH -> stroke("strength", "M6.5 7v10M3.5 10v4M17.5 7v10M20.5 10v4M6.5 12h11")

    WorkoutCategory.YOGA_AND_STRETCHING -> stroke(
        "yoga",
        "M10.5 5a1.5 1.5 0 1 0 3.0 0a1.5 1.5 0 1 0 -3.0 0M12 8.5V13M12 10.5L7 13.5M12 10.5l5 3M12 13l-5 5h10z"
    )

    WorkoutCategory.ELLIPTICAL_AND_ROWING -> stroke("elliptical", "M5 12a7 7 0 0 1 12-5M17 3v4h-4M19 12a7 7 0 0 1-12 5M7 21v-4h4")

    WorkoutCategory.SPORTS -> stroke(
        "sports",
        "M4 12a8 8 0 1 0 16 0a8 8 0 1 0 -16 0M4 12h16M12 4c3.5 3 3.5 13 0 16M12 4c-3.5 3-3.5 13 0 16"
    )

    WorkoutCategory.OTHER -> stroke("other", "M4 12h3l2-6 4 12 2-6h5")
}

/**
 * A round badge holding the kind's icon. The kind is always named in text next to it, so the badge is decorative and hidden
 * from accessibility services. Every kind shares one quiet tint for now: this function is the one place to switch to
 * per-category colors once the design system has them.
 */
@Composable
internal fun WorkoutCategoryBadge(category: WorkoutCategory, modifier: Modifier = Modifier, size: Dp = BADGE_SIZE) {
    val icon = remember(category) { category.icon() }
    Box(
        modifier
            .size(size)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
