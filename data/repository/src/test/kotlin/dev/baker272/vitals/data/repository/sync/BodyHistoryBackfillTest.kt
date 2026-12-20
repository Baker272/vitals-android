@file:Suppress("MagicNumber") // Synthetic fixture values.

package dev.baker272.vitals.data.repository.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.database.VitalsDatabase
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.testing.FakeHealthSource
import dev.baker272.vitals.core.testing.SyntheticDataset
import dev.baker272.vitals.core.testing.SyntheticDatasets
import java.time.Clock
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BodyHistoryBackfillTest {
    private val db =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VitalsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    private val today = SyntheticDatasets.DEFAULT_END
    private val offset = SyntheticDatasets.DEFAULT_OFFSET
    private val clock = Clock.fixed(today.atTime(23, 30).toInstant(offset), offset)
    private val key = "samsung_health"

    @After
    fun close() = db.close()

    private fun reading(id: String, metric: MetricId, daysAgo: Long, value: Double): Measurement {
        val at = RecordTime(today.minusDays(daysAgo).atTime(LocalTime.of(8, 0)).toInstant(offset), offset)
        return Measurement(id, metric, at, at, value, SyntheticDatasets.SCALE)
    }

    private val history =
        SyntheticDataset(
            "body history",
            listOf(
                reading("w-old", MetricId.WEIGHT, 49, 70.0),
                reading("f-old", MetricId.BODY_FAT, 49, 20.0),
                reading("w-too-old", MetricId.WEIGHT, 400, 72.0),
                reading("e-old", MetricId.ENERGY_SCORE, 49, 60.0)
            ),
            emptyList(),
            emptyList()
        )

    private suspend fun cachedIds() = db.measurementDao().observe(MetricId.WEIGHT.key, 0, Long.MAX_VALUE).first().map { it.sourceId } +
        db.measurementDao().observe(MetricId.BODY_FAT.key, 0, Long.MAX_VALUE).first().map { it.sourceId } +
        db.measurementDao().observe(MetricId.ENERGY_SCORE.key, 0, Long.MAX_VALUE).first().map { it.sourceId }

    @Test
    fun readsUpToAYearOfWeightAndBodyFatOnly() = runTest {
        BodyHistoryBackfill(FakeHealthSource(history), db, clock, key).runOnce()

        assertThat(cachedIds()).containsExactly("w-old", "f-old")
        assertThat(db.syncStateDao().get("$key${BodyHistoryBackfill.MARKER_SUFFIX}")).isNotNull()
    }

    @Test
    fun runsOnlyOnce() = runTest {
        val source = FakeHealthSource(history)
        val backfill = BodyHistoryBackfill(source, db, clock, key)
        backfill.runOnce()
        val reads = source.readCount

        backfill.runOnce()

        assertThat(source.readCount).isEqualTo(reads)
    }

    @Test
    fun waitsUntilBodyCompositionIsGranted() = runTest {
        val source = FakeHealthSource(history, granted = setOf(MetricId.ENERGY_SCORE))
        val backfill = BodyHistoryBackfill(source, db, clock, key)

        backfill.runOnce()
        assertThat(cachedIds()).isEmpty()
        assertThat(db.syncStateDao().get("$key${BodyHistoryBackfill.MARKER_SUFFIX}")).isNull()

        source.granted = setOf(MetricId.WEIGHT)
        backfill.runOnce()
        assertThat(cachedIds()).containsExactly("w-old")
    }

    @Test
    fun deleteAllClearsTheMarkerWithTheRows() = runTest {
        BodyHistoryBackfill(FakeHealthSource(history), db, clock, key).runOnce()

        db.clearAllTables()

        assertThat(cachedIds()).isEmpty()
        assertThat(db.syncStateDao().get("$key${BodyHistoryBackfill.MARKER_SUFFIX}")).isNull()
    }
}
