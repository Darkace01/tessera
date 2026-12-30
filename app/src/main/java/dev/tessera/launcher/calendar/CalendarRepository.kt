package dev.tessera.launcher.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class CalendarEvent(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String,
    val color: Int,
) {
    val date: LocalDate get() = Instant.ofEpochMilli(begin).atZone(if (allDay) ZoneOffset.UTC else ZoneId.systemDefault()).toLocalDate()
    val uri: Uri get() = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)
}

class CalendarRepository(private val context: Context) {
    fun allowed() = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    suspend fun upcoming(days: Long = 7, limit: Int = 5): List<CalendarEvent> = withContext(Dispatchers.IO) {
        if (!allowed()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().let {
            ContentUris.appendId(it, now)
            ContentUris.appendId(it, now + days * 86_400_000L)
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
                while (c.moveToNext() && events.size < limit) {
                    val event = CalendarEvent(
                        id = c.getLong(0),
                        title = c.getString(1).orEmpty().ifBlank { "Untitled" },
                        begin = c.getLong(2),
                        end = c.getLong(3),
                        allDay = c.getInt(4) == 1,
                        location = c.getString(5).orEmpty(),
                        color = c.getInt(6),
                    )
                    val over = event.allDay && !Instant.ofEpochMilli(event.end).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
                    if (!over) events += event
                }
            }
        }
        events
    }
}
