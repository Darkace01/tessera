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
    val mode: String? = null,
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
data class FocusMode(
    val id: String,
    val name: String,
    val allowed: Set<String> = emptySet(),
    val drawers: Set<String> = emptySet(),
    val hiddenCards: Set<String> = emptySet(),
    val look: Look? = null,
    val replying: Boolean = false,
    val reply: String = DEFAULT_REPLY,
)

const val DEFAULT_REPLY = "I'm focusing right now. I'll get back to you later."
private const val MINUTE = 60_000L
private const val LOG_DAYS = 30L
private const val LOOK_BACK = 8 * 86_400_000L

@Serializable
data class FocusState(
    val endsAt: Long = 0,
    val allowed: Set<String> = emptySet(),
    val startedAt: Long = 0,
    val schedules: List<FocusSchedule> = emptyList(),
    val skipUntil: Long = 0,
    val replying: Boolean = false,
    val reply: String = DEFAULT_REPLY,
    val modes: List<FocusMode> = emptyList(),
    val modeId: String? = null,
    val drawers: Set<String> = emptySet(),
    val hiddenCards: Set<String> = emptySet(),
    val look: Look? = null,
    val log: Map<Long, Long> = emptyMap(),
    val loggedUntil: Long = 0,
) {
    val standard get() = FocusMode("", "Focus", allowed, drawers, hiddenCards, look, replying, reply)

    fun mode(id: String?): FocusMode = modes.firstOrNull { it.id == id } ?: standard

    fun modeAt(now: Long, zone: ZoneId = ZoneId.systemDefault()): FocusMode {
        if (endsAt > now) return mode(modeId)
        val time = Instant.ofEpochMilli(now).atZone(zone)
        return mode(schedules.mapNotNull { schedule -> schedule.endAt(time)?.let { it to schedule.mode } }.maxByOrNull { it.first.toInstant() }?.second)
    }

    fun updateMode(id: String, change: (FocusMode) -> FocusMode): FocusState {
        if (modes.any { it.id == id }) return copy(modes = modes.map { if (it.id == id) change(it) else it })
        val next = change(standard)
        return copy(allowed = next.allowed, drawers = next.drawers, hiddenCards = next.hiddenCards, look = next.look, replying = next.replying, reply = next.reply)
    }

    fun removeMode(id: String) = copy(
        modes = modes.filterNot { it.id == id },
        modeId = modeId.takeIf { it != id },
        schedules = schedules.map { if (it.mode == id) it.copy(mode = null) else it },
    )

    fun until(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val manual = if (endsAt > now) endsAt else 0
        return maxOf(manual, if (now < skipUntil) 0 else scheduledEnd(now, zone))
    }

    fun isActive(now: Long) = until(now) > now

    fun session(now: Long): Long = if (endsAt > now) startedAt else until(now)

    fun start(now: Long, until: Long, mode: String? = null, zone: ZoneId = ZoneId.systemDefault()) =
        settle(now, zone).copy(startedAt = now, endsAt = until, modeId = mode)

    fun stop(now: Long, zone: ZoneId = ZoneId.systemDefault()) = settle(now, zone).copy(endsAt = 0, skipUntil = scheduledEnd(now, zone))

    fun settle(now: Long, zone: ZoneId = ZoneId.systemDefault()): FocusState {
        if (loggedUntil <= 0 || loggedUntil > now) return copy(loggedUntil = now)
        var at = maxOf(loggedUntil, now - LOOK_BACK)
        if (schedules.none { it.enabled } && endsAt <= at) return copy(loggedUntil = now)
        val days = HashMap(log)
        while (at < now) {
            val until = until(at, zone)
            if (until <= at) {
                at += MINUTE
                continue
            }
            val day = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
            val end = minOf(until, now, day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            days.merge(day.toEpochDay(), end - at, Long::plus)
            at = end
        }
        val oldest = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay() - LOG_DAYS
        return copy(log = days.filterKeys { it > oldest }, loggedUntil = now)
    }

    fun idle() = copy(endsAt = 0, startedAt = 0, skipUntil = 0)

    private fun scheduledEnd(now: Long, zone: ZoneId): Long {
        if (schedules.isEmpty()) return 0
        val time = Instant.ofEpochMilli(now).atZone(zone)
        return schedules.maxOf { it.endAt(time)?.toInstant()?.toEpochMilli() ?: 0 }
    }
}

fun LauncherState.allowedIn(mode: FocusMode): Set<String> =
    mode.allowed + drawers.filter { it.id in mode.drawers }.flatMap { drawer -> drawer.apps.flatMap(::packagesOf) }

fun LauncherState.during(now: Long, zone: ZoneId = ZoneId.systemDefault()): LauncherState {
    if (focus.until(now, zone) <= now) return this
    val mode = focus.modeAt(now, zone)
    return copy(
        focus = focus.copy(allowed = allowedIn(mode), replying = mode.replying, reply = mode.reply),
        cards = if (mode.hiddenCards.isEmpty()) cards else cards.filterNot { it.id in mode.hiddenCards },
        settings = mode.look?.let(settings::wearing) ?: settings,
    )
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
