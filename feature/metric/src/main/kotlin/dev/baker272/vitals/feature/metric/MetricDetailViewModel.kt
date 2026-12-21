package dev.baker272.vitals.feature.metric

import android.os.Trace
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.baker272.vitals.core.common.TimeText
import dev.baker272.vitals.core.common.UnitSystem
import dev.baker272.vitals.core.common.ValueText
import dev.baker272.vitals.core.datastore.SettingsStore
import dev.baker272.vitals.core.model.AggregationKind
import dev.baker272.vitals.core.model.DailySeries
import dev.baker272.vitals.core.model.HeartRateBand
import dev.baker272.vitals.core.model.Measurement
import dev.baker272.vitals.core.model.MetricAvailability
import dev.baker272.vitals.core.model.MetricCatalog
import dev.baker272.vitals.core.model.MetricId
import dev.baker272.vitals.core.model.MetricUnit
import dev.baker272.vitals.data.repository.HealthRepository
import dev.baker272.vitals.data.repository.PullRefresh
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Reads one metric from the cache. The chosen range lives in [SavedStateHandle], so it survives fold, unfold, rotation and
 * process death. Units follow the settings choice, US by default (decision D3).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MetricDetailViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val repository: HealthRepository,
    private val settings: SettingsStore,
    private val clock: Clock
) : ViewModel() {
    private val metric: MetricId? = savedState.get<String>(MetricRoute.KEY_ARGUMENT)?.let(MetricId::fromKey)

    private val pull = PullRefresh(repository, viewModelScope)

    /** True while a pull to refresh is waiting on a sync. */
    val isRefreshing: StateFlow<Boolean> = pull.isRefreshing

    /** Pull to refresh: syncs now and keeps [isRefreshing] up until the sync ends. */
    fun refresh() = pull.refresh()

    /** The range tab currently selected. */
    val range: StateFlow<MetricRange> = savedState.getStateFlow(RANGE_KEY, MetricRange.WEEK.name)
        .map { MetricRange.valueOf(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MetricRange.WEEK)

    /** Whole days the shown period ends before today. Saved, so fold, unfold and rotation keep the page. */
    private val daysBack: StateFlow<Int> = savedState.getStateFlow(BACK_KEY, 0)

    /**
     * Current state of the screen. The cache flows are collected once per metric, so changing the range tab only rebuilds the
     * content from the data already in hand instead of restarting four queries and showing the old content meanwhile.
     */
    val uiState: StateFlow<MetricUiState> = if (metric == null || (metric in TIER2_ONLY && metric !in repository.extraMetrics)) {
        flowOf<MetricUiState>(MetricUiState.UnknownMetric)
    } else {
        val data = daysBack.flatMapLatest { back -> cacheSnapshots(metric, LocalDate.now(clock).minusDays(back.toLong())) }
        combine(range, settings.unitSystem, data) { range, units, snapshot -> build(metric, range, units, snapshot) }
            // Building the content (baselines, stats, text formatting over the whole window) must not run on the main thread, or
            // it lands inside the enter transition the first time a card is opened.
            .flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MetricUiState.Loading)

    /** Selects a range tab. A new range starts at the latest period. */
    fun selectRange(value: MetricRange) {
        savedState[RANGE_KEY] = value.name
        savedState[BACK_KEY] = 0
    }

    /** The period shown, as a label, and whether a later one exists. Changes with the range and with paging. */
    val period: StateFlow<PeriodUi> = combine(range, daysBack) { range, back -> periodOf(range, back) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, periodOf(MetricRange.WEEK, 0))

    /** Pages to the previous period, one day, week or month back depending on the range. */
    fun previousPeriod() {
        savedState[BACK_KEY] = (daysBack.value + range.value.days).coerceAtMost(MAX_DAYS_BACK)
    }

    /** Pages to the next period. Does nothing at the latest one, so nothing pages past today. */
    fun nextPeriod() {
        savedState[BACK_KEY] = (daysBack.value - range.value.days).coerceAtLeast(0)
    }

    private fun periodOf(range: MetricRange, back: Int): PeriodUi {
        val end = LocalDate.now(clock).minusDays(back.toLong())
        val label = if (range == MetricRange.DAY) {
            TimeText.day(end)
        } else {
            "${TimeText.day(end.minusDays(range.days - 1L))} to ${TimeText.day(end)}"
        }
        return PeriodUi(label, canGoNext = back > 0)
    }

    /** The unit choice, for chart labels the screen formats itself. */
    val units: StateFlow<UnitSystem> = settings.unitSystem.stateIn(viewModelScope, SharingStarted.Eagerly, UnitSystem.US)

    private fun cacheSnapshots(metric: MetricId, today: LocalDate): Flow<CacheSnapshot> {
        val descriptor = MetricCatalog[metric]
        val window = today.minusDays(WINDOW_DAYS - 1L)..today
        val readingDays = if (descriptor.aggregation == AggregationKind.SUM) today..today else window
        return combine(
            repository.observeAvailability(),
            repository.observeDailySeries(metric, window),
            repository.observeMeasurements(metric, readingDays),
            repository.syncStatus,
            heartRateBands(metric, today)
        ) { availability, series, readings, sync, bands ->
            CacheSnapshot(today, availability[metric], series, readings, sync.lastSuccess, bands)
        }
    }

    /**
     * Time per heart rate band today, for the heart rate Day donut: zones when the owner has set a max heart rate, plain bpm bands
     * otherwise. Every other metric gets an empty list.
     */
    private fun heartRateBands(metric: MetricId, today: LocalDate): Flow<List<HeartRateBand>> = if (metric == MetricId.HEART_RATE) {
        settings.maxHeartRate.flatMapLatest { max -> repository.observeDailyHeartRateBands(today, max) }
    } else {
        flowOf(emptyList())
    }

    private fun build(metric: MetricId, range: MetricRange, units: UnitSystem, snapshot: CacheSnapshot): MetricUiState {
        Trace.beginSection(TRACE_BUILD)
        try {
            return buildContent(metric, range, units, snapshot)
        } finally {
            Trace.endSection()
        }
    }

    private fun buildContent(metric: MetricId, range: MetricRange, units: UnitSystem, snapshot: CacheSnapshot): MetricUiState {
        val text = ValueText(units, Locale.getDefault())
        val updated = TimeText.sinceUpdate(snapshot.lastSuccess, clock.instant(), clock.zone).orEmpty()
        return when {
            snapshot.availability == MetricAvailability.PERMISSION_MISSING -> MetricUiState.PermissionMissing(titleOf(metric))

            metric == MetricId.SKIN_TEMPERATURE -> skinTemperature(range, text, snapshot, updated)

            else -> MetricContentBuilder(metric, snapshot.today, text, Locale.getDefault())
                .build(range, snapshot.series, snapshot.readings, updated, snapshot.heartRateBands)
        }
    }

    /** Skin temperature is only ever a difference from the usual, so it is built from that difference. */
    private fun skinTemperature(range: MetricRange, text: ValueText, snapshot: CacheSnapshot, updated: String): MetricUiState {
        val metric = MetricId.SKIN_TEMPERATURE
        val delta = SkinTemperatureDelta.of(snapshot.series, snapshot.today) ?: return MetricUiState.NoData(titleOf(metric), range, updated)
        return MetricContentBuilder(metric, snapshot.today, text, Locale.getDefault(), MetricUnit.DEGREES_CELSIUS_DELTA)
            .build(range, delta, snapshot.readings, updated)
    }

    /** What the cache held at one moment, so a range change can rebuild the content without asking again. */
    private class CacheSnapshot(
        val today: LocalDate,
        val availability: MetricAvailability?,
        val series: DailySeries,
        val readings: List<Measurement>,
        val lastSuccess: Instant?,
        val heartRateBands: List<HeartRateBand>
    )

    private companion object {
        const val RANGE_KEY = "range"
        const val BACK_KEY = "daysBack"

        /** How far back paging may go. The cache holds far less, so older periods simply show no data. */
        const val MAX_DAYS_BACK = 365
        const val TRACE_BUILD = "MetricDetail.build"

        /** Long enough for the longest baseline window (eight weeks) plus a few days. */
        const val WINDOW_DAYS = 60
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
