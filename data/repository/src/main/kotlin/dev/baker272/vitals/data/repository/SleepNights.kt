package dev.baker272.vitals.data.repository

import dev.baker272.vitals.core.model.RecordTime
import dev.baker272.vitals.core.model.SleepSession
import dev.baker272.vitals.core.model.SleepStageType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Assembles raw sleep sessions into main sleeps, at most one total per wake-up day.
 *
 * Health Connect can hold several sessions for one night: a night the watch split in two, the same night written by
 * two apps, and daytime naps. Summing every session that ends on a day mixed all of these into the daily value, so
 * nap-only days read as a very short night and doubled nights as a very long one. Here:
 *
 * 1. Sessions less than [MAX_GAP] apart, overlapping ones included, form one cluster: one stretch of sleep.
 * 2. Time asleep in a cluster is the union of its asleep intervals, so overlapping sessions are never counted twice.
 * 3. A cluster is a main sleep when it covers part of the core night ([CORE_NIGHT_START] to [CORE_NIGHT_END], local
 *    time, on its wake-up day) or lasts at least [MIN_MAIN_SLEEP]. Anything else is a nap and is left out.
 */
object SleepNights {
    /** Largest gap between sessions that still counts as the same stretch of sleep. */
    val MAX_GAP: Duration = Duration.ofHours(2)

    /** Shortest stretch that counts as a main sleep even outside the core night, for example after a night shift. */
    val MIN_MAIN_SLEEP: Duration = Duration.ofHours(3)

    /** Start of the core night, local time on the wake-up day. */
    val CORE_NIGHT_START: LocalTime = LocalTime.MIDNIGHT

    /** End of the core night, local time on the wake-up day. */
    val CORE_NIGHT_END: LocalTime = LocalTime.of(5, 0)

    /**
     * One stretch of main sleep.
     *
     * @property wakeDate the local day it ended on, which is the day it counts toward.
     * @property asleep time asleep, with overlapping sessions counted once.
     */
    data class MainSleep(
        val wakeDate: LocalDate,
        val start: Instant,
        val end: RecordTime,
        val asleep: Duration,
        val sessions: List<SleepSession>
    )

    /** The main sleeps in [sessions], oldest first. Naps are dropped. */
    fun assemble(sessions: List<SleepSession>): List<MainSleep> = clusters(sessions).map(::toMainSleep).filter(::isMainSleep)

    private fun clusters(sessions: List<SleepSession>): List<List<SleepSession>> {
        val result = mutableListOf<MutableList<SleepSession>>()
        var clusterEnd = Instant.MIN
        for (session in sessions.sortedBy { it.start.instant }) {
            val current = result.lastOrNull()
            if (current != null && !session.start.instant.isAfter(clusterEnd.plus(MAX_GAP))) {
                current += session
                clusterEnd = maxOf(clusterEnd, session.end.instant)
            } else {
                result += mutableListOf(session)
                clusterEnd = session.end.instant
            }
        }
        return result
    }

    private fun toMainSleep(cluster: List<SleepSession>): MainSleep {
        val last = cluster.maxBy { it.end.instant }
        return MainSleep(
            wakeDate = last.end.localDate,
            start = cluster.minOf { it.start.instant },
            end = last.end,
            asleep = unionLength(cluster.flatMap(::asleepIntervals)),
            sessions = cluster
        )
    }

    private fun isMainSleep(sleep: MainSleep): Boolean {
        val offset = sleep.end.zoneOffset
        val coreStart = sleep.wakeDate.atTime(CORE_NIGHT_START).toInstant(offset)
        val coreEnd = sleep.wakeDate.atTime(CORE_NIGHT_END).toInstant(offset)
        val coversCoreNight = sleep.start.isBefore(coreEnd) && sleep.end.instant.isAfter(coreStart)
        return coversCoreNight || Duration.between(sleep.start, sleep.end.instant) >= MIN_MAIN_SLEEP
    }

    /** Asleep intervals of a session: its asleep stages, or the whole session when it has no stages. */
    private fun asleepIntervals(session: SleepSession): List<Pair<Instant, Instant>> = if (session.stages.isEmpty()) {
        listOf(session.start.instant to session.end.instant)
    } else {
        session.stages.filter { it.type in ASLEEP }.map { it.start.instant to it.end.instant }
    }

    private fun unionLength(intervals: List<Pair<Instant, Instant>>): Duration {
        var total = Duration.ZERO
        var cursor = Instant.MIN
        for ((start, end) in intervals.sortedBy { it.first }) {
            val from = maxOf(start, cursor)
            if (end.isAfter(from)) total += Duration.between(from, end)
            cursor = maxOf(cursor, end)
        }
        return total
    }

    private val ASLEEP = setOf(SleepStageType.SLEEPING, SleepStageType.LIGHT, SleepStageType.DEEP, SleepStageType.REM)
}
