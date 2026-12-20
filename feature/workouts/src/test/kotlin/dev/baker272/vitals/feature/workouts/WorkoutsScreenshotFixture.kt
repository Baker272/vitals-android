package dev.baker272.vitals.feature.workouts

import dev.baker272.vitals.core.model.WorkoutCategory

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
}
