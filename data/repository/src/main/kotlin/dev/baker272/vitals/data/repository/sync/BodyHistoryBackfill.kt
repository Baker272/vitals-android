package dev.baker272.vitals.data.repository.sync

import androidx.room.withTransaction
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.database.entity.SyncStateEntity
import dev.baker272.vitals.core.database.toEntity
import dev.baker272.vitals.core.model.HealthSource
import dev.baker272.vitals.core.model.MetricId
import java.time.Clock
import java.time.Duration

/**
 * One-time read of up to [lookback] of body composition (weight and body fat) from an extra source, for owners whose
 * weigh-ins are older than the regular 30-day window. Gated on its own switch (W8 review, Tier 2 mapper proposal).
 *
 * - Runs once. Completion is recorded as a sync state row keyed [markerKey], so it never repeats silently. "Delete all
 *   app data" clears that row with everything else.
 * - Reads only [METRICS], and only those the source has granted. Other metrics keep the regular window.
 * - Rows land under the source's own key, so a revoked type purges them like any other row.
 * - Never logs values.
 */
class BodyHistoryBackfill(
    private val source: HealthSource,
    private val database: VitalsDatabase,
    private val clock: Clock,
    private val sourceKey: String,
    private val lookback: Duration = DEFAULT_LOOKBACK
) {
    private val markerKey = "$sourceKey$MARKER_SUFFIX"

    /** Reads the history if it has not been read yet and at least one body composition metric is granted. */
    suspend fun runOnce() {
        val state = database.syncStateDao()
        if (state.get(markerKey) != null) return
        val granted = source.grantedMetrics().intersect(METRICS)
        if (granted.isEmpty()) return
        val now = clock.instant()
        val rows = granted.flatMap { source.readMeasurements(it, now.minus(lookback), now) }
        database.withTransaction {
            database.measurementDao().upsert(rows.map { it.toEntity(sourceKey) })
            state.upsert(SyncStateEntity(markerKey, changesToken = null, lastSuccessEpochMs = now.toEpochMilli()))
        }
    }

    /** Settings for the backfill. */
    companion object {
        /** Up to one year, the bound W8 accepted. */
        val DEFAULT_LOOKBACK: Duration = Duration.ofDays(365)

        /** Weight and body fat only. */
        val METRICS: Set<MetricId> = setOf(MetricId.WEIGHT, MetricId.BODY_FAT)

        /** Suffix of the sync state row that records a finished backfill. */
        const val MARKER_SUFFIX = ".body_composition_backfill"
    }
}
