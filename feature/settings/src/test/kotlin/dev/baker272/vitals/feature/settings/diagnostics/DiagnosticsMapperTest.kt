package dev.baker272.vitals.feature.settings.diagnostics

import com.google.common.truth.Truth.assertThat
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.model.DataOrigin
import dev.baker272.vitals.core.model.DiagnosticsSubject
import dev.baker272.vitals.core.model.ExerciseTypeCount
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import dev.baker272.vitals.core.model.RecordingMethod
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Test

class DiagnosticsMapperTest {
    private val zone = ZoneOffset.ofHours(-5)

    private fun record(
        subject: DiagnosticsSubject = DiagnosticsSubject.Metric(MetricId.STEPS),
        availability: MetricAvailability = MetricAvailability.AVAILABLE,
        days: Int = 12,
        newest: Instant? = Instant.parse("2030-01-31T12:42:00Z"),
        origins: List<DataOrigin> = listOf(DataOrigin(OriginText.SAMSUNG_HEALTH_PACKAGE, RecordingMethod.AUTOMATICALLY_RECORDED))
    ) = RecordDiagnostics(subject, availability, days, newest, origins)

    @Test
    fun mapsAvailabilityToCalmStatuses() {
        val expected =
            mapOf(
                MetricAvailability.AVAILABLE to DiagnosticsStatus.FOUND,
                MetricAvailability.NO_DATA to DiagnosticsStatus.NONE,
                MetricAvailability.PERMISSION_MISSING to DiagnosticsStatus.NOT_PERMITTED,
                MetricAvailability.UNSUPPORTED to DiagnosticsStatus.UNAVAILABLE
            )
        expected.forEach { (availability, status) ->
            assertThat(DiagnosticsMapper.toRow(record(availability = availability), zone, Locale.US).status).isEqualTo(status)
        }
    }

    @Test
    fun formatsNewestRecordInTheOwnersZone() {
        val row = DiagnosticsMapper.toRow(record(), zone, Locale.US)

        assertThat(row.newest).isEqualTo(NewestRecordText("Thu 31 Jan", "7:42 am"))
        assertThat(row.daysWithData).isEqualTo(12)
    }

    @Test
    fun namesTheWritingAppAndNeverTheWatch() {
        val row = DiagnosticsMapper.toRow(record(), zone, Locale.US)

        assertThat(row.writers).isEqualTo("Samsung Health, recorded automatically")
        assertThat(row.writers).doesNotContain("watch")
    }

    @Test
    fun missingNewestAndWritersStayNull() {
        val row = DiagnosticsMapper.toRow(
            record(availability = MetricAvailability.NO_DATA, days = 0, newest = null, origins = emptyList()),
            zone
        )

        assertThat(row.newest).isNull()
        assertThat(row.writers).isNull()
    }

    @Test
    fun exerciseAndMetricsGetStableKeys() {
        assertThat(DiagnosticsMapper.toRow(record(), zone).key).isEqualTo("steps")
        assertThat(DiagnosticsMapper.toRow(record(subject = DiagnosticsSubject.Exercise), zone).key).isEqualTo("exercise")
    }

    @Test
    fun listsExerciseTypeCodesWithCountsAndNothingElse() {
        val row = DiagnosticsMapper.toRow(
            RecordDiagnostics(
                DiagnosticsSubject.Exercise,
                MetricAvailability.AVAILABLE,
                3,
                null,
                emptyList(),
                listOf(ExerciseTypeCount(79, 8), ExerciseTypeCount(0, 2))
            ),
            zone,
            Locale.US
        )

        assertThat(row.exerciseTypes).isEqualTo("79 (8), 0 (2)")
        assertThat(DiagnosticsMapper.toRow(record(), zone, Locale.US).exerciseTypes).isNull()
    }

    @Test
    fun speedProfileStatusHasThreeStates() {
        assertThat(SpeedProfileStatus.from(compiledWithProfile = true, enqueued = false)).isEqualTo(SpeedProfileStatus.COMPILED)
        assertThat(SpeedProfileStatus.from(compiledWithProfile = false, enqueued = true)).isEqualTo(SpeedProfileStatus.NOT_YET_COMPILED)
        assertThat(SpeedProfileStatus.from(compiledWithProfile = false, enqueued = false)).isEqualTo(SpeedProfileStatus.UNAVAILABLE)
    }
}
