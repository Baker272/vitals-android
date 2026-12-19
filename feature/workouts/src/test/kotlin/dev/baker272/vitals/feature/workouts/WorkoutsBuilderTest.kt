package dev.baker272.vitals.feature.workouts

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Test

class WorkoutsBuilderTest {
    private val today = LocalDate.of(2030, 1, 31)
    private val offset = ZoneOffset.UTC
    private val builder = WorkoutsBuilder(today, ValueText(UnitSystem.US, Locale.US), Locale.US)

    private fun workout(
        id: String,
        day: LocalDate,
        hour: Int = 18,
        distance: Double? = 5000.0,
        averageHeartRate: Double? = 120.0
    ): WorkoutSession {
        val start = day.atTime(hour, 0).toInstant(offset)
        return WorkoutSession(
            sourceId = id,
            category = WorkoutCategory.RUNNING,
            sourceExerciseType = 0,
            start = RecordTime(start, offset),
            end = RecordTime(start.plus(Duration.ofMinutes(30)), offset),
            origin = DataOrigin("com.example.synthetic.app"),
            distanceMeters = distance,
            activeKilocalories = 300.0,
            averageHeartRate = averageHeartRate
        )
    }

    private fun ready(state: WorkoutsUiState) = state as WorkoutsUiState.Ready

    @Test
    fun `no workouts is an empty state`() {
        assertThat(builder.build(emptyList(), null, "")).isEqualTo(WorkoutsUiState.Empty)
    }

    @Test
    fun `workouts group by day with today and yesterday labelled`() {
        val state = ready(
            builder.build(
                listOf(workout("a", today, 18), workout("b", today, 8), workout("c", today.minusDays(1)), workout("d", today.minusDays(5))),
                null,
                ""
            )
        )
        assertThat(state.days.map { it.label }).containsExactly(DayLabel.TODAY, DayLabel.YESTERDAY, DayLabel.DATE).inOrder()
        assertThat(state.days.first().workouts.map { it.id }).containsExactly("a", "b").inOrder()
        assertThat(state.days.last().dateText).isEqualTo("Sat 26 Jan")
    }

    @Test
    fun `rows show start time, duration and distance in miles`() {
        val row = ready(builder.build(listOf(workout("a", today)), null, "")).days.single().workouts.single()
        assertThat(row.startedAt).isEqualTo("6:00 pm")
        assertThat(row.duration).isEqualTo("30 min")
        assertThat(row.distance).isEqualTo("3.11 mi")
    }

    @Test
    fun `the newest workout is selected until one is opened`() {
        val list = listOf(workout("new", today), workout("old", today.minusDays(2)))
        val none = ready(builder.build(list, null, ""))
        assertThat(none.selected.id).isEqualTo("new")
        assertThat(none.detailOpen).isFalse()
        val opened = ready(builder.build(list, "old", ""))
        assertThat(opened.selected.id).isEqualTo("old")
        assertThat(opened.detailOpen).isTrue()
    }

    @Test
    fun `an unknown selection falls back to the newest and stays on the list`() {
        val state = ready(builder.build(listOf(workout("new", today)), "gone", ""))
        assertThat(state.selected.id).isEqualTo("new")
        assertThat(state.detailOpen).isFalse()
    }

    @Test
    fun `detail lists only the figures the source wrote`() {
        val full = ready(builder.build(listOf(workout("a", today)), "a", "")).selected
        assertThat(full.stats.map { it.kind }).containsExactly(
            WorkoutStatKind.DISTANCE,
            WorkoutStatKind.ACTIVE_CALORIES,
            WorkoutStatKind.AVERAGE_HEART_RATE
        ).inOrder()
        val sparse = ready(builder.build(listOf(workout("b", today, distance = null, averageHeartRate = null)), "b", "")).selected
        assertThat(sparse.stats.map { it.kind }).containsExactly(WorkoutStatKind.ACTIVE_CALORIES)
    }

    @Test
    fun `detail gives the time range and names the writing app`() {
        val detail = ready(builder.build(listOf(workout("a", today)), "a", "")).selected
        assertThat(detail.timeRange).isEqualTo("6:00 pm to 6:30 pm")
        assertThat(detail.dayText).isEqualTo("Thu 31 Jan")
        assertThat(detail.source).isEqualTo("another app")
    }
}
