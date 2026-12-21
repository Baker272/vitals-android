package dev.baker272.vitals.feature.workouts

import dev.baker272.vitals.core.charts.HeartRateTrace
import dev.baker272.vitals.core.charts.ZoneBreakdown
import dev.baker272.vitals.core.model.HeartRateBands
import dev.baker272.vitals.core.model.HeartRateBucket
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
import java.time.Duration

/** Synthetic workouts for screenshot tests. Values are round and unrealistic on purpose. */
internal object WorkoutsScreenshotFixture {
    private fun row(id: String, category: WorkoutCategory, startedAt: String, duration: String, distance: String?) =
        WorkoutRow(id, category, null, startedAt, duration, distance)

    private val selected = WorkoutDetail(
        id = "a",
        category = WorkoutCategory.RUNNING,
        title = null,
        dayText = "Tue 8 Dec",
        timeRange = "6:00 pm to 6:30 pm",
        duration = "30 min",
        stats = listOf(
            WorkoutStat(WorkoutStatKind.DISTANCE, "3.11 mi"),
            WorkoutStat(WorkoutStatKind.PACE, "9:39 /mi"),
            WorkoutStat(WorkoutStatKind.ACTIVE_CALORIES, "300 kcal"),
            WorkoutStat(WorkoutStatKind.AVERAGE_HEART_RATE, "120 bpm"),
            WorkoutStat(WorkoutStatKind.MAX_HEART_RATE, "150 bpm")
        ),
        comparison = WorkoutComparison(ComparisonDirection.LONGER, "4 min", "26 min"),
        source = "Samsung Health, recorded during a session"
    )

    private val days = listOf(
        WorkoutDay(
            DayLabel.TODAY,
            "Tue 8 Dec",
            listOf(
                row("a", WorkoutCategory.RUNNING, "6:00 pm", "30 min", "3.11 mi"),
                row("b", WorkoutCategory.WALKING, "8:00 am", "15 min", "0.75 mi")
            )
        ),
        WorkoutDay(DayLabel.YESTERDAY, "Mon 7 Dec", listOf(row("c", WorkoutCategory.STRENGTH, "7:15 am", "45 min", null))),
        WorkoutDay(DayLabel.DATE, "Fri 4 Dec", listOf(row("d", WorkoutCategory.CYCLING, "5:30 pm", "1 h 10 min", "12.40 mi")))
    )

    /** The list with no workout opened. */
    val list = WorkoutsUiState.Ready(days, selected, detailOpen = false, updatedText = "5 min ago")

    /** The list with the first workout opened. */
    val detail = list.copy(detailOpen = true)

    /** A synthetic 30 minute heart rate curve with a gap of a minute and a half in the middle. */
    private fun heartRate(maxHeartRate: Double?): WorkoutHeartRate {
        val points = (0..SYNTHETIC_STEPS).filter { it !in GAP_STEPS }.map { step ->
            WorkoutHeartRatePoint(
                Duration.ofSeconds(step * STEP_SECONDS),
                SYNTHETIC_BASE + SYNTHETIC_SWING * Math.sin(step / SYNTHETIC_PERIOD)
            )
        }
        val buckets = points.map { HeartRateBucket((it.bpm / 5).toInt() * 5, STEP_SECONDS) }
        val bands = HeartRateBands.split(buckets, maxHeartRate)
        return WorkoutHeartRate(HeartRateTrace.of(points), ZoneBreakdown.fromBands(bands), byZones = maxHeartRate != null)
    }

    private const val SYNTHETIC_STEPS = 180L
    private const val STEP_SECONDS = 10L
    private val GAP_STEPS = 80..89
    private const val SYNTHETIC_BASE = 130.0
    private const val SYNTHETIC_SWING = 30.0
    private const val SYNTHETIC_PERIOD = 12.0

    /** The first workout opened with a heart rate chart and plain bpm bands. */
    val detailWithHeartRate = detail.copy(selected = selected.copy(heartRate = heartRate(null)))

    /** The same with Zone 1 to 5, as when the owner has set a max heart rate. */
    val detailWithZones = detail.copy(selected = selected.copy(heartRate = heartRate(MAX_HEART_RATE)))

    private const val MAX_HEART_RATE = 190.0
}
