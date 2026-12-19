package dev.baker272.vitals.core.testing

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.model.DailyValue
import dev.baker272.vitals.core.model.DiagnosticsSubject
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SourceChanges
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FakesTest {
    private val end = SyntheticDatasets.DEFAULT_END
    private val month = end.minusDays(29)..end

    @Test
    fun datasetsAreDeterministicAndSynthetic() {
        assertThat(SyntheticDatasets.normal()).isEqualTo(SyntheticDatasets.normal())
        listOf(SyntheticDatasets.normal(), SyntheticDatasets.sparse(), SyntheticDatasets.duplicatedOrigins()).forEach { data ->
            assertThat(data.measurements.map { it.origin.packageName }.toSet().all { it.startsWith("com.example.synthetic.") }).isTrue()
        }
        assertThat(SyntheticDatasets.empty().measurements).isEmpty()
    }

    @Test
    fun percentagesUseZeroToHundredScale() {
        val data = SyntheticDatasets.normal()
        listOf(MetricId.OXYGEN_SATURATION, MetricId.BODY_FAT).forEach { metric ->
            val values = data.measurements.filter { it.metric == metric }.map { it.value }
            assertThat(values).isNotEmpty()
            assertThat(values.all { it in 1.0..100.0 }).isTrue()
        }
    }

    @Test
    fun fullYearCoversAYearAndSparseHasGaps() = runTest {
        val year = SyntheticDatasets.fullYear()
        assertThat(year.measurements.map { it.start.localDate }.toSet()).hasSize(365)

        FakeHealthRepository(SyntheticDatasets.sparse()).observeDailySeries(MetricId.STEPS, month).test {
            val days = awaitItem().days
            assertThat(days.count { it is DailyValue.Missing }).isGreaterThan(days.size / 2)
            assertThat(days.count { it is DailyValue.Present }).isGreaterThan(0)
        }
    }

    @Test
    fun dailyTotalsDedupeDuplicatedOrigins() = runTest {
        val source = FakeHealthSource(SyntheticDatasets.duplicatedOrigins())
        val totals = source.readDailyTotals(MetricId.STEPS, end..end)
        val watchOnly =
            SyntheticDatasets.duplicatedOrigins().measurements
                .filter { it.metric == MetricId.STEPS && it.start.localDate == end && it.origin == SyntheticDatasets.WATCH }
                .sumOf { it.value }
        assertThat(totals.getValue(end)).isEqualTo(watchOnly)
    }

    @Test
    fun dailyTotalsFollowEachRecordsOwnOffsetOnATravelDay() = runTest {
        // Two readings 30 minutes apart in UTC: one logged at home (UTC-5), one after landing (UTC+1).
        val home = ZoneOffset.ofHours(-5)
        val away = ZoneOffset.ofHours(1)
        val beforeFlight = Instant.parse("2030-01-11T04:00:00Z") // 23:00 on the 10th at home
        val afterLanding = Instant.parse("2030-01-11T04:30:00Z") // 05:30 on the 11th abroad
        fun steps(id: String, at: Instant, offset: ZoneOffset, value: Double) =
            Measurement(id, MetricId.STEPS, RecordTime(at, offset), RecordTime(at.plusSeconds(60), offset), value, SyntheticDatasets.WATCH)
        val source =
            FakeHealthSource(
                SyntheticDataset(
                    "travel",
                    listOf(steps("a", beforeFlight, home, 100.0), steps("b", afterLanding, away, 40.0)),
                    emptyList(),
                    emptyList()
                )
            )
        val totals = source.readDailyTotals(MetricId.STEPS, LocalDate.of(2030, 1, 10)..LocalDate.of(2030, 1, 11))
        assertThat(totals).containsExactly(LocalDate.of(2030, 1, 10), 100.0, LocalDate.of(2030, 1, 11), 40.0)
    }

    @Test
    fun revokedPermissionReadsEmptyAndShowsAsMissing() = runTest {
        val source = FakeHealthSource(granted = MetricId.entries.toSet() - MetricId.HEART_RATE)
        assertThat(source.readMeasurements(MetricId.HEART_RATE, Instant.EPOCH, Instant.MAX)).isEmpty()

        val repository = FakeHealthRepository()
        repository.observeAvailability().test {
            assertThat(awaitItem()[MetricId.HEART_RATE]).isEqualTo(MetricAvailability.AVAILABLE)
            repository.granted.value = MetricId.entries.toSet() - MetricId.HEART_RATE
            assertThat(awaitItem()[MetricId.HEART_RATE]).isEqualTo(MetricAvailability.PERMISSION_MISSING)
        }
    }

    @Test
    fun changeFeedReplaysAdditionsDeletionsAndExpiry() = runTest {
        val source = FakeHealthSource(SyntheticDatasets.empty())
        val token = source.changesToken(setOf(MetricId.STEPS))
        val reading = SyntheticDatasets.normal().measurements.first { it.metric == MetricId.STEPS }
        source.addRecords(measurements = listOf(reading))
        source.deleteRecords(setOf(reading.sourceId))

        val first = source.changes(token) as SourceChanges.Batch
        assertThat(first.measurements).containsExactly(reading)
        assertThat(first.hasMore).isTrue()
        val second = source.changes(first.nextToken) as SourceChanges.Batch
        assertThat(second.deletedSourceIds).containsExactly(reading.sourceId)
        assertThat(second.hasMore).isFalse()

        source.expireTokens()
        assertThat(source.changes(second.nextToken)).isEqualTo(SourceChanges.TokenExpired)
    }

    @Test
    fun diagnosticsFollowTheDatasetAndGrants() = runTest {
        val repo = FakeHealthRepository(SyntheticDatasets.normal(), granted = MetricId.entries.toSet() - MetricId.WEIGHT)

        val rows = repo.observeDiagnostics().first()

        assertThat(rows.last().subject).isEqualTo(DiagnosticsSubject.Exercise)
        val weight = rows.single { it.subject == DiagnosticsSubject.Metric(MetricId.WEIGHT) }
        assertThat(weight.availability).isEqualTo(MetricAvailability.PERMISSION_MISSING)
        assertThat(weight.daysWithData30d).isEqualTo(0)
        val steps = rows.single { it.subject == DiagnosticsSubject.Metric(MetricId.STEPS) }
        assertThat(steps.availability).isEqualTo(MetricAvailability.AVAILABLE)
        assertThat(steps.daysWithData30d).isEqualTo(30)
        assertThat(steps.origins).isNotEmpty()
    }

    @Test
    fun diagnosticsOfAnEmptyDatasetAreAllNoData() = runTest {
        val rows = FakeHealthRepository(SyntheticDatasets.empty()).observeDiagnostics().first()

        assertThat(rows.map { it.availability }.toSet()).containsExactly(MetricAvailability.NO_DATA)
        assertThat(rows.map { it.daysWithData30d }.toSet()).containsExactly(0)
    }
}
