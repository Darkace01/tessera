package dev.tessera.launcher

import dev.tessera.launcher.data.*
import dev.tessera.launcher.data.Glyph
import dev.tessera.launcher.weather.Forecast
import dev.tessera.launcher.weather.HourForecast
import dev.tessera.launcher.weather.nextHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrawerLookTest {
    private fun drawer(id: String, name: String = id, locked: Boolean = false) = Drawer(id, name, listOf("$id/a#0"), locked = locked)

    @Test
    fun everyCategoryHasItsOwnGlyph() {
        val glyphs = DrawerCategory.entries.map { Drawer(it.drawerId, it.title).shownGlyph }
        assertEquals(glyphs.size, glyphs.toSet().size)
        assertEquals(Glyph.Chat, glyphs.first())
        assertEquals(Glyph.Box, glyphs.last())
    }

    @Test
    fun chosenGlyphWinsThenNameThenCategory() {
        assertEquals(Glyph.Moon, Drawer("auto:Social", "Games", glyph = Glyph.Moon).shownGlyph)
        assertEquals(Glyph.Gamepad, Drawer("auto:Social", "My games").shownGlyph)
        assertEquals(Glyph.Chat, Drawer("auto:Social", "Vrienden").shownGlyph)
        assertEquals(Glyph.Folder, Drawer("x", "Vrienden").shownGlyph)
    }

    @Test
    fun guessMatchesWholeWordsOnly() {
        assertEquals(Glyph.Briefcase, guessGlyph("Work, daily"))
        assertNull(guessGlyph("Homework"))
        assertNull(guessGlyph(""))
    }

    @Test
    fun appBoxStaysOffHomeUnlessWantedOrLocked() {
        val state = LauncherState(drawers = listOf(drawer("a"), drawer(APP_BOX_ID), drawer("b")))
        assertEquals(listOf("a", "b"), state.homeDrawers.map { it.id })
        assertEquals(3, state.copy(settings = Settings(showAppBox = true)).homeDrawers.size)
        assertEquals(2, LauncherState(drawers = listOf(drawer("a"), drawer(APP_BOX_ID, locked = true))).homeDrawers.size)
    }

    @Test
    fun movingADrawerSkipsTheHiddenAppBox() {
        val state = LauncherState(drawers = listOf(drawer("a"), drawer(APP_BOX_ID), drawer("b"))).shiftDrawer("b", -1)
        assertEquals(listOf("b", "a"), state.homeDrawers.map { it.id })
        assertEquals(3, state.drawers.size)
    }

    @Test
    fun sortingAgainKeepsIconsAndColours() {
        val app = AppEntry("com.chat/M#0", "com.chat", "M", 0, "Chat", DrawerCategory.Social)
        val before = LauncherState().reconcile(listOf(app)).updateDrawer("auto:Social") { it.copy(glyph = Glyph.Rocket, accent = 2) }
        val after = before.autoSortAll(listOf(app)).drawers.single()
        assertEquals(Glyph.Rocket, after.glyph)
        assertEquals(2, after.accent)
    }

    @Test
    fun unknownGlyphInAFileIsIgnored() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"drawers":[{"id":"a","name":"Work","glyph":"Hologram"}]}""")
        assertEquals(Glyph.Briefcase, state.drawers.single().shownGlyph)
    }

    @Test
    fun streakSurvivesUntilADayIsMissed() {
        val habit = Habit("h", "Walk", setOf(8, 9, 10))
        assertEquals(3, habit.streak(10))
        assertEquals(3, habit.streak(11))
        assertEquals(0, habit.streak(12))
        assertEquals(4, habit.toggle(11).streak(11))
        assertEquals(0, habit.toggle(9).toggle(10).streak(10))
    }

    @Test
    fun hoursStartAfterNow() {
        val hours = (0L..5L).map { HourForecast(it * 1_000, 0, it.toDouble()) }
        val forecast = Forecast(Place("x", 0.0, 0.0), 0, 0.0, 0, emptyList(), hours = hours)
        assertEquals(listOf(3L, 4L), forecast.nextHours(2_500, 2).map { it.time / 1_000 })
    }

    @Test
    fun weatherCodesPickGlyphs() {
        assertEquals(Glyph.Sun, weatherGlyph(0))
        assertEquals(Glyph.Moon, weatherGlyph(0, night = true))
        assertEquals(listOf(Glyph.Fog, Glyph.Rain, Glyph.Snow, Glyph.Rain, Glyph.Snow, Glyph.Storm), listOf(45, 61, 75, 81, 86, 95).map { weatherGlyph(it) })
    }
}
