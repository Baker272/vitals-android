package dev.baker272.vitals.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** The hue each metric keeps on cards, charts and detail screens. Never red; drift is always violet. */
enum class MetricHue {
    STEPS,
    DISTANCE,
    HEART_RATE,
    SLEEP,
    BLOOD_OXYGEN,
    WORKOUTS,
    WEIGHT
}

/** Metric hues that read on light surfaces (3:1 or better against the card color). */
internal val LightHues: Map<MetricHue, Color> = mapOf(
    MetricHue.STEPS to Color(0xFF0B7F74),
    MetricHue.DISTANCE to Color(0xFF2F6FE0),
    MetricHue.HEART_RATE to Color(0xFFB05A00),
    MetricHue.SLEEP to Color(0xFF5B57D6),
    MetricHue.BLOOD_OXYGEN to Color(0xFF0A7F96),
    MetricHue.WORKOUTS to Color(0xFFC2367F),
    MetricHue.WEIGHT to Color(0xFF5F7A0E)
)

/** Metric hues that read on dark surfaces. */
internal val DarkHues: Map<MetricHue, Color> = mapOf(
    MetricHue.STEPS to Color(0xFF2BB3A0),
    MetricHue.DISTANCE to Color(0xFF5B9BFF),
    MetricHue.HEART_RATE to Color(0xFFF5A340),
    MetricHue.SLEEP to Color(0xFF8F8FFF),
    MetricHue.BLOOD_OXYGEN to Color(0xFF3CC8E0),
    MetricHue.WORKOUTS to Color(0xFFF07AB8),
    MetricHue.WEIGHT to Color(0xFFA6C94A)
)

/** Distinct colors for slices of one chart (parts of the day, heart rate zones), in order of use. */
internal val LightCategorical = listOf(Color(0xFFB05A00), Color(0xFF0B7F74), Color(0xFF5B57D6), Color(0xFF2F6FE0), Color(0xFFC2367F))

/** Dark counterpart of [LightCategorical]. */
internal val DarkCategorical = listOf(Color(0xFFF5A340), Color(0xFF2BB3A0), Color(0xFF8F8FFF), Color(0xFF5B9BFF), Color(0xFFF07AB8))

private const val CARD_DEEPEN = 0.32f

/** The solid color of a card filled with [MetricHue]. White text on it keeps 4.5:1 in every theme. */
internal fun MetricHue.cardBase(): Color = LightHues.getValue(this)

/** The gradient of a card filled with this hue: the hue deepening toward its lower corner. Text on it uses `onHero`. */
fun MetricHue.cardBrush(): Brush = Brush.linearGradient(listOf(cardBase(), lerp(cardBase(), Color.Black, CARD_DEEPEN)))

/** The colors of the sleep stages on the Sleep screen and its timeline. Each is distinct from the others and never red. */
enum class SleepStageHue {
    AWAKE,
    REM,
    LIGHT,
    DEEP
}

internal val LightStages: Map<SleepStageHue, Color> = mapOf(
    SleepStageHue.AWAKE to Color(0xFFB05A00),
    SleepStageHue.REM to Color(0xFF0A7F96),
    SleepStageHue.LIGHT to Color(0xFF8A87E8),
    SleepStageHue.DEEP to Color(0xFF4A46C0)
)

internal val DarkStages: Map<SleepStageHue, Color> = mapOf(
    SleepStageHue.AWAKE to Color(0xFFF5A340),
    SleepStageHue.REM to Color(0xFF3CC8E0),
    SleepStageHue.LIGHT to Color(0xFFA7A7FF),
    SleepStageHue.DEEP to Color(0xFF6F6CF0)
)
