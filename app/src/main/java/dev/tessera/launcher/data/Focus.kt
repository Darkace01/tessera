package dev.tessera.launcher.data

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@Serializable
data class FocusSchedule(
    val id: String,
    val days: Set<Int> = setOf(1, 2, 3, 4, 5),
    val start: Int = 9 * 60,
    val end: Int = 17 * 60,
    val enabled: Boolean = true,
) {
    fun endAt(now: ZonedDateTime): ZonedDateTime? {
        if (!enabled) return null
        return listOf(0L, 1L).firstNotNullOfOrNull { back ->
            val day = now.toLocalDate().minusDays(back)
            val from = day.atTime(start / 60, start % 60).atZone(now.zone)
            val to = day.plusDays(if (end <= start) 1 else 0).atTime(end / 60, end % 60).atZone(now.zone)
            to.takeIf { day.dayOfWeek.value in days && !now.isBefore(from) && now.isBefore(to) }
        }
    }
}

@Serializable
data class FocusState(
    val endsAt: Long = 0,
    val allowed: Set<String> = emptySet(),
    val startedAt: Long = 0,
    val schedules: List<FocusSchedule> = emptyList(),
    val skipUntil: Long = 0,
    val replying: Boolean = false,
    val reply: String = "I'm focusing right now. I'll get back to you later.",
) {
    fun until(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val manual = if (endsAt > now) endsAt else 0
        return maxOf(manual, if (now < skipUntil) 0 else scheduledEnd(now, zone))
    }

    fun isActive(now: Long) = until(now) > now

    fun session(now: Long): Long = if (endsAt > now) startedAt else until(now)

    fun start(now: Long, until: Long) = copy(startedAt = now, endsAt = until)

    fun stop(now: Long, zone: ZoneId = ZoneId.systemDefault()) = copy(endsAt = 0, skipUntil = scheduledEnd(now, zone))

    fun idle() = copy(endsAt = 0, startedAt = 0, skipUntil = 0)

    private fun scheduledEnd(now: Long, zone: ZoneId): Long {
        if (schedules.isEmpty()) return 0
        val time = Instant.ofEpochMilli(now).atZone(zone)
        return schedules.maxOf { it.endAt(time)?.toInstant()?.toEpochMilli() ?: 0 }
    }
}

const val WORK_MILLIS = 25 * 60_000L
const val BREAK_MILLIS = 5 * 60_000L

@Serializable
data class TimerState(val resting: Boolean = false, val endsAt: Long = 0, val left: Long = WORK_MILLIS) {
    val running get() = endsAt > 0

    fun remaining(now: Long) = if (running) (endsAt - now).coerceAtLeast(0) else left

    fun start(now: Long) = if (running) this else copy(endsAt = now + left, left = 0)

    fun pause(now: Long) = if (running) copy(endsAt = 0, left = remaining(now)) else this

    fun advance(now: Long): TimerState = when {
        !running || now < endsAt -> this
        resting -> TimerState()
        now < endsAt + BREAK_MILLIS -> TimerState(resting = true, endsAt = endsAt + BREAK_MILLIS, left = 0)
        else -> TimerState()
    }
}
