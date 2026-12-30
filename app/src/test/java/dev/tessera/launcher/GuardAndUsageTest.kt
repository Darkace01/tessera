package dev.tessera.launcher

import dev.tessera.launcher.data.AppPrefs
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.guard.GuardPolicy
import dev.tessera.launcher.guard.Verdict
import dev.tessera.launcher.notify.ChatMessage
import dev.tessera.launcher.notify.mergeMessages
import dev.tessera.launcher.usage.ForegroundEvent
import dev.tessera.launcher.usage.SCREEN_OFF
import dev.tessera.launcher.usage.foregroundTime
import dev.tessera.launcher.usage.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class GuardAndUsageTest {
    private val app = "com.app"
    private val key = "com.app/Main#0"
    private val minute = 60_000L

    private fun decide(state: LauncherState, used: Long = 0, extra: Int = 0, unlocked: Boolean = false, exempt: Set<String> = emptySet()) =
        GuardPolicy.decide(app, state, used, extra, unlocked, exempt, now = 1_000)

    @Test
    fun lockNeedsUnlock() {
        val state = LauncherState(appPrefs = mapOf(key to AppPrefs(locked = true)))
        assertEquals(Verdict.NeedsUnlock, decide(state))
        assertEquals(Verdict.Allow, decide(state, unlocked = true))
        assertEquals(Verdict.NeedsUnlock, decide(state, exempt = setOf(app)))
    }

    @Test
    fun limitAndExtension() {
        val state = LauncherState(appPrefs = mapOf(key to AppPrefs(limitMinutes = 10)))
        assertEquals(Verdict.Allow, decide(state, used = 10 * minute - 1))
        assertEquals(Verdict.LimitReached, decide(state, used = 10 * minute))
        assertEquals(Verdict.Allow, decide(state, used = 10 * minute, extra = 5))
    }

    @Test
    fun focusBlocksAllButAllowedAndExempt() {
        val state = LauncherState(focus = FocusState(endsAt = 2_000, allowed = emptySet()))
        assertEquals(Verdict.OutsideFocus, decide(state))
        assertEquals(Verdict.Allow, decide(state, exempt = setOf(app)))
        assertEquals(Verdict.Allow, decide(state.copy(focus = FocusState(2_000, setOf(app)))))
        assertEquals(Verdict.Allow, decide(state.copy(focus = FocusState(1_000))))
    }

    private fun on(name: String, time: Long, cls: String = "A") = ForegroundEvent(name, cls, true, time)
    private fun off(name: String, time: Long, cls: String = "A") = ForegroundEvent(name, cls, false, time)
    private fun screenOff(time: Long) = ForegroundEvent(SCREEN_OFF, "", false, time)

    @Test
    fun countsAcrossActivitySwitches() {
        val events = listOf(on("a", 10), on("a", 20, "B"), off("a", 21), off("a", 50, "B"))
        assertEquals(mapOf("a" to 40L), foregroundTime(events, 0, 100))
    }

    @Test
    fun appOpenAtMidnightCountsFromMidnight() {
        assertEquals(mapOf("a" to 30L, "b" to 60L), foregroundTime(listOf(off("a", 30), on("b", 40)), 0, 100))
    }

    @Test
    fun screenOffEndsTheSession() {
        val events = listOf(on("a", 10), screenOff(30), off("a", 90), on("a", 95))
        assertEquals(mapOf("a" to 25L), foregroundTime(events, 0, 100))
    }

    @Test
    fun durations() {
        assertEquals("<1m", formatDuration(59_999))
        assertEquals("59m", formatDuration(59 * minute))
        assertEquals("2h", formatDuration(120 * minute))
        assertEquals("2h 5m", formatDuration(125 * minute))
    }

    private fun message(text: String, time: Long, mine: Boolean = false, pending: Boolean = false) = ChatMessage("x", text, time, mine, pending)

    @Test
    fun mergeDropsRepeatsAndKeepsOrder() {
        val merged = mergeMessages(listOf(message("a", 1), message("b", 2)), listOf(message("b", 2), message("c", 3)))
        assertEquals(listOf("a", "b", "c"), merged.map { it.text })
    }

    @Test
    fun echoedReplyReplacesThePendingOne() {
        val pending = listOf(message("hi", 1), message("ok", 5, mine = true, pending = true))
        val merged = mergeMessages(pending, listOf(message("hi", 1), message("ok", 6, mine = true)))
        assertEquals(listOf("hi", "ok"), merged.map { it.text })
        val unechoed = mergeMessages(pending, listOf(message("next", 7)))
        assertEquals(listOf("hi", "ok", "next"), unechoed.map { it.text })
    }

    @Test
    fun secondIdenticalReplyIsKeptUntilEchoed() {
        val state = listOf(message("ok", 5, mine = true), message("ok", 9, mine = true, pending = true))
        assertEquals(2, mergeMessages(state, listOf(message("ok", 5, mine = true))).size)
        assertEquals(2, mergeMessages(state, listOf(message("ok", 5, mine = true), message("ok", 10, mine = true))).size)
    }
}
