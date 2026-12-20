package dev.baker272.vitals.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.baker272.vitals.core.designsystem.theme.VitalsTheme

/**
 * Pictogram for one kind of workout. Features map their own workout category onto a glyph, which keeps the design
 * system free of domain types. Each glyph has a stable tint from the categorical palette, never a red.
 */
enum class WorkoutGlyph(internal val strokes: List<String>) {
    WALKING(listOf("M13,4.5m-1.5,0a1.5,1.5 0 1,0 3,0a1.5,1.5 0 1,0 -3,0", "M13,8L11,13L13,16L12,21", "M11,13L8,12", "M13,9L16,12")),
    RUNNING(listOf("M15,4.5m-1.5,0a1.5,1.5 0 1,0 3,0a1.5,1.5 0 1,0 -3,0", "M14,8L11,12L14,15L12,21", "M11,12L7,12", "M14,9L18,10")),
    CYCLING(
        listOf(
            "M6,17m-3,0a3,3 0 1,0 6,0a3,3 0 1,0 -6,0",
            "M18,17m-3,0a3,3 0 1,0 6,0a3,3 0 1,0 -6,0",
            "M6,17L10,9L15,9L18,17",
            "M10,9L12,17"
        )
    ),
    SWIMMING(listOf("M3,17Q5,15 7,17T11,17T15,17T19,17T21,17", "M3,21Q5,19 7,21T11,21T15,21T19,21T21,21", "M7,13L12,9L17,12")),
    HIKING(listOf("M3,20L9,8L13,14L16,10L21,20Z")),
    STRENGTH(listOf("M3,10L3,14", "M6,8L6,16", "M18,8L18,16", "M21,10L21,14", "M6,12L18,12")),
    YOGA_AND_STRETCHING(
        listOf("M12,5m-1.5,0a1.5,1.5 0 1,0 3,0a1.5,1.5 0 1,0 -3,0", "M12,8L12,14", "M5,10L12,12L19,10", "M12,14L8,20", "M12,14L16,20")
    ),
    ELLIPTICAL_AND_ROWING(listOf("M3,15L8,15L12,10L16,15L21,15", "M12,10L12,5", "M3,19L21,19")),
    SPORTS(listOf("M12,12m-8,0a8,8 0 1,0 16,0a8,8 0 1,0 -16,0", "M4,12L20,12", "M12,4Q8,12 12,20", "M12,4Q16,12 12,20")),
    OTHER(listOf("M12,12m-8,0a8,8 0 1,0 16,0a8,8 0 1,0 -16,0", "M8,12L16,12", "M12,8L12,16"));

    internal val vector: ImageVector by lazy {
        ImageVector.Builder("WorkoutGlyph$name", 24.dp, 24.dp, 24f, 24f).apply {
            strokes.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()
    }

    /** Tint for this glyph, from the categorical palette so it holds AA contrast on cards in every theme. */
    @Composable
    fun tint(): Color {
        val palette = VitalsTheme.colors.categorical
        return palette[ordinal % palette.size]
    }
}

/** Draws [glyph] in its own tint, or in [tint] when given. Decorative: the row text already names the workout. */
@Composable
fun WorkoutGlyphIcon(glyph: WorkoutGlyph, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = glyph.tint()) {
    Icon(glyph.vector, contentDescription = null, modifier = modifier.size(size), tint = tint)
}
