package dev.baker272.vitals.feature.workouts

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutHeartRatePoint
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
            WorkoutStatKind.PACE,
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

    /** A run from [workout] reshaped to [category] and [minutes] long. */
    private fun shaped(
        id: String,
        day: LocalDate,
        category: WorkoutCategory = WorkoutCategory.RUNNING,
        minutes: Long = 30,
        distance: Double? = 5000.0
    ): WorkoutSession {
        val base = workout(id, day, distance = distance)
        return base.copy(category = category, end = base.start.copy(instant = base.start.instant.plus(Duration.ofMinutes(minutes))))
    }

    private fun detailOf(target: WorkoutSession, others: List<WorkoutSession>) =
        ready(builder.build(listOf(target) + others, target.sourceId, "")).selected

    @Test
    fun `pace for runs and walks, speed for rides, neither for other kinds or without distance`() {
        fun statKinds(category: WorkoutCategory, distance: Double? = 5000.0) =
            detailOf(shaped("a", today, category, distance = distance), emptyList()).stats.map { it.kind }
        assertThat(statKinds(WorkoutCategory.RUNNING)).contains(WorkoutStatKind.PACE)
        assertThat(statKinds(WorkoutCategory.WALKING)).contains(WorkoutStatKind.PACE)
        assertThat(statKinds(WorkoutCategory.CYCLING)).contains(WorkoutStatKind.SPEED)
        assertThat(statKinds(WorkoutCategory.CYCLING)).doesNotContain(WorkoutStatKind.PACE)
        assertThat(statKinds(WorkoutCategory.STRENGTH)).containsNoneOf(WorkoutStatKind.PACE, WorkoutStatKind.SPEED)
        assertThat(statKinds(WorkoutCategory.RUNNING, distance = null)).doesNotContain(WorkoutStatKind.PACE)
    }

    @Test
    fun `pace is distance over duration in the chosen units`() {
        val detail = detailOf(shaped("a", today, minutes = 25), emptyList())
        assertThat(detail.stats.single { it.kind == WorkoutStatKind.PACE }.text).isEqualTo("8:03 /mi")
    }

    private fun others(count: Int, minutes: Long, category: WorkoutCategory = WorkoutCategory.RUNNING) =
        List(count) { shaped("other-$it", today.minusDays(it + 1L), category, minutes) }

    @Test
    fun `comparison needs at least three other workouts of the same kind`() {
        val target = shaped("a", today, minutes = 40)
        assertThat(detailOf(target, others(2, 20)).comparison).isNull()
        assertThat(detailOf(target, others(5, 20, WorkoutCategory.CYCLING)).comparison).isNull()
        assertThat(detailOf(target, others(3, 20)).comparison).isNotNull()
    }

    @Test
    fun `a longer workout says by how much and what the usual is`() {
        val comparison = requireNotNull(detailOf(shaped("a", today, minutes = 40), others(4, 30)).comparison)
        assertThat(comparison.direction).isEqualTo(ComparisonDirection.LONGER)
        assertThat(comparison.difference).isEqualTo("10 min")
        assertThat(comparison.usual).isEqualTo("30 min")
    }

    @Test
    fun `a shorter workout is described the same calm way`() {
        val comparison = requireNotNull(detailOf(shaped("a", today, minutes = 20), others(4, 30)).comparison)
        assertThat(comparison.direction).isEqualTo(ComparisonDirection.SHORTER)
        assertThat(comparison.difference).isEqualTo("10 min")
    }

    @Test
    fun `a small difference counts as similar`() {
        val comparison = requireNotNull(detailOf(shaped("a", today, minutes = 31), others(4, 30)).comparison)
        assertThat(comparison.direction).isEqualTo(ComparisonDirection.SIMILAR)
        assertThat(comparison.difference).isEmpty()
    }

    private fun readings(count: Int, bpm: Double = 120.0, skip: Set<Int> = emptySet()) =
        (0 until count).filter { it !in skip }.map { WorkoutHeartRatePoint(Duration.ofSeconds(it * 10L), bpm + it) }

    private fun heartRateOf(points: List<WorkoutHeartRatePoint>, max: Double? = null): WorkoutHeartRate? {
        val target = shaped("a", today)
        return ready(builder.build(listOf(target), target.sourceId, "", heartRate = points, maxHeartRate = max)).selected.heartRate
    }

    @Test
    fun `fewer than two readings show no heart rate section`() {
        assertThat(heartRateOf(emptyList())).isNull()
        assertThat(heartRateOf(readings(1))).isNull()
    }

    @Test
    fun `without a max heart rate readings sit in plain bpm bands`() {
        val heartRate = requireNotNull(heartRateOf(readings(30)))
        assertThat(heartRate.byZones).isFalse()
        assertThat(heartRate.zones.slices.map { it.label }).contains("120 to 139 bpm")
        assertThat(heartRate.zones.total).isEqualTo(Duration.ofSeconds(300))
    }

    @Test
    fun `with a max heart rate readings sit in zones one to five`() {
        val heartRate = requireNotNull(heartRateOf(readings(30), max = 190.0))
        assertThat(heartRate.byZones).isTrue()
        assertThat(heartRate.zones.slices.map { it.label }.filter { it.startsWith("Zone") }).containsExactly(
            "Zone 1",
            "Zone 2",
            "Zone 3",
            "Zone 4",
            "Zone 5"
        )
    }

    @Test
    fun `a missing stretch stays a break in the line`() {
        val heartRate = requireNotNull(heartRateOf(readings(30, skip = (10..19).toSet())))
        assertThat(heartRate.trace.lines).hasSize(2)
        assertThat(heartRate.zones.total).isEqualTo(Duration.ofSeconds(200))
    }
}
