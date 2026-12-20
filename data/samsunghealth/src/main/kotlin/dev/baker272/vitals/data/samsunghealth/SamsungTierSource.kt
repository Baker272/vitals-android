package dev.baker272.vitals.data.samsunghealth

import dev.baker272.vitals.core.model.DailyRange
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SourceAvailability
import dev.baker272.vitals.core.model.SourceChanges
import dev.baker272.vitals.core.model.WorkoutSession
import dev.baker272.vitals.data.samsunghealth.mapper.SamsungMappers
import dev.baker272.vitals.data.samsunghealth.mapper.cleanDailyTotals
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tier 2 as a [HealthSource], so the existing syncer caches it under its own source key. Offers only the metrics Tier 2
 * adds; Health Connect stays the source for everything else.
 *
 * The SDK's change feed is not used yet: [changes] always reports [SourceChanges.TokenExpired], so every sync is a bounded
 * time-range read. Never logs values.
 */
class SamsungTierSource(private val samsung: SamsungHealthSource, private val zone: () -> ZoneId = ZoneId::systemDefault) : HealthSource {
    override suspend fun availability(): SourceAvailability = when (samsung.availability()) {
        SamsungHealthAvailability.AVAILABLE -> SourceAvailability.AVAILABLE
        SamsungHealthAvailability.UPDATE_REQUIRED -> SourceAvailability.UPDATE_REQUIRED
        else -> SourceAvailability.UNAVAILABLE
    }

    override suspend fun grantedMetrics(): Set<MetricId> {
        val types = samsung.grantedTypes()
        return METRIC_TYPES.filterValues { it in types }.keys
    }

    /** Tier 2 does not read workouts. Health Connect provides them. */
    override suspend fun workoutsGranted(): Boolean = false

    override suspend fun readMeasurements(metric: MetricId, start: Instant, end: Instant): List<Measurement> {
        val type = METRIC_TYPES[metric]?.takeIf { it !in AGGREGATE_ONLY } ?: return emptyList()
        val mappers = SamsungMappers(zone())
        val points = samsung.readPoints(type, start, end)
        val mapped = when (metric) {
            MetricId.ENERGY_SCORE -> mappers.energyScores(points)
            MetricId.SLEEP_SCORE -> mappers.sleepScores(points)
            MetricId.SKIN_TEMPERATURE -> mappers.skinTemperatures(points)
            MetricId.WEIGHT, MetricId.BODY_FAT -> mappers.bodyComposition(points)
            else -> emptyList()
        }
        return mapped.filter { it.metric == metric && !it.start.instant.isBefore(start) && it.start.instant.isBefore(end) }
            .sortedBy { it.start.instant }
    }

    override suspend fun readDailyTotals(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, Double> {
        val type = METRIC_TYPES[metric]?.takeIf { it in AGGREGATE_ONLY } ?: return emptyMap()
        return cleanDailyTotals(samsung.readDailyTotals(type, days))
    }

    /** No Tier 2 metric is a range metric. */
    override suspend fun readDailyRanges(metric: MetricId, days: ClosedRange<LocalDate>): Map<LocalDate, DailyRange> = emptyMap()

    /** Sleep sessions come from Health Connect; Tier 2 reads only the sleep score. */
    override suspend fun readSleepSessions(start: Instant, end: Instant): List<SleepSession> = emptyList()

    override suspend fun readWorkouts(start: Instant, end: Instant): List<WorkoutSession> = emptyList()

    override suspend fun changesToken(metrics: Set<MetricId>): String = NO_FEED_TOKEN

    override suspend fun changes(token: String): SourceChanges = SourceChanges.TokenExpired

    /** Which metric comes from which Samsung data type. */
    companion object {
        /** Source key of Tier 2 rows in the cache. */
        const val SOURCE_KEY = "samsung_health"

        private const val NO_FEED_TOKEN = "time-range"

        /** Every metric Tier 2 provides and the data type it is read from. */
        val METRIC_TYPES: Map<MetricId, SamsungDataType> =
            mapOf(
                MetricId.ENERGY_SCORE to SamsungDataType.ENERGY_SCORE,
                MetricId.SLEEP_SCORE to SamsungDataType.SLEEP,
                MetricId.SKIN_TEMPERATURE to SamsungDataType.SKIN_TEMPERATURE,
                MetricId.FLOORS_CLIMBED to SamsungDataType.FLOORS_CLIMBED,
                MetricId.ACTIVE_TIME to SamsungDataType.ACTIVITY_SUMMARY,
                MetricId.WEIGHT to SamsungDataType.BODY_COMPOSITION,
                MetricId.BODY_FAT to SamsungDataType.BODY_COMPOSITION
            )

        /** Types read only as daily totals, never as raw points. */
        private val AGGREGATE_ONLY = setOf(SamsungDataType.FLOORS_CLIMBED, SamsungDataType.ACTIVITY_SUMMARY)
    }
}
