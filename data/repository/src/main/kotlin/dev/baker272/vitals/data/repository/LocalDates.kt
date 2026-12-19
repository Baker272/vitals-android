package dev.baker272.vitals.data.repository

import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/**
 * Emits the local date of [clock] now, then again each time the date changes, so a window that depends on "today" does not go
 * stale on a screen left open past midnight. The zone is read from [clock] on every wake-up, so travel and DST are followed.
 */
internal fun localDates(clock: Clock): Flow<LocalDate> = flow {
    while (true) {
        val now = clock.instant()
        val today = LocalDate.ofInstant(now, clock.zone)
        emit(today)
        val nextMidnight = today.plusDays(1).atStartOfDay(clock.zone).toInstant()
        // A little past midnight, and never a busy loop if the clock steps backwards.
        delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1) + 1)
    }
}.distinctUntilChanged()
