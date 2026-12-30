package dev.tessera.launcher

import dev.tessera.launcher.calendar.CalendarEvent
import dev.tessera.launcher.ui.cards.formatTimer
import dev.tessera.launcher.ui.cards.timeInWords
import dev.tessera.launcher.ui.tiles.glanceEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class GlanceTest {
    private val today = LocalDate.of(2026, 12, 30)
    private val zone = ZoneId.systemDefault()
    private val now = today.atTime(14, 0).atZone(zone).toInstant().toEpochMilli()

    private fun timed(date: LocalDate, hour: Int) = CalendarEvent(1, "Standup", date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli(), 0, false, "", 0)
    private fun allDay(date: LocalDate) = CalendarEvent(1, "Holiday", date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), 0, true, "", 0)
    private fun label(event: CalendarEvent) = glanceEvent(event, now, today, "15:00")

    @Test
    fun eventsSayWhenTheyAreTomorrow() {
        assertEquals("Holiday", label(allDay(today)))
        assertEquals("Tomorrow: Holiday", label(allDay(today.plusDays(1))))
        assertEquals("Now: Standup", label(timed(today, 13)))
        assertEquals("15:00 Standup", label(timed(today, 15)))
        assertEquals("Tomorrow 15:00 Standup", label(timed(today.plusDays(1), 13)))
    }

    @Test
    fun timeReadsAsWords() {
        assertEquals("twelve o'clock", timeInWords(0, 0))
        assertEquals("five oh seven", timeInWords(17, 7))
        assertEquals("eleven fifteen", timeInWords(11, 15))
        assertEquals("twelve forty", timeInWords(12, 40))
        assertEquals("nine fifty nine", timeInWords(21, 59))
    }

    @Test
    fun timerRoundsUpToWholeSeconds() {
        assertEquals("25:00", formatTimer(25 * 60_000L))
        assertEquals("0:01", formatTimer(1))
        assertEquals("0:00", formatTimer(0))
    }
}
