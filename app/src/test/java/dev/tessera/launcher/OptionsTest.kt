package dev.tessera.launcher

import dev.tessera.launcher.calendar.CalendarEvent
import dev.tessera.launcher.calendar.days
import dev.tessera.launcher.calendar.monthDays
import dev.tessera.launcher.data.CalendarDesign
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.EventColour
import dev.tessera.launcher.data.FeedSource
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Look
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.SwipeDownAction
import dev.tessera.launcher.data.TileCell
import dev.tessera.launcher.data.TileSize
import dev.tessera.launcher.data.addFeed
import dev.tessera.launcher.data.look
import dev.tessera.launcher.data.markArticleRead
import dev.tessera.launcher.data.packTiles
import dev.tessera.launcher.data.readLook
import dev.tessera.launcher.data.readyLooks
import dev.tessera.launcher.data.saveLook
import dev.tessera.launcher.data.share
import dev.tessera.launcher.data.wearing
import dev.tessera.launcher.usage.countOpens
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionsTest {
    @Test
    fun smallTilesFillTheGapsBesideBigOnes() {
        val cells = packTiles(listOf(TileSize.Large, TileSize.Normal, TileSize.Normal, TileSize.Normal, TileSize.Wide), 4)
        assertEquals(listOf(TileCell(0, 0, 2, 2), TileCell(2, 0, 1, 1), TileCell(3, 0, 1, 1), TileCell(2, 1, 1, 1), TileCell(0, 2, 2, 1)), cells)
    }

    @Test
    fun tilesNeverOverlapOrLeaveTheGrid() {
        for (columns in 1..9) {
            val sizes = List(40) { TileSize.entries[(it * 7 + columns) % TileSize.entries.size] }
            val used = HashSet<Pair<Int, Int>>()
            packTiles(sizes, columns).forEach { cell ->
                assertTrue(cell.column >= 0 && cell.column + cell.columns <= columns)
                repeat(cell.rows) { y -> repeat(cell.columns) { x -> assertTrue(used.add(cell.column + x to cell.row + y)) } }
            }
        }
    }

    @Test
    fun monthsStartOnTheChosenWeekday() {
        val sunday = monthDays(YearMonth.of(2026, 8), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 7, 26), sunday.first())
        assertEquals(LocalDate.of(2026, 9, 5), sunday.last())
        assertEquals(28, monthDays(YearMonth.of(2027, 2), DayOfWeek.MONDAY).size)
        for (month in 1..12) DayOfWeek.entries.forEach { first ->
            val days = monthDays(YearMonth.of(2026, month), first)
            assertEquals(0, days.size % 7)
            assertTrue(LocalDate.of(2026, month, 1) in days && YearMonth.of(2026, month).atEndOfMonth() in days)
        }
    }

    @Test
    fun eventsCoverEveryDayTheyLast() {
        val zone = ZoneId.systemDefault()
        val day = LocalDate.of(2026, 5, 4)
        fun at(date: LocalDate, hour: Int) = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(day..day, CalendarEvent(1, "a", at(day, 9), at(day, 10), false, "").days())
        assertEquals(day..day, CalendarEvent(1, "a", at(day, 20), at(day.plusDays(1), 0), false, "").days())
        assertEquals(day..day.plusDays(1), CalendarEvent(1, "a", at(day, 20), at(day.plusDays(1), 2), false, "").days())
        fun utc(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(day..day.plusDays(2), CalendarEvent(1, "a", utc(day), utc(day.plusDays(3)), true, "").days())
        assertEquals(day..day, CalendarEvent(1, "a", at(day, 9), at(day, 9), false, "").days())
    }

    @Test
    fun looksSurviveSharing() {
        readyLooks.forEach { look ->
            assertEquals(look, readLook("Hey, try this!\n" + look.share() + "\nSent from my phone"))
            assertEquals(look, Settings().wearing(look).look(look.name))
        }
        assertNull(readLook("nothing here"))
        assertNull(readLook("{\"theme\":\"Dark\"}"))
        assertNull(readLook("{" + "x".repeat(9_000) + "}"))
    }

    @Test
    fun changingTheLookKeepsTheIconSize() {
        readyLooks.forEach { look -> assertEquals(64, Settings(iconSize = 64).wearing(look).iconSize) }
        assertEquals(Look("Old"), readLook("""{"name":"Old","iconSize":90}"""))
    }

    @Test
    fun eachSideHasItsOwnSwipeDown() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"settings":{"swipeDown":"Nothing"}}""")
        assertEquals(SwipeDownAction.Notifications, state.settings.pullDown(left = true))
        assertEquals(SwipeDownAction.Nothing, state.settings.pullDown(left = false))
        assertEquals(SwipeDownAction.Search, Settings().pullDown(left = false))
    }

    @Test
    fun sharedLooksCannotBreakTheScreen() {
        val worn = Settings().wearing(Look("x", corners = -5, gap = 400, cardOpacity = 0f, textScale = 40f, accent = 99))
        assertEquals(0, worn.corners)
        assertEquals(16, worn.gap)
        assertEquals(0.2f, worn.cardOpacity)
        assertEquals(1.5f, worn.textScale)
        assertEquals("Shared look", readLook("{\"name\":\"  \"}")?.name)
        assertEquals(1, LauncherState().saveLook(Look("a")).saveLook(Look("a", gap = 9)).looks.size)
    }

    @Test
    fun olderCardsKeepWorkingAndGetTheDefaults() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"cards":[{"type":"calendar","id":"c"},{"type":"weather","id":"w"}]}""")
        assertEquals(listOf(Card.Calendar("c"), Card.Weather("w")), state.cards)
        val calendar = Card.Calendar("c", CalendarDesign.Planner, EventColour.Custom, 123)
        val saved = LauncherJson.encodeToString(LauncherState.serializer(), LauncherState(cards = listOf(calendar)))
        assertEquals(calendar, LauncherJson.decodeFromString(LauncherState.serializer(), saved).cards.single())
    }

    @Test
    fun feedsAreUniqueAndReadMarksAreCapped() {
        val feed = FeedSource("https://a.example/rss", "A")
        assertEquals(1, LauncherState().addFeed(feed).addFeed(feed.copy(title = "B")).feeds.size)
        val state = (1..500).fold(LauncherState()) { s, n -> s.markArticleRead("$n") }
        assertEquals(400, state.readArticles.size)
        assertEquals("500", state.readArticles.last())
    }

    @Test
    fun movingBetweenScreensOfOneAppIsOneOpen() {
        assertEquals(2, countOpens(listOf("a", "a", "b", "a", "a"), "a"))
        assertEquals(0, countOpens(emptyList(), "a"))
        assertEquals(2, countOpens(listOf("a", "off", "a"), "a"))
    }
}
