package dev.tessera.launcher

import dev.tessera.launcher.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutOpsTest {
    private fun app(name: String, category: DrawerCategory = DrawerCategory.Other, cls: String = "Main", user: Long = 0) =
        AppEntry(appKey("com.$name", cls, user), "com.$name", cls, user, name, category)

    private val chat = app("chat", DrawerCategory.Social)
    private val bank = app("bank", DrawerCategory.Finance)
    private val odd = app("odd")
    private val base = LauncherState().reconcile(listOf(chat, bank, odd))

    private fun LauncherState.apps(id: String) = drawers.first { it.id == id }.apps

    @Test
    fun newAppsLandInTheirCategory() {
        assertEquals(listOf("Social", "Finance", "App box"), base.drawers.map { it.name })
        assertEquals(listOf(chat.key), base.apps("auto:Social"))
    }

    @Test
    fun withoutAutoSortNewAppsGoToTheBox() {
        val state = LauncherState(settings = Settings(autoSort = false)).reconcile(listOf(chat, bank))
        assertEquals(listOf(APP_BOX_ID), state.drawers.map { it.id })
    }

    @Test
    fun reconcileIsStable() {
        assertSame(base, base.reconcile(listOf(chat, bank, odd)))
        assertSame(base, base.reconcile(emptyList()))
    }

    @Test
    fun appMissingDuringUpdateKeepsItsPlace() {
        val moved = base.moveApp(chat.key, "auto:Finance")
        val during = moved.reconcile(listOf(bank, odd))
        assertEquals(moved.drawers, during.reconcile(listOf(chat, bank, odd)).drawers)
    }

    @Test
    fun changedLauncherActivityKeepsPlaceLockAndFavourite() {
        val state = base.updateApp(chat.key) { it.copy(locked = true, hidden = true) }.addFavourite(chat.key).moveApp(chat.key, "auto:Finance")
        val renamed = app("chat", DrawerCategory.Social, cls = "OtherIcon")
        val next = state.reconcile(listOf(renamed, bank, odd))
        assertEquals(listOf(bank.key, renamed.key), next.apps("auto:Finance"))
        assertEquals(listOf(renamed.key), next.favourites)
        assertTrue("com.chat" in next.lockedPackages)
        assertTrue(renamed.key in next.hiddenKeys)
    }

    @Test
    fun removedAppIsForgottenButItsLockSurvivesReinstall() {
        val next = base.updateApp(chat.key) { it.copy(locked = true) }.addFavourite(chat.key).forgetPackage(chat.profileKey)
        assertTrue(next.drawers.none { chat.key in it.apps })
        assertTrue(next.favourites.isEmpty())
        assertTrue("com.chat" in next.lockedPackages)
    }

    @Test
    fun workAndPersonalCopiesAreSeparate() {
        val work = app("chat", DrawerCategory.Social, user = 10)
        val state = LauncherState().reconcile(listOf(chat, work)).forgetPackage(work.profileKey)
        assertEquals(listOf(chat.key), state.apps("auto:Social"))
    }

    @Test
    fun movingInsertsBeforeTargetAndNeverDuplicates() {
        val state = base.moveApp(chat.key, "auto:Finance", bank.key)
        assertEquals(listOf(chat.key, bank.key), state.apps("auto:Finance"))
        assertEquals(3, state.drawers.sumOf { it.apps.size })
        assertSame(base, base.moveApp(chat.key, "missing"))
    }

    @Test
    fun locksCannotBeShedByMovingDeletingOrResorting() {
        val locked = base.updateDrawer("auto:Finance") { it.copy(locked = true) }
        assertTrue("com.bank" in locked.moveApp(bank.key, "auto:Social").lockedPackages)
        assertTrue("com.bank" in locked.deleteDrawer("auto:Finance").lockedPackages)
        assertTrue("com.bank" in locked.autoSortAll(listOf(chat, bank, odd)).lockedPackages)
    }

    @Test
    fun deletingDrawerMovesAppsToTheBox() {
        val state = base.deleteDrawer("auto:Social")
        assertEquals(listOf(odd.key, chat.key), state.apps(APP_BOX_ID))
        assertSame(state, state.deleteDrawer(APP_BOX_ID))
    }

    @Test
    fun reorderStopsAtTheEdges() {
        assertSame(base, base.shiftDrawer("auto:Social", -1))
        assertEquals("auto:Finance", base.shiftDrawer("auto:Social", 1).drawers.first().id)
    }

    @Test
    fun suggestionsPreferThisTimeOfDayAndSkipHidden() {
        var state = base
        repeat(5) { state = state.recordLaunch(chat.key, 9) }
        repeat(3) { state = state.recordLaunch(bank.key, 21) }
        val all = listOf(chat, bank, odd)
        assertEquals(listOf(chat, bank), state.suggestions(all, 9, 4))
        assertEquals(listOf(bank, chat), state.suggestions(all, 21, 4))
        assertEquals(listOf(chat), state.updateApp(bank.key) { it.copy(hidden = true) }.suggestions(all, 21, 4))
        val docked = state.addFavourite(bank.key)
        assertEquals(listOf(chat), docked.suggestions(all, 21, 4))
        assertEquals(listOf(bank, chat), docked.copy(settings = docked.settings.copy(suggestDocked = true)).suggestions(all, 21, 4))
    }

    @Test
    fun backupRoundTripsAndKeepsLocalWidgets() {
        val widget = Card.Widget("w", 12, 200)
        val note = Card.Note("n", "héllo \"quotes\"")
        val source = base.copy(cards = listOf(note, widget), focus = FocusState(Long.MAX_VALUE, setOf("com.chat")))
        val text = LauncherJson.encodeToString(LauncherState.serializer(), source.withoutDeviceBindings())
        val restored = LauncherState(cards = listOf(widget)).restore(LauncherJson.decodeFromString(LauncherState.serializer(), text))
        assertEquals(listOf(note, widget), restored.cards)
        assertEquals(base.drawers, restored.drawers)
        assertFalse(restored.focus.isActive(0))
    }

    @Test
    fun unknownFieldsAndEnumsFromNewerVersionsAreTolerated() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"future":1,"settings":{"theme":"Neon","iconSize":60}}""")
        assertEquals(ThemeMode.System, state.settings.theme)
        assertEquals(60, state.settings.iconSize)
    }

    @Test
    fun categorizerUsesSystemCategoryThenNames() {
        assertEquals(DrawerCategory.Games, Categorizer.categorize("com.bank.run", "Bank Run", 0))
        assertEquals(DrawerCategory.Social, Categorizer.categorize("com.whatsapp", "WhatsApp", -1))
        assertEquals(DrawerCategory.Finance, Categorizer.categorize("co.uk.getmondo", "Monzo Bank", -1))
        assertEquals(DrawerCategory.Other, Categorizer.categorize("com.unknown.thing", "Thing", -1))
    }

    @Test
    fun categorizerSortsAppsTheStoreLabelsLoosely() {
        fun check(expected: DrawerCategory, packageName: String, label: String, system: Int) =
            assertEquals(packageName, expected, Categorizer.categorize(packageName, label, system))
        check(DrawerCategory.Tools, "com.microsoft.emmx", "Edge", 4)
        check(DrawerCategory.Tools, "com.brave.browser", "Brave", 4)
        check(DrawerCategory.Tools, "com.sec.android.app.sbrowser", "Internet", 4)
        check(DrawerCategory.Tools, "com.android.chrome", "Chrome", 4)
        check(DrawerCategory.Tools, "ch.protonvpn.android", "Proton VPN", 7)
        check(DrawerCategory.Tools, "com.sec.android.app.samsungapps", "Galaxy Store", -1)
        check(DrawerCategory.Games, "com.google.android.play.games", "Play Games", 4)
        check(DrawerCategory.Media, "com.mixlr.android", "Mixlr", 4)
        check(DrawerCategory.Media, "bbc.iplayer.android", "BBC iPlayer", -1)
        check(DrawerCategory.Media, "com.netflix.mediaclient", "Netflix", -1)
        check(DrawerCategory.Finance, "com.gtbank.gtworldv1", "GTWorld", 7)
        check(DrawerCategory.Finance, "piuk.blockchain.android", "Blockchain.com", 7)
        check(DrawerCategory.Social, "com.google.android.dialer", "Phone", 7)
        check(DrawerCategory.Social, "com.facebook.katana", "Facebook", 4)
        check(DrawerCategory.Social, "com.example.meetups", "Hangout", 4)
        check(DrawerCategory.Productivity, "com.facebook.aura", "Muse", 7)
        check(DrawerCategory.Productivity, "com.google.android.gm", "Gmail", 4)
        check(DrawerCategory.Travel, "de.flixbus.app", "FlixBus", -1)
        check(DrawerCategory.Shopping, "com.amazon.mShop.android.shopping", "Amazon", -1)
    }

    @Test
    fun newSortRulesMoveOnlyAppsLeftWhereTheOldRulesPutThem() {
        val edge = app("edge", DrawerCategory.Social)
        val radio = app("radio", DrawerCategory.Social)
        val old = listOf(chat, edge, radio, bank)
        val state = LauncherState().reconcile(old).moveApp(radio.key, "auto:Finance")
        val now = listOf(chat, edge.copy(category = DrawerCategory.Tools), radio.copy(category = DrawerCategory.Media), bank)
        val next = state.applySortRules(old, now).reconcile(now)
        assertEquals(listOf(chat.key), next.apps("auto:Social"))
        assertEquals(listOf(edge.key), next.apps("auto:Tools"))
        assertEquals(listOf(bank.key, radio.key), next.apps("auto:Finance"))
        val movedBack = next.moveApp(edge.key, "auto:Social")
        assertSame(movedBack, movedBack.applySortRules(old, now).reconcile(now))
    }

    @Test
    fun newSortRulesKeepLocksAndRespectManualSorting() {
        val old = listOf(chat, bank)
        val now = listOf(chat.copy(category = DrawerCategory.Tools), bank)
        val locked = LauncherState().reconcile(old).updateDrawer("auto:Social") { it.copy(locked = true) }
        assertTrue("com.chat" in locked.applySortRules(old, now).reconcile(now).lockedPackages)
        val manual = LauncherState().reconcile(old).copy(settings = Settings(autoSort = false))
        assertEquals(manual.drawers, manual.applySortRules(old, now).reconcile(now).drawers)
        assertEquals(manual.drawers, manual.applySortRules(emptyList(), now).reconcile(now).drawers)
    }

    @Test
    fun dockIsFilledOnceAndNeverOverwritesPins() {
        val seeded = base.seedDock { listOf(chat.key, bank.key) }
        assertEquals(listOf(chat.key, bank.key), seeded.favourites)
        val emptied = seeded.removeFavourite(chat.key).removeFavourite(bank.key)
        assertSame(emptied, emptied.seedDock { listOf(chat.key) })
        assertEquals(listOf(odd.key), base.addFavourite(odd.key).seedDock { listOf(chat.key) }.favourites)
    }

    @Test
    fun iconsDefaultToLinesForExistingUsersToo() {
        val state = LauncherJson.decodeFromString(LauncherState.serializer(), """{"settings":{"greyscaleIcons":true,"iconSize":60}}""")
        assertEquals(IconStyle.Lines, state.settings.iconStyle)
        assertEquals(60, state.settings.iconSize)
    }

    @Test
    fun dockAppsCanBeReordered() {
        val state = base.addFavourite(chat.key).addFavourite(bank.key).addFavourite(odd.key)
        assertEquals(listOf(bank.key, chat.key, odd.key), state.orderFavourites(listOf(bank.key, chat.key, odd.key)).favourites)
        assertEquals(listOf(odd.key, chat.key, bank.key), state.orderFavourites(listOf(odd.key, "missing")).favourites)
    }

    @Test
    fun drawersSortByShownNameAndByUse() {
        val apps = listOf(app("beta"), app("alpha"), app("gamma"))
        val state = LauncherState().reconcile(apps).moveApp(apps[2].key, APP_BOX_ID, apps[1].key).updateApp(apps[1].key) { it.copy(label = "Zulu") }
        assertEquals(listOf(apps[0].key, apps[2].key, apps[1].key), state.sortDrawerByName(APP_BOX_ID, apps).apps(APP_BOX_ID))
        val used = state.recordLaunch(apps[2].key, 9)
        assertEquals(apps[2].key, used.sortDrawerByUse(APP_BOX_ID).apps(APP_BOX_ID).first())
    }

    @Test
    fun allDrawersCollapseAndOpen() {
        assertTrue(base.collapseAll(true).drawers.all { it.collapsed })
        assertTrue(base.collapseAll(true).collapseAll(false).drawers.none { it.collapsed })
    }

    @Test
    fun alphabetGroupsAccentsAndDigits() {
        val groups = dev.tessera.launcher.search.byLetter(listOf(app("zoom"), app("Éclair"), app("edge"), app("1password")))
        assertEquals(listOf("#", "E", "Z"), groups.keys.toList())
        assertEquals(listOf("Éclair", "edge"), groups["E"]!!.map { it.label })
    }
}
