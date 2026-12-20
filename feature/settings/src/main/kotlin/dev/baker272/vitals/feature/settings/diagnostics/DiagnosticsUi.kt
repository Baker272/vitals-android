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

/** State of the data check screen. */
sealed interface DiagnosticsUiState {
    data object Loading : DiagnosticsUiState

    data class Loaded(val rows: List<DiagnosticsRowUi>, val updatedText: String) : DiagnosticsUiState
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

    @StringRes
    private fun titleOf(subject: DiagnosticsSubject): Int = when (subject) {
        DiagnosticsSubject.Exercise -> R.string.diagnostics_row_exercise

        is DiagnosticsSubject.Metric ->
            when (subject.id) {
                MetricId.STEPS -> R.string.diagnostics_row_steps
                MetricId.DISTANCE -> R.string.diagnostics_row_distance
                MetricId.HEART_RATE -> R.string.diagnostics_row_heart_rate
                MetricId.OXYGEN_SATURATION -> R.string.diagnostics_row_oxygen
                MetricId.SLEEP_DURATION -> R.string.diagnostics_row_sleep
                MetricId.WEIGHT -> R.string.diagnostics_row_weight
                else -> R.string.diagnostics_row_other
            }
    }
}
