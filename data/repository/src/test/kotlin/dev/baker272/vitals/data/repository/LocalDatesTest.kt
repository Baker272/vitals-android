package dev.baker272.vitals.data.repository

import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalDatesTest {
    /** A clock driven by the test scheduler, so virtual time moves it. */
    private class SchedulerClock(private val scope: TestScope, private val start: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone(): ZoneId = zone

        override fun withZone(zone: ZoneId): Clock = SchedulerClock(scope, start, zone)

        override fun instant(): Instant = start.plusMillis(scope.testScheduler.currentTime)
    }

    @Test
    fun emitsTodayThenTheNextDayAfterMidnight() = runTest {
        val start = LocalDate.of(2030, 1, 31).atTime(23, 30).toInstant(ZoneOffset.UTC)
        val seen = mutableListOf<LocalDate>()
        backgroundScope.launch { localDates(SchedulerClock(this@runTest, start, ZoneOffset.UTC)).collect { seen += it } }

        runCurrent()
        assertThat(seen).containsExactly(LocalDate.of(2030, 1, 31))

        advanceTimeBy(31 * 60_000L)
        runCurrent()
        assertThat(seen).containsExactly(LocalDate.of(2030, 1, 31), LocalDate.of(2030, 2, 1)).inOrder()
    }

    @Test
    fun staysOnTheSameDayBeforeMidnight() = runTest {
        val start = LocalDate.of(2030, 1, 31).atTime(8, 0).toInstant(ZoneOffset.UTC)
        val seen = mutableListOf<LocalDate>()
        backgroundScope.launch { localDates(SchedulerClock(this@runTest, start, ZoneOffset.UTC)).collect { seen += it } }

        advanceTimeBy(10 * 3_600_000L)
        runCurrent()

        assertThat(seen).containsExactly(LocalDate.of(2030, 1, 31))
    }
}
