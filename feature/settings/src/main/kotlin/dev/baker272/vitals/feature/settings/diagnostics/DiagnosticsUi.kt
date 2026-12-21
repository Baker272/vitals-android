package dev.baker272.vitals.feature.settings.diagnostics

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import dev.baker272.vitals.core.common.OriginText
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.model.DiagnosticsSubject
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.RecordDiagnostics
import dev.baker272.vitals.feature.settings.R
import java.time.ZoneId
import java.util.Locale

/** How the status of one kind of data reads on screen. */
enum class DiagnosticsStatus(@StringRes val labelRes: Int) {
    FOUND(R.string.diagnostics_status_found),
    NONE(R.string.diagnostics_status_none),
    NOT_PERMITTED(R.string.diagnostics_status_not_permitted),
    UNAVAILABLE(R.string.diagnostics_status_unavailable)
}

/** The newest cached record as text the screen shows. */
@Immutable
data class NewestRecordText(val dayText: String, val timeText: String)

/** One row of the data check. Holds text and counts only, never a reading. */
@Immutable
data class DiagnosticsRowUi(
    val key: String,
    @StringRes val titleRes: Int,
    val status: DiagnosticsStatus,
    val daysWithData: Int,
    val newest: NewestRecordText?,
    val writers: String?,
    val exerciseTypes: String? = null
)

/** Whether Android has compiled the app's startup profile yet. Says nothing about the owner's data. */
enum class SpeedProfileStatus(@StringRes val labelRes: Int) {
    COMPILED(R.string.diagnostics_speed_compiled),
    NOT_YET_COMPILED(R.string.diagnostics_speed_pending),
    UNAVAILABLE(R.string.diagnostics_speed_unavailable);

    companion object {
        /** Maps the ProfileVerifier flags to the three states the screen shows. */
        fun from(compiledWithProfile: Boolean, enqueued: Boolean): SpeedProfileStatus = when {
            compiledWithProfile -> COMPILED
            enqueued -> NOT_YET_COMPILED
            else -> UNAVAILABLE
        }
    }
}

/** State of the data check screen. */
sealed interface DiagnosticsUiState {
    data object Loading : DiagnosticsUiState

    data class Loaded(val rows: List<DiagnosticsRowUi>, val updatedText: String, val speedProfile: SpeedProfileStatus? = null) :
        DiagnosticsUiState
}

/** Turns repository diagnostics into display rows. Pure, so it is unit tested without Android. */
object DiagnosticsMapper {
    fun toRow(record: RecordDiagnostics, zone: ZoneId, locale: Locale = Locale.getDefault()): DiagnosticsRowUi = DiagnosticsRowUi(
        key = keyOf(record.subject),
        titleRes = titleOf(record.subject),
        status =
            when (record.availability) {
                MetricAvailability.AVAILABLE -> DiagnosticsStatus.FOUND
                MetricAvailability.NO_DATA -> DiagnosticsStatus.NONE
                MetricAvailability.PERMISSION_MISSING -> DiagnosticsStatus.NOT_PERMITTED
                MetricAvailability.UNSUPPORTED -> DiagnosticsStatus.UNAVAILABLE
            },
        daysWithData = record.daysWithData30d,
        newest = record.newestRecord?.let {
            NewestRecordText(TimeText.day(it.atZone(zone).toLocalDate(), locale), TimeText.timeOfDay(it, zone, locale))
        },
        writers = OriginText.describeAll(record.origins),
        exerciseTypes = record.exerciseTypes.takeIf { it.isNotEmpty() }?.joinToString(", ") { "${it.code} (${it.count})" }
    )

    private fun keyOf(subject: DiagnosticsSubject): String = when (subject) {
        is DiagnosticsSubject.Metric -> subject.id.key
        DiagnosticsSubject.Exercise -> "exercise"
    }

    private val metricTitles: Map<MetricId, Int> =
        mapOf(
            MetricId.STEPS to R.string.diagnostics_row_steps,
            MetricId.DISTANCE to R.string.diagnostics_row_distance,
            MetricId.HEART_RATE to R.string.diagnostics_row_heart_rate,
            MetricId.OXYGEN_SATURATION to R.string.diagnostics_row_oxygen,
            MetricId.SLEEP_DURATION to R.string.diagnostics_row_sleep,
            MetricId.WEIGHT to R.string.diagnostics_row_weight,
            MetricId.ENERGY_SCORE to R.string.diagnostics_row_energy_score,
            MetricId.SLEEP_SCORE to R.string.diagnostics_row_sleep_score,
            MetricId.SKIN_TEMPERATURE to R.string.diagnostics_row_skin_temperature,
            MetricId.FLOORS_CLIMBED to R.string.diagnostics_row_floors,
            MetricId.ACTIVE_TIME to R.string.diagnostics_row_active_time
        )

    @StringRes
    private fun titleOf(subject: DiagnosticsSubject): Int = when (subject) {
        DiagnosticsSubject.Exercise -> R.string.diagnostics_row_exercise
        is DiagnosticsSubject.Metric -> metricTitles[subject.id] ?: R.string.diagnostics_row_other
    }
}
