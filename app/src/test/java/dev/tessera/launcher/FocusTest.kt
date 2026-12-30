package dev.tessera.launcher

import dev.tessera.launcher.data.BREAK_MILLIS
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.FocusSchedule
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.PinnedShortcut
import dev.tessera.launcher.data.TimerState
import dev.tessera.launcher.data.WORK_MILLIS
import dev.tessera.launcher.data.orderCards
import dev.tessera.launcher.data.togglePin
import dev.tessera.launcher.notify.ChatMessage
import dev.tessera.launcher.notify.Conversation
import dev.tessera.launcher.notify.goalLevel
import dev.tessera.launcher.notify.shouldAutoReply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class FocusTest {
    private val utc = ZoneOffset.UTC
    private val wednesday = LocalDate.of(2026, 12, 30)
    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = date.atTime(hour, minute).toInstant(utc).toEpochMilli()

    @Test
    fun scheduleRunsOnlyOnItsDaysAndHours() {
        val focus = FocusState(schedules = listOf(FocusSchedule("a")))
        assertEquals(at(wednesday, 17), focus.until(at(wednesday, 9), utc))
        assertEquals(0, focus.until(at(wednesday, 8, 59), utc))
        assertEquals(0, focus.until(at(wednesday, 17), utc))
        assertEquals(0, focus.until(at(wednesday.plusDays(3), 12), utc))
    }

    @Test
    fun overnightScheduleBelongsToTheDayItStarts() {
        val focus = FocusState(schedules = listOf(FocusSchedule("a", setOf(3), 22 * 60, 6 * 60)))
        assertEquals(at(wednesday.plusDays(1), 6), focus.until(at(wednesday, 23), utc))
        assertEquals(at(wednesday.plusDays(1), 6), focus.until(at(wednesday.plusDays(1), 5), utc))
        assertEquals(0, focus.until(at(wednesday, 5), utc))
    }

    @Test
    fun stoppingSkipsOnlyTheCurrentRun() {
        val stopped = FocusState(schedules = listOf(FocusSchedule("a"))).stop(at(wednesday, 10), utc)
        assertEquals(0, stopped.until(at(wednesday, 11), utc))
        assertEquals(at(wednesday.plusDays(1), 17), stopped.until(at(wednesday.plusDays(1), 10), utc))
    }

    @Test
    fun timerRunsPausesAndMovesToTheBreakOnce() {
        val running = TimerState().start(1_000)
        assertEquals(WORK_MILLIS - 5_000, running.pause(6_000).left)
        assertEquals(running, running.advance(2_000))
        val end = 1_000 + WORK_MILLIS
        val rest = running.advance(end)
        assertTrue(rest.resting)
        assertEquals(end + BREAK_MILLIS, rest.endsAt)
        assertEquals(TimerState(), rest.advance(end + BREAK_MILLIS))
        assertEquals(TimerState(), running.advance(end + 10 * BREAK_MILLIS))
    }

    @Test
    fun autoReplyOnlyAnswersFreshPersonalMessages() {
        val now = 10_000_000L
        val focus = FocusState(endsAt = Long.MAX_VALUE, allowed = setOf("ok"), replying = true)
        val chat = Conversation("1", "chat", "Ada", listOf(ChatMessage("Ada", "hi", now, false)))
        assertTrue(shouldAutoReply(focus, chat, now))
        assertFalse(shouldAutoReply(focus.copy(replying = false), chat, now))
        assertFalse(shouldAutoReply(focus.copy(endsAt = 0), chat, now))
        assertFalse(shouldAutoReply(focus, chat.copy(group = true), now))
        assertFalse(shouldAutoReply(focus, chat.copy(packageName = "ok"), now))
        assertFalse(shouldAutoReply(focus, chat.copy(title = "60 123"), now))
        assertFalse(shouldAutoReply(focus, chat, now + 600_000))
        assertFalse(shouldAutoReply(focus, chat.copy(messages = listOf(ChatMessage("", "yo", now, true))), now))
    }

    @Test
    fun goalWarnsNearAndAtTheLimit() {
        assertEquals(listOf(0, 1, 2), listOf(53L, 54L, 60L).map { goalLevel(it * 60_000, 60) })
        assertEquals(0, goalLevel(1_000_000, 0))
    }

    @Test
    fun pinningAddsTheCardOnceAndUnpins() {
        val pin = PinnedShortcut("mail", "compose", 0, "Compose")
        val state = LauncherState().togglePin(pin).togglePin(pin.copy(id = "inbox"))
        assertEquals(1, state.cards.count { it is Card.Shortcuts })
        assertEquals(listOf("inbox"), state.togglePin(pin).shortcuts.map { it.id })
    }

    @Test
    fun cardOrderKeepsUnlistedCardsLast() {
        val state = LauncherState(cards = listOf(Card.Note("a"), Card.Note("b"), Card.Note("c")))
        assertEquals(listOf("c", "a", "b"), state.orderCards(listOf("c", "a")).cards.map { it.id })
    }
}
