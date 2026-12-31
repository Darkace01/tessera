package dev.tessera.launcher.data

import dev.tessera.launcher.usage.DayUsage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HabitWeek(val name: String, val days: Int)

data class WeekReview(
    val screen: Long,
    val lightest: DayUsage?,
    val inGoal: Int?,
    val focus: Long,
    val habits: List<HabitWeek>,
)

fun LauncherState.review(usage: List<DayUsage>, now: Long, zone: ZoneId = ZoneId.systemDefault()): WeekReview {
    val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val span = today.toEpochDay() - 6..today.toEpochDay()
    val used = usage.filter { it.millis > 0 }
    val goal = settings.goalMinutes * 60_000L
    return WeekReview(
        screen = if (used.isEmpty()) 0 else used.sumOf { it.millis } / used.size,
        lightest = used.filter { it.date.isBefore(today) }.minByOrNull { it.millis }.takeIf { used.size > 2 },
        inGoal = if (goal > 0 && used.isNotEmpty()) used.count { it.millis <= goal } else null,
        focus = focus.settle(now, zone).log.filterKeys { it in span }.values.sum(),
        habits = cards.filterIsInstance<Card.Habits>().flatMap { it.items }.map { habit -> HabitWeek(habit.name, habit.days.count { it in span }) },
    )
}
