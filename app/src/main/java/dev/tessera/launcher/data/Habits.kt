package dev.tessera.launcher.data

import kotlinx.serialization.Serializable

@Serializable
data class Habit(val id: String, val name: String, val days: Set<Long> = emptySet())

private const val KEPT_DAYS = 400L

fun Habit.toggle(day: Long): Habit = copy(days = (if (day in days) days - day else days + day).filterTo(HashSet()) { it > day - KEPT_DAYS })

fun Habit.streak(today: Long): Int {
    var day = if (today in days) today else today - 1
    var count = 0
    while (day in days) {
        count++
        day--
    }
    return count
}
