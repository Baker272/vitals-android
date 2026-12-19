package dev.baker272.vitals.feature.metric

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.data.repository.HealthRepository
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Reads one metric from the cache. The chosen range lives in [SavedStateHandle], so it survives fold, unfold, rotation and
 * process death. Units follow the settings choice, US by default (decision D3).
 */
@HiltViewModel
class MetricDetailViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: HealthRepository,
    private val settings: SettingsStore,
    private val clock: Clock
) : ViewModel() {
    private val metric: MetricId? = savedState.get<String>(MetricRoute.KEY_ARGUMENT)?.let(MetricId::fromKey)

    /** The range tab currently selected. */
    val range: StateFlow<MetricRange> = savedState.getStateFlow(RANGE_KEY, MetricRange.WEEK.name)
        .map { MetricRange.valueOf(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MetricRange.WEEK)

    /** Current state of the screen. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<MetricUiState> = if (metric == null) {
        flowOf<MetricUiState>(MetricUiState.UnknownMetric)
    } else {
        combine(range, settings.unitSystem, ::Pair).flatMapLatest { (range, units) -> observe(metric, range, units) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MetricUiState.Loading)

    /** Selects a range tab. */
    fun selectRange(value: MetricRange) {
        savedState[RANGE_KEY] = value.name
    }

    /** The unit choice, for chart labels the screen formats itself. */
    val units: StateFlow<UnitSystem> = settings.unitSystem.stateIn(viewModelScope, SharingStarted.Eagerly, UnitSystem.US)

    private fun observe(metric: MetricId, range: MetricRange, units: UnitSystem): Flow<MetricUiState> {
        val today = LocalDate.now(clock)
        val descriptor = MetricCatalog[metric]
        val window = today.minusDays(WINDOW_DAYS - 1L)..today
        val readingDays = if (descriptor.aggregation == AggregationKind.SUM) today..today else window
        val builder = MetricContentBuilder(metric, today, ValueText(units, Locale.getDefault()), Locale.getDefault())
        return combine(
            repository.observeAvailability(),
            repository.observeDailySeries(metric, window),
            repository.observeMeasurements(metric, readingDays),
            repository.syncStatus
        ) { availability, series, readings, sync ->
            if (availability[metric] == MetricAvailability.PERMISSION_MISSING) {
                MetricUiState.PermissionMissing(descriptor.label)
            } else {
                val updated = TimeText.sinceUpdate(sync.lastSuccess, clock.instant(), clock.zone).orEmpty()
                builder.build(range, series, readings, updated)
            }
        }
    }

    private companion object {
        const val RANGE_KEY = "range"

        /** Long enough for the longest baseline window (eight weeks) plus a few days. */
        const val WINDOW_DAYS = 60
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
