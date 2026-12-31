package dev.tessera.launcher.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CalendarEvent(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String,
    val color: Int = 0,
) {
    val date: LocalDate get() = Instant.ofEpochMilli(begin).atZone(if (allDay) ZoneOffset.UTC else ZoneId.systemDefault()).toLocalDate()
    val uri: Uri get() = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)
}

fun CalendarEvent.days(): ClosedRange<LocalDate> {
    val zone = if (allDay) ZoneOffset.UTC else ZoneId.systemDefault()
    val last = Instant.ofEpochMilli(maxOf(begin, end - 1)).atZone(zone).toLocalDate()
    return date..last
}

fun monthDays(month: YearMonth, first: DayOfWeek): List<LocalDate> {
    val start = month.atDay(1).with(TemporalAdjusters.previousOrSame(first))
    val weeks = (ChronoUnit.DAYS.between(start, month.atEndOfMonth()) / 7 + 1).toInt()
    return List(weeks * 7) { start.plusDays(it.toLong()) }
}

class CalendarRepository(private val context: Context) {
    fun allowed() = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    suspend fun upcoming(days: Long = 7, limit: Int = 5): List<CalendarEvent> {
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        return read(now, now + days * 86_400_000L).filterNot { it.allDay && it.days().endInclusive.isBefore(today) }.take(limit)
    }

    suspend fun between(from: LocalDate, to: LocalDate): List<CalendarEvent> {
        val start = from.minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val end = to.plusDays(2).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return read(start, end).filter { event -> event.days().let { it.start <= to && it.endInclusive >= from } }
    }

    private suspend fun read(from: Long, to: Long): List<CalendarEvent> = withContext(Dispatchers.IO) {
        if (!allowed()) return@withContext emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().let {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
            it.build()
        }
        val columns = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DISPLAY_COLOR,
        )
        val events = ArrayList<CalendarEvent>()
        runCatching {
            context.contentResolver.query(uri, columns, "${CalendarContract.Instances.VISIBLE} = 1", null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
                while (c.moveToNext() && events.size < MAX_EVENTS) {
                    events += CalendarEvent(
                        id = c.getLong(0),
                        title = c.getString(1).orEmpty().ifBlank { "Untitled" },
                        begin = c.getLong(2),
                        end = c.getLong(3),
                        allDay = c.getInt(4) == 1,
                        location = c.getString(5).orEmpty(),
                        color = c.getInt(6),
                    )
                }
            }
        }
        events
    }

    private companion object {
        const val MAX_EVENTS = 600
    }
}
