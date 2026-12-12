package dev.baker272.vitals.core.testing

import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DeviceKind
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.RecordingMethod
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStage
import dev.baker272.vitals.core.model.SleepStageType
import dev.baker272.vitals.core.model.WorkoutCategory
import dev.baker272.vitals.core.model.WorkoutSession
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.random.Random

/** A scripted set of records for the fakes. Everything in it is synthetic. */
data class SyntheticDataset(
    val name: String,
    val measurements: List<Measurement>,
    val sleepSessions: List<SleepSession>,
    val workouts: List<WorkoutSession>
)

/**
 * Deterministic synthetic datasets: empty, sparse, normal, a full year and duplicated origins.
 *
 * Values follow plausible shapes but are generated from a fixed seed and written by `com.example.synthetic.*` packages, so
 * they are obviously not anyone's real data. Units are the internal ones from `MetricCatalog`; percentages use 0 to 100.
 */
@Suppress("MagicNumber") // Synthetic value ranges.
object SyntheticDatasets {
    /** A fixed "today" so tests and screenshots are stable. */
    val DEFAULT_END: LocalDate = LocalDate.of(2030, 1, 31)

    /** A fixed offset (UTC-5) for every synthetic record. */
    val DEFAULT_OFFSET: ZoneOffset = ZoneOffset.ofHours(-5)

    val WATCH = DataOrigin("com.example.synthetic.watch", RecordingMethod.AUTOMATICALLY_RECORDED, DeviceKind.WATCH)
    val PHONE = DataOrigin("com.example.synthetic.phone", RecordingMethod.AUTOMATICALLY_RECORDED, DeviceKind.PHONE)
    val SCALE = DataOrigin("com.example.synthetic.scale", RecordingMethod.AUTOMATICALLY_RECORDED, DeviceKind.SCALE)

    /** No records at all. */
    fun empty(): SyntheticDataset = SyntheticDataset("empty", emptyList(), emptyList(), emptyList())

    /** 30 days of typical watch, phone and scale data. */
    fun normal(end: LocalDate = DEFAULT_END, offset: ZoneOffset = DEFAULT_OFFSET): SyntheticDataset =
        generate("normal", end, days = 30, offset) { true }

    /** 30 days where only every fourth day has data, to exercise gaps. */
    fun sparse(end: LocalDate = DEFAULT_END, offset: ZoneOffset = DEFAULT_OFFSET): SyntheticDataset =
        generate("sparse", end, days = 30, offset) { it % 4 == 0 }

    /** 365 days of data, for long charts and baseline windows. */
    fun fullYear(end: LocalDate = DEFAULT_END, offset: ZoneOffset = DEFAULT_OFFSET): SyntheticDataset =
        generate("full year", end, days = 365, offset) { true }

    /**
     * Like [normal], but steps, distance and active calories are written by both the watch and the phone for the same
     * intervals, as happens when two apps sync to Health Connect. Summing raw readings double counts; daily totals must
     * come from the source's deduplicated aggregate.
     */
    fun duplicatedOrigins(end: LocalDate = DEFAULT_END, offset: ZoneOffset = DEFAULT_OFFSET): SyntheticDataset {
        val base = generate("duplicated origins", end, days = 30, offset) { true }
        val copies =
            base.measurements
                .filter { it.metric in DUPLICATED && it.origin == WATCH }
                .map { it.copy(sourceId = "phone-${it.sourceId}", value = it.value * 0.9, origin = PHONE) }
        return base.copy(measurements = (base.measurements + copies).sortedBy { it.start.instant })
    }

    private val DUPLICATED = setOf(MetricId.STEPS, MetricId.DISTANCE, MetricId.ACTIVE_CALORIES)

    private fun generate(
        name: String,
        end: LocalDate,
        days: Int,
        offset: ZoneOffset,
        include: (dayIndex: Int) -> Boolean
    ): SyntheticDataset {
        val random = Random(name.hashCode())
        val measurements = mutableListOf<Measurement>()
        val sleep = mutableListOf<SleepSession>()
        val workouts = mutableListOf<WorkoutSession>()
        val heartRateStepMinutes = if (days > 60) 120L else 30L
        for (index in 0 until days) {
            if (!include(index)) continue
            val date = end.minusDays((days - 1 - index).toLong())
            fun at(time: LocalTime, plusDays: Long = 0) = RecordTime(date.plusDays(plusDays).atTime(time).toInstant(offset), offset)

            fun add(metric: MetricId, start: RecordTime, end: RecordTime, value: Double, origin: DataOrigin = WATCH) {
                measurements += Measurement("$name-${metric.key}-${measurements.size}", metric, start, end, value, origin)
            }

            for (hour in 8..21) {
                val steps = random.nextInt(300, 900).toDouble()
                val from = at(LocalTime.of(hour, 0))
                val to = at(LocalTime.of(hour, 59))
                add(MetricId.STEPS, from, to, steps)
                add(MetricId.DISTANCE, from, to, steps * 0.75)
                add(MetricId.ACTIVE_CALORIES, from, to, steps * 0.04)
            }
            var minute = 0L
            while (minute < 24 * 60) {
                val t = at(LocalTime.MIDNIGHT.plusMinutes(minute))
                add(MetricId.HEART_RATE, t, t, random.nextInt(58, 110).toDouble())
                minute += heartRateStepMinutes
            }
            val morning = at(LocalTime.of(7, 0))
            add(MetricId.RESTING_HEART_RATE, morning, morning, random.nextInt(56, 64).toDouble())
            add(MetricId.HEART_RATE_VARIABILITY, morning, morning, random.nextInt(35, 60).toDouble())
            add(MetricId.OXYGEN_SATURATION, morning, morning, random.nextInt(95, 99).toDouble())
            add(MetricId.RESPIRATORY_RATE, morning, morning, 14.0 + random.nextInt(0, 30) / 10.0)
            if (index % 3 == 0) {
                val weighIn = at(LocalTime.of(7, 15))
                add(MetricId.WEIGHT, weighIn, weighIn, 80.0 + random.nextInt(-10, 10) / 10.0, SCALE)
                add(MetricId.BODY_FAT, weighIn, weighIn, 20.0 + random.nextInt(-5, 5) / 10.0, SCALE)
            }

            sleep += sleepSession("$name-sleep-$index", at(LocalTime.of(23, 0), plusDays = -1), random)
            if (index % 2 == 0) {
                val start = at(LocalTime.of(18, 0))
                val minutes = random.nextLong(25, 60)
                workouts +=
                    WorkoutSession(
                        sourceId = "$name-workout-$index",
                        category = if (index % 4 == 0) WorkoutCategory.RUNNING else WorkoutCategory.WALKING,
                        sourceExerciseType = 0,
                        start = start,
                        end = RecordTime(start.instant.plusSeconds(minutes * 60), offset),
                        origin = WATCH.copy(recordingMethod = RecordingMethod.ACTIVELY_RECORDED),
                        distanceMeters = minutes * 110.0,
                        activeKilocalories = minutes * 8.0,
                        averageHeartRate = random.nextInt(110, 140).toDouble()
                    )
            }
        }
        return SyntheticDataset(name, measurements, sleep, workouts)
    }

    private fun sleepSession(id: String, start: RecordTime, random: Random): SleepSession {
        val pattern = listOf(SleepStageType.LIGHT, SleepStageType.DEEP, SleepStageType.LIGHT, SleepStageType.REM)
        val stages = mutableListOf<SleepStage>()
        var cursor = start.instant
        repeat(4) { cycle ->
            pattern.forEach { type ->
                val next = cursor.plusSeconds(random.nextLong(15, 35) * 60)
                stages += SleepStage(type, RecordTime(cursor, start.zoneOffset), RecordTime(next, start.zoneOffset))
                cursor = next
            }
            if (cycle == 1) {
                val next = cursor.plusSeconds(10 * 60)
                stages += SleepStage(SleepStageType.AWAKE, RecordTime(cursor, start.zoneOffset), RecordTime(next, start.zoneOffset))
                cursor = next
            }
        }
        return SleepSession(id, start, RecordTime(cursor, start.zoneOffset), stages, WATCH)
    }
}
