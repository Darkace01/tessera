package dev.tessera.launcher.ui.search

import java.time.LocalTime

private val timerShape = Regex("""timer\s+(\d{1,4})\s*(s|sec|secs|seconds?|m|min|mins|minutes?|h|hrs?|hours?)?""", RegexOption.IGNORE_CASE)
private val alarmShape = Regex("""alarm\s+(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE)

fun parseTimer(query: String): Int? {
    val match = timerShape.matchEntire(query.trim()) ?: return null
    val amount = match.groupValues[1].toInt()
    val unit = when (match.groupValues[2].lowercase().firstOrNull()) {
        's' -> 1
        'h' -> 3_600
        else -> 60
    }
    return (amount * unit).takeIf { it in 1..86_400 }
}

fun parseAlarm(query: String): LocalTime? {
    val match = alarmShape.matchEntire(query.trim()) ?: return null
    val (hour, minute, half) = match.destructured
    val given = hour.toInt()
    if (half.isNotEmpty() && given !in 1..12) return null
    val full = when (half.lowercase()) {
        "am" -> given % 12
        "pm" -> given % 12 + 12
        else -> given
    }
    return runCatching { LocalTime.of(full, minute.ifEmpty { "0" }.toInt()) }.getOrNull()
}

fun spellTimer(seconds: Int): String = listOf(seconds / 3_600 to "hour", seconds / 60 % 60 to "minute", seconds % 60 to "second")
    .filter { it.first > 0 }.joinToString(" ") { (amount, unit) -> "$amount $unit${if (amount == 1) "" else "s"}" }
