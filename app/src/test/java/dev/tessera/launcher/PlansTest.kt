package dev.tessera.launcher

import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.AppPair
import dev.tessera.launcher.data.BackupPace
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.Digest
import dev.tessera.launcher.data.Drawer
import dev.tessera.launcher.data.DrawerCategory
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.data.Habit
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Repeat
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.data.addPair
import dev.tessera.launcher.data.addTask
import dev.tessera.launcher.data.autoBackupName
import dev.tessera.launcher.data.autoSortAll
import dev.tessera.launcher.data.backupDue
import dev.tessera.launcher.data.backupText
import dev.tessera.launcher.data.dueTasks
import dev.tessera.launcher.data.finish
import dev.tessera.launcher.data.finishTask
import dev.tessera.launcher.data.forgetPackage
import dev.tessera.launcher.data.markReminded
import dev.tessera.launcher.data.moveApp
import dev.tessera.launcher.data.nextReminder
import dev.tessera.launcher.data.orderShownCards
import dev.tessera.launcher.data.parseNote
import dev.tessera.launcher.data.parseTask
import dev.tessera.launcher.data.reconcile
import dev.tessera.launcher.data.review
import dev.tessera.launcher.data.staleBackups
import dev.tessera.launcher.usage.DayUsage
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlansTest {
    private val utc = ZoneOffset.UTC
    private val thursday = LocalDate.of(2026, 12, 31)
    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = date.atTime(hour, minute).toInstant(utc).toEpochMilli()
    private val now = at(thursday, 10)

    private fun plan(query: String) = parseTask(query, now, utc)?.let { it.text to it.due.takeIf { due -> due > 0 }?.let { due -> LocalDateTime.ofEpochSecond(due / 1_000, 0, utc).toString() } }

    @Test
    fun tasksAreReadFromSearch() {
        assertEquals("buy milk" to null, plan("task buy milk"))
        assertEquals("buy 2" to null, plan("task buy 2"))
        assertEquals("call Ada" to "2027-01-01T09:00", plan("remind me to call Ada tomorrow"))
        assertEquals("call Ada" to "2027-01-01T17:00", plan("todo call Ada tomorrow at 5"))
        assertEquals("call Ada" to "2027-01-01T17:30", plan("todo call Ada at 5:30pm tomorrow"))
        assertEquals("gym" to "2027-01-01T08:00", plan("task gym at 8"))
        assertEquals("gym" to "2026-12-31T20:00", plan("task gym tonight"))
        assertEquals("bins" to "2027-01-07T09:00", plan("task bins thursday"))
        assertNull(plan("task"))
        assertNull(plan("taskbar"))
        assertEquals("oat milk", parseNote("note oat milk"))
        assertNull(parseNote("notebook"))
    }

    @Test
    fun repeatingTasksMoveToTheirNextDay() {
        val friday = at(LocalDate.of(2027, 1, 1), 9)
        assertEquals(at(LocalDate.of(2027, 1, 4), 9), TaskItem("a", "x", due = friday, repeat = Repeat.Weekdays).finish(friday, utc).due)
        val late = TaskItem("a", "x", due = at(thursday.minusDays(3), 9), repeat = Repeat.Daily, reminded = 1).finish(now, utc)
        assertEquals(at(thursday.plusDays(1), 9), late.due)
        assertFalse(late.done)
        assertEquals(0, late.reminded)
        assertTrue(TaskItem("a", "x", due = friday).finish(now, utc).done)
        assertTrue(TaskItem("a", "x", repeat = Repeat.Daily).finish(now, utc).done)
    }

    @Test
    fun remindersFireOnceEach() {
        val items = listOf(TaskItem("a", "x", due = 100), TaskItem("b", "y", due = 200), TaskItem("c", "z", done = true, due = 50), TaskItem("d", "w"))
        val state = LauncherState(cards = listOf(Card.Tasks("t", items)))
        assertEquals(100, state.nextReminder())
        assertEquals(listOf("a"), state.dueTasks(150).map { it.id })
        val told = state.markReminded(150)
        assertTrue(told.dueTasks(150).isEmpty())
        assertEquals(200, told.nextReminder())
        assertEquals(0, told.markReminded(200).nextReminder())
    }

    @Test
    fun quickTasksMakeACardWhenThereIsNone() {
        val state = LauncherState(cards = emptyList()).addTask(TaskItem("a", "x"), "new").addTask(TaskItem("b", "y"), "other")
        assertEquals(listOf("a", "b"), (state.cards.single() as Card.Tasks).items.map { it.id })
    }

    @Test
    fun oldTasksAndCardsStillLoad() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"cards":[{"type":"tasks","id":"t","items":[{"id":"a","text":"Milk"}]}]}""")
        assertEquals(TaskItem("a", "Milk"), (state.cards.single() as Card.Tasks).items.single())
        assertFalse(state.digest.on)
    }

    private fun app(name: String) = AppEntry("$name/Main#0", name, "Main", 0, name, DrawerCategory.Other)

    @Test
    fun pairsSitBesideTheirFirstAppAndLeaveWithEither() {
        val pair = AppPair("p", "a/Main#0", "b/Main#0")
        val installed = listOf(app("a"), app("b"), app("c"))
        val state = LauncherState(drawers = listOf(Drawer("d", "D", installed.map { it.key }))).addPair(pair)
        assertEquals(listOf("a/Main#0", pair.key, "b/Main#0", "c/Main#0"), state.drawers.single().apps)
        assertEquals(state, state.reconcile(installed))
        assertEquals("a + b", pair.entry(installed.associateBy { it.key })?.label)
        assertNull(pair.entry(mapOf("a/Main#0" to app("a"))))
        val without = state.forgetPackage("b#0")
        assertTrue(without.pairs.isEmpty())
        assertEquals(listOf("a/Main#0", "c/Main#0"), without.drawers.single().apps)
    }

    @Test
    fun lockedDrawersAlsoLockBothAppsOfAPair() {
        val pair = AppPair("p", "a/Main#0", "b/Main#0")
        val locked = LauncherState(drawers = listOf(Drawer("d", "D", listOf(pair.key), locked = true), Drawer("e", "E", listOf("a/Main#0", "b/Main#0"))), pairs = listOf(pair))
        assertEquals(setOf("a", "b"), locked.lockedPackages)
        assertEquals(setOf("a/Main#0", "b/Main#0"), locked.moveApp(pair.key, "e").appPrefs.filterValues { it.locked }.keys)
    }

    @Test
    fun sortingAllAppsAgainKeepsPairs() {
        val installed = listOf(app("a"), app("b"))
        val pair = AppPair("p", "a/Main#0", "b/Main#0")
        val state = LauncherState(drawers = listOf(Drawer("d", "D", installed.map { it.key }))).addPair(pair).autoSortAll(installed)
        assertEquals(listOf(pair), state.pairs)
        assertEquals(listOf("a/Main#0", pair.key, "b/Main#0"), state.drawers.single().apps)
    }

    @Test
    fun movingCardsLeavesOnesHiddenByFocusInPlace() {
        val state = LauncherState(cards = listOf(Card.Note("a"), Card.Note("hidden"), Card.Note("b"), Card.Note("c")))
        assertEquals(listOf("c", "hidden", "a", "b"), state.orderShownCards(listOf("c", "a", "b")).cards.map { it.id })
    }

    @Test
    fun doneOnAReminderFinishesOnlyThatTaskOnce() {
        val state = LauncherState(cards = listOf(Card.Tasks("t", listOf(TaskItem("a", "x", due = 5), TaskItem("b", "y", due = 5)))))
        val once = state.finishTask("a", now, utc)
        assertEquals(listOf(true, false), (once.cards.single() as Card.Tasks).items.map { it.done })
        assertEquals(once, once.finishTask("a", now, utc))
    }

    @Test
    fun digestHoldsUntilTheNextTimeAndLetsTheDeliveryThrough() {
        val digest = Digest(true, setOf("news"), listOf(12 * 60, 18 * 60))
        val noon = at(thursday, 12)
        assertEquals(noon, digest.holdUntil("news", now, null, utc))
        assertNull(digest.holdUntil("chat", now, null, utc))
        assertNull(digest.copy(on = false).holdUntil("news", now, null, utc))
        assertNull(digest.holdUntil("news", noon + 5_000, noon, utc))
        assertEquals(at(thursday, 18), digest.holdUntil("news", noon + 600_000, noon, utc))
        assertEquals(at(thursday.plusDays(1), 12), digest.holdUntil("news", at(thursday, 19), null, utc))
        assertNull(digest.copy(times = emptyList()).holdUntil("news", now, null, utc))
    }

    @Test
    fun backupsRunOnTimeAndOnlyOldAutomaticOnesGo() {
        assertFalse(backupDue(BackupPace.Off, null, thursday))
        assertTrue(backupDue(BackupPace.Daily, null, thursday))
        assertFalse(backupDue(BackupPace.Daily, thursday, thursday))
        assertTrue(backupDue(BackupPace.Weekly, thursday.minusDays(7), thursday))
        assertFalse(backupDue(BackupPace.Weekly, thursday.minusDays(6), thursday))
        val names = (0L..6L).map { autoBackupName(thursday.minusDays(it)) }
        assertEquals(names.takeLast(2), staleBackups(names.shuffled() + "tessera-2020-01-01.json" + "photo.jpg"))
    }

    @Test
    fun backupsKeepPairsAndTasks() {
        val state = LauncherState(pairs = listOf(AppPair("p", "a", "b")), cards = listOf(Card.Tasks("t", listOf(TaskItem("a", "x", due = 5, repeat = Repeat.Weekly))), Card.Review("r")))
        val saved = LauncherJson.decodeFromString(LauncherState.serializer(), state.backupText())
        assertEquals(state.pairs, saved.pairs)
        assertEquals(state.cards, saved.cards)
    }

    @Test
    fun reviewCoversTheLastSevenDays() {
        val today = thursday.toEpochDay()
        val hour = 3_600_000L
        val usage = (6L downTo 0L).map { DayUsage(thursday.minusDays(it), (it + 1) * hour) }
        val state = LauncherState(
            settings = Settings(goalMinutes = 180),
            focus = FocusState(log = mapOf(today to hour, today - 6 to hour, today - 7 to hour), loggedUntil = now),
            cards = listOf(Card.Habits("h", listOf(Habit("a", "Read", setOf(today, today - 1, today - 9))))),
        )
        val review = state.review(usage, now, utc)
        assertEquals(4 * hour, review.screen)
        assertEquals(thursday.minusDays(1), review.lightest?.date)
        assertEquals(3, review.inGoal)
        assertEquals(2 * hour, review.focus)
        assertEquals(2, review.habits.single().days)
        assertNull(LauncherState().review(emptyList(), now, utc).lightest)
    }
}
