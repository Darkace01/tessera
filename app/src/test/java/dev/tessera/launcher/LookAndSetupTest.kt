package dev.tessera.launcher

import androidx.compose.ui.graphics.Color
import dev.tessera.launcher.apps.IconMask
import dev.tessera.launcher.assist.Assistant
import dev.tessera.launcher.assist.pick
import dev.tessera.launcher.data.ASKED_LIMIT
import dev.tessera.launcher.data.AppPrefs
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.IconStyle
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Mark
import dev.tessera.launcher.data.MarkStyle
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.data.recordAsk
import dev.tessera.launcher.data.restore
import dev.tessera.launcher.data.withoutDeviceBindings
import dev.tessera.launcher.ui.cards.dotLines
import dev.tessera.launcher.ui.search.parseAlarm
import dev.tessera.launcher.ui.search.parseTimer
import dev.tessera.launcher.ui.search.spellTimer
import dev.tessera.launcher.ui.settings.Access
import dev.tessera.launcher.ui.settings.hexOf
import dev.tessera.launcher.ui.settings.nextScreen
import dev.tessera.launcher.ui.settings.parseHex
import dev.tessera.launcher.ui.theme.contrast
import dev.tessera.launcher.ui.theme.legible
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookAndSetupTest {
    private val opaque = 0xFF000000.toInt()
    private fun paint(color: Int) = IntArray(100) { opaque or color }

    @Test
    fun olderSettingsLoadWithoutIconBackgrounds() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"settings":{"iconStyle":"Mono"},"cards":[{"type":"note","id":"n","text":"Milk"}]}""")
        assertEquals(IconStyle.Lines, state.settings.iconStyle)
        assertFalse(state.settings.iconBackground)
        assertFalse(state.settings.drawerIconBackground)
        assertEquals(listOf(Card.Note("n", "Milk")), state.cards)
    }

    @Test
    fun bareIconsStayVisible() {
        val white = paint(0xFFFFFF)
        val red = paint(0xD01020)
        val navy = paint(0x000830)
        assertEquals(IconMask.Lift.Tint(0xD01020), (IconMask.lift(white, red, true) as IconMask.Lift.Tint).let { IconMask.Lift.Tint(it.colour and 0xFFFFFF) })
        assertEquals(IconMask.Lift.Ink, IconMask.lift(white, white, true))
        assertEquals(IconMask.Lift.Keep, IconMask.lift(red, white, true))
        assertEquals(IconMask.Lift.Tile, IconMask.lift(navy, white, true))
        assertEquals(IconMask.Lift.Keep, IconMask.lift(navy, white, false))
    }

    @Test
    fun chosenColoursAreAdjustedUntilTheyCanBeRead() {
        listOf(0xFF000000, 0xFF101020, 0xFFFFFFFF, 0xFFFFFF00, 0xFF3366CC, 0xFF808080).forEach { pick ->
            listOf(0xFF0E0F11, 0xFF000000, 0xFFF3F4F5, 0xFFF6E7C1, 0xFF204060, 0xFF777777).forEach { ground ->
                assertTrue(contrast(legible(Color(pick), Color(ground)), Color(ground)) >= 3f)
            }
        }
        assertEquals(Color(0xFFE0A030), legible(Color(0xFFE0A030), Color.Black))
    }

    @Test
    fun colourCodesRoundTrip() {
        assertEquals(0xFF12AB34.toInt(), parseHex("#12ab34"))
        assertEquals("12AB34", hexOf(0xFF12AB34.toInt()))
        assertNull(parseHex("12ab3"))
        assertNull(parseHex("12ab3z"))
        assertNull(parseHex("-12ab3"))
    }

    @Test
    fun smallIconsKeepRoomForNamesAndFingers() {
        assertEquals(68, Settings(iconSize = 20).cellWidth)
        assertEquals(52, Settings(iconSize = 20, showLabels = false).cellWidth)
        assertEquals(80, Settings(iconSize = 52).cellWidth)
        assertEquals(48, Settings(iconSize = 20).dockSlot)
        assertEquals(60, Settings(iconSize = 52).dockSlot)
    }

    @Test
    fun importantAppsAreCollected() {
        val mark = Mark(MarkStyle.Filled, 3)
        val state = LauncherState(appPrefs = mapOf("a" to AppPrefs(mark = mark), "b" to AppPrefs(label = "B")))
        assertEquals(mapOf("a" to mark), state.marks)
    }

    @Test
    fun setupMovesForwardThroughTheSettingsPages() {
        val all = Access.entries.toList()
        assertEquals(Access.Listener, nextScreen(all, null))
        assertEquals(Access.Usage, nextScreen(all - Access.Listener, Access.Listener))
        assertEquals(Access.Guard, nextScreen(listOf(Access.Calendar, Access.Guard), Access.Listener))
        assertNull(nextScreen(listOf(Access.Calendar, Access.Listener), Access.Guard))
    }

    @Test
    fun timersAndAlarmsAreUnderstood() {
        assertEquals(300, parseTimer("timer 5"))
        assertEquals(30, parseTimer("Timer 30s"))
        assertEquals(5_400, parseTimer("timer 90 min"))
        assertNull(parseTimer("timer 0"))
        assertNull(parseTimer("timer 99h"))
        assertNull(parseTimer("timers 5"))
        assertEquals("1 hour 30 minutes", spellTimer(5_400))
        assertEquals(LocalTime.of(19, 30), parseAlarm("alarm 7:30 pm"))
        assertEquals(LocalTime.of(0, 0), parseAlarm("alarm 12am"))
        assertEquals(LocalTime.of(6, 5), parseAlarm("alarm 6.05"))
        assertNull(parseAlarm("alarm 25"))
        assertNull(parseAlarm("alarm 13pm"))
    }

    @Test
    fun questionsAreRecentFirstWithoutRepeatsAndStayOutOfBackups() {
        val state = (1..20).fold(LauncherState()) { s, n -> s.recordAsk("q$n") }.recordAsk("q15")
        assertEquals(ASKED_LIMIT, state.asked.size)
        assertEquals(listOf("q15", "q20", "q19"), state.asked.take(3))
        assertTrue(state.withoutDeviceBindings().asked.isEmpty())
    }

    @Test
    fun restoringKeepsTheBestScoresAndSetup() {
        val current = LauncherState(setupSeen = true, scores = mapOf("Snake" to 9), asked = listOf("mine"))
        val restored = current.restore(LauncherState(scores = mapOf("Snake" to 4, "Pong" to 6)))
        assertEquals(mapOf("Snake" to 9, "Pong" to 6), restored.scores)
        assertTrue(restored.setupSeen)
        assertEquals(listOf("mine"), restored.asked)
    }

    @Test
    fun theDefaultAssistantIsUsedUntilAnotherIsChosen() {
        val main = Assistant("main", "Main", true, true)
        val other = Assistant("other", "Other", false, true)
        assertEquals(main, listOf(other, main).pick(null))
        assertEquals(other, listOf(main, other).pick("other"))
        assertEquals(main, listOf(main, other).pick("removed"))
        assertNull(emptyList<Assistant>().pick("other"))
    }

    @Test
    fun notesKeepTheirToDos() {
        val state = LauncherState(cards = listOf(Card.Note("n", "Shop", listOf(TaskItem("1", "Milk", true)))))
        val text = LauncherJson.encodeToString(LauncherState.serializer(), state)
        assertEquals(state.cards, LauncherJson.decodeFromString(LauncherState.serializer(), text).cards)
    }

    @Test
    fun dotClockLinesAreEven() {
        val lines = dotLines("12:34:56")
        assertEquals(7, lines.size)
        assertEquals(1, lines.map { it.length }.distinct().size)
    }

    @Test
    fun `the letter strip follows the first visible row`() {
        val starts = listOf(0, 4, 6, 11)
        val letters = listOf(0, 3, 4, 5, 6, 10).map { dev.tessera.launcher.search.letterAt(starts, 3, it) }
        assertEquals(listOf<Int?>(0, 0, 1, 1, 2, 2), letters)
        assertEquals(null, dev.tessera.launcher.search.letterAt(listOf(0), 0, 0))
    }
}
