package dev.tessera.launcher.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import kotlinx.serialization.Serializable

@Serializable
enum class Repeat(val title: String) { Never("Once"), Daily("Every day"), Weekdays("Weekdays"), Weekly("Every week"), Monthly("Every month") }

private fun Repeat.after(time: ZonedDateTime): ZonedDateTime = when (this) {
    Repeat.Never -> time
    Repeat.Daily -> time.plusDays(1)
    Repeat.Weekdays -> generateSequence(time.plusDays(1)) { it.plusDays(1) }.first { it.dayOfWeek < DayOfWeek.SATURDAY }
    Repeat.Weekly -> time.plusWeeks(1)
    Repeat.Monthly -> time.plusMonths(1)
}

fun TaskItem.finish(now: Long, zone: ZoneId = ZoneId.systemDefault()): TaskItem {
    if (done || repeat == Repeat.Never || due <= 0) return copy(done = !done)
    var next = repeat.after(Instant.ofEpochMilli(due).atZone(zone))
    while (next.toInstant().toEpochMilli() <= now) next = repeat.after(next)
    return copy(due = next.toInstant().toEpochMilli(), reminded = 0)
}

private val TaskItem.waiting get() = !done && due > 0 && reminded != due

fun LauncherState.nextReminder(): Long =
    cards.filterIsInstance<Card.Tasks>().flatMap { it.items }.filter { it.waiting }.minOfOrNull { it.due } ?: 0

fun LauncherState.dueTasks(now: Long): List<TaskItem> =
    cards.filterIsInstance<Card.Tasks>().flatMap { it.items }.filter { it.waiting && it.due <= now }

fun LauncherState.markReminded(now: Long): LauncherState = copy(
    cards = cards.map { card ->
        if (card !is Card.Tasks) card else card.copy(items = card.items.map { if (it.waiting && it.due <= now) it.copy(reminded = it.due) else it })
    },
)

fun LauncherState.addTask(task: TaskItem, cardId: String): LauncherState {
    val home = cards.firstOrNull { it is Card.Tasks } ?: return copy(cards = cards + Card.Tasks(cardId, listOf(task)))
    return updateCard(home.id) { if (it is Card.Tasks) it.copy(items = it.items + task) else it }
}

data class TaskDraft(val text: String, val due: Long)

private val taskShape = Regex("""(?:task|todo|to-do|remind me to|remind me)\s+(\S.*)""", RegexOption.IGNORE_CASE)
private val noteShape = Regex("""note\s+(\S.*)""", RegexOption.IGNORE_CASE)
private val timeShape = Regex("""\s+(at\s+)?(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm)?$""", RegexOption.IGNORE_CASE)
private val dayShape = Regex("""\s+(?:on\s+)?(today|tonight|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday)$""", RegexOption.IGNORE_CASE)

fun parseNote(query: String): String? = noteShape.matchEntire(query.trim())?.groupValues?.get(1)?.trim()

fun parseTask(query: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): TaskDraft? {
    var text = taskShape.matchEntire(query.trim())?.groupValues?.get(1)?.trim() ?: return null
    var time: LocalTime? = null
    var day: String? = null
    repeat(2) {
        if (time == null) timeShape.find(text)?.let { match ->
            clock(match)?.let { found ->
                time = found
                text = text.removeRange(match.range)
            }
        }
        if (day == null) dayShape.find(text)?.let { match ->
            day = match.groupValues[1].lowercase()
            text = text.removeRange(match.range)
        }
    }
    text = text.trim()
    if (time == null && day == null) return TaskDraft(text, 0)
    val here = Instant.ofEpochMilli(now).atZone(zone)
    val at = time ?: when (day) {
        "tonight" -> LocalTime.of(20, 0)
        "today" -> LocalTime.of(18, 0)
        else -> LocalTime.of(9, 0)
    }
    val due = dayNamed(day, here.toLocalDate()).atTime(at).atZone(zone)
    return TaskDraft(text, (if (due.isAfter(here)) due else due.plusDays(1)).toInstant().toEpochMilli())
}

private fun dayNamed(name: String?, today: LocalDate): LocalDate = when (name) {
    null, "today", "tonight" -> today
    "tomorrow" -> today.plusDays(1)
    else -> today.with(TemporalAdjusters.next(DayOfWeek.valueOf(name.uppercase())))
}

private fun clock(match: MatchResult): LocalTime? {
    val (at, hour, minute, half) = match.destructured
    if (at.isEmpty() && minute.isEmpty() && half.isEmpty()) return null
    val given = hour.toInt()
    if (half.isNotEmpty() && given !in 1..12) return null
    val full = when {
        half.equals("am", true) -> given % 12
        half.equals("pm", true) -> given % 12 + 12
        given in 1..7 && !hour.startsWith("0") -> given + 12
        else -> given
    }
    return runCatching { LocalTime.of(full, minute.ifEmpty { "0" }.toInt()) }.getOrNull()
}

fun LauncherState.finishTask(id: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): LauncherState = copy(
    cards = cards.map { card ->
        if (card !is Card.Tasks) card else card.copy(items = card.items.map { if (it.id == id && !it.done) it.finish(now, zone) else it })
    },
)
