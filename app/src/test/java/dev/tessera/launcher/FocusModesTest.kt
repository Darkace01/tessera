package dev.tessera.launcher

import dev.tessera.launcher.data.AppPair
import dev.tessera.launcher.data.AppPrefs
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.Drawer
import dev.tessera.launcher.data.FocusMode
import dev.tessera.launcher.data.FocusSchedule
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Look
import dev.tessera.launcher.data.ThemeMode
import dev.tessera.launcher.data.during
import dev.tessera.launcher.guard.GuardPolicy
import dev.tessera.launcher.guard.PauseLog
import dev.tessera.launcher.guard.Verdict
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusModesTest {
    private val utc = ZoneOffset.UTC
    private val wednesday = LocalDate.of(2026, 12, 30)
    private val hour = 3_600_000L
    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = date.atTime(hour, minute).toInstant(utc).toEpochMilli()
    private val sleep = FocusMode("s", "Sleep", allowed = setOf("alarm"), replying = true, reply = "Asleep")
    private val work = FocusMode("w", "Work", drawers = setOf("d"), hiddenCards = setOf("media"), look = Look("Quiet", theme = ThemeMode.Black))

    @Test
    fun savedFocusFromBeforeModesStillWorks() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"focus":{"endsAt":5000,"allowed":["a"],"replying":true,"reply":"Busy"}}""")
        val mode = state.focus.modeAt(1_000)
        assertEquals("Focus", mode.name)
        assertEquals(setOf("a"), mode.allowed)
        assertEquals("Busy", state.during(1_000).focus.reply)
    }

    @Test
    fun startedModeWinsOverTheSchedule() {
        val focus = FocusState(modes = listOf(sleep, work), schedules = listOf(FocusSchedule("a", mode = "w")))
        val now = at(wednesday, 10)
        assertEquals("Work", focus.modeAt(now, utc).name)
        assertEquals("Sleep", focus.start(now, now + hour, "s", utc).modeAt(now + 1, utc).name)
    }

    @Test
    fun modeChangesAppsCardsAndLookOnlyWhileItRuns() {
        val now = at(wednesday, 10)
        val state = LauncherState(
            drawers = listOf(Drawer("d", "Work", listOf("mail/Main#0", "pair:p/pair#0"))),
            pairs = listOf(AppPair("p", "docs/Main#0", "chat/Main#0")),
            focus = FocusState(modes = listOf(work)).start(now, now + hour, "w", utc),
        )
        val shown = state.during(now + 1, utc)
        assertEquals(setOf("mail", "docs", "chat", "pair:p"), shown.focus.allowed + "pair:p")
        assertFalse(shown.cards.any { it is Card.Media })
        assertEquals(ThemeMode.Black, shown.settings.theme)
        assertSame(state, state.during(now + hour, utc))
    }

    @Test
    fun removingAModeLeavesItsHoursOnPlainFocus() {
        val focus = FocusState(modes = listOf(sleep), modeId = "s", schedules = listOf(FocusSchedule("a", mode = "s"))).removeMode("s")
        assertEquals(null, focus.schedules.single().mode)
        assertEquals("Focus", focus.modeAt(at(wednesday, 10), utc).name)
    }

    @Test
    fun editingPlainFocusKeepsTheOtherModes() {
        val focus = FocusState(modes = listOf(sleep)).updateMode("") { it.copy(allowed = setOf("x")) }.updateMode("s") { it.copy(name = "Night") }
        assertEquals(setOf("x"), focus.standard.allowed)
        assertEquals("Night", focus.modes.single().name)
    }

    @Test
    fun focusTimeIsLoggedPerDay() {
        val began = at(wednesday, 23)
        val running = FocusState().start(began, Long.MAX_VALUE, zone = utc)
        val log = running.stop(began + 3 * hour, utc).log
        assertEquals(hour, log[wednesday.toEpochDay()])
        assertEquals(2 * hour, log[wednesday.toEpochDay() + 1])
    }

    @Test
    fun scheduledFocusIsLoggedWithoutOpeningTheApp() {
        val focus = FocusState(schedules = listOf(FocusSchedule("a"))).settle(at(wednesday, 8), utc)
        assertEquals(8 * hour, focus.settle(at(wednesday, 20), utc).log[wednesday.toEpochDay()])
        val skipped = focus.stop(at(wednesday, 10), utc).settle(at(wednesday, 20), utc)
        assertEquals(hour, skipped.log[wednesday.toEpochDay()])
    }

    @Test
    fun pauseComesAfterLocksAndPassesOnce() {
        val prefs = AppPrefs(pauseSeconds = 5, locked = true)
        val state = LauncherState(appPrefs = mapOf("a/Main#0" to prefs))
        fun decide(unlocked: Boolean, waited: Boolean, exempt: Set<String> = emptySet()) = GuardPolicy.decide("a", state, 0, 0, unlocked, exempt, 1_000, waited)
        assertEquals(Verdict.NeedsUnlock, decide(unlocked = false, waited = false))
        assertEquals(Verdict.Pause, decide(unlocked = true, waited = false))
        assertEquals(Verdict.Allow, decide(unlocked = true, waited = true))
        assertEquals(Verdict.Allow, decide(unlocked = true, waited = false, exempt = setOf("a")))
    }

    @Test
    fun pauseIsNotAskedAgainWhileTheAppIsInUse() {
        val log = PauseLog(grace = 100)
        log.stay("a", 0)
        assertFalse(log.holds("a", 0))
        log.pass("a", 0)
        log.stay("a", 500)
        assertTrue(log.holds("a", 599))
        assertFalse(log.holds("a", 600))
    }
}
