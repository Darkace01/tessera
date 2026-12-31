package dev.tessera.launcher.data

import java.util.UUID

const val APP_BOX_ID = "box"
const val DAY_PARTS = 6
const val SORT_RULES = 1

fun LauncherState.reconcile(installed: List<AppEntry>): LauncherState {
    if (installed.isEmpty()) return this
    return migrateRenamed(installed).placeNew(installed)
}

private fun LauncherState.migrateRenamed(installed: List<AppEntry>): LauncherState {
    val known = installed.mapTo(HashSet()) { it.key }
    val byProfile = installed.groupBy { it.profileKey }
    val placed = drawers.flatMapTo(HashSet()) { it.apps }
    val renames = HashMap<String, String?>()
    for (key in placed + appPrefs.keys + favourites) {
        if (key in known) continue
        val siblings = byProfile[profileKeyOf(key)] ?: continue
        renames[key] = siblings.firstOrNull { it.key !in placed && it.key !in renames.values }?.key
    }
    if (renames.isEmpty()) return this
    fun List<String>.renamed() = mapNotNull { if (it in renames) renames[it] else it }.distinct()
    fun <T> Map<String, T>.renamed() = entries.mapNotNull { (key, value) ->
        val next = if (key in renames) renames[key] ?: byProfile[profileKeyOf(key)]?.first()?.key else key
        next?.let { it to value }
    }.toMap()
    return copy(
        drawers = drawers.map { it.copy(apps = it.apps.renamed()) },
        favourites = favourites.renamed(),
        appPrefs = appPrefs.renamed(),
        launches = launches.renamed(),
        pairs = pairs.map { it.copy(first = renames[it.first] ?: it.first, second = renames[it.second] ?: it.second) },
    )
}

fun LauncherState.applySortRules(previous: List<AppEntry>, installed: List<AppEntry>): LauncherState {
    if (sortRules == SORT_RULES || installed.isEmpty()) return this
    val before = previous.associate { it.key to it.category }
    val homes = drawers.flatMap { drawer -> drawer.apps.map { it to drawer.id } }.toMap()
    val misplaced = installed.filter { app ->
        val old = before[app.key]
        settings.autoSort && old != null && old != app.category && homes[app.key] == old.drawerId
    }.mapTo(HashSet()) { it.key }
    val locked = drawers.filter { it.locked }.map { it.copy(apps = it.apps.filter(misplaced::contains)) }
    return keepLocks(locked).copy(
        sortRules = SORT_RULES,
        drawers = drawers.map { it.copy(apps = it.apps - misplaced) }
            .filterNot { it.apps.isEmpty() && !it.locked && homes.containsValue(it.id) },
    )
}

private fun LauncherState.placeNew(installed: List<AppEntry>): LauncherState {
    val placed = drawers.flatMapTo(HashSet()) { it.apps }
    val fresh = installed.filter { it.key !in placed }.sortedBy { it.label.lowercase() }
    if (fresh.isEmpty()) return this
    val result = drawers.toMutableList()
    fresh.groupBy { if (settings.autoSort) it.category else DrawerCategory.Other }
        .toSortedMap()
        .forEach { (category, apps) ->
            val keys = apps.map { it.key }
            val index = result.indexOfFirst { it.id == category.drawerId }
            if (index >= 0) {
                result[index] = result[index].copy(apps = result[index].apps + keys)
            } else {
                result += Drawer(category.drawerId, category.title, keys)
            }
        }
    return copy(drawers = result)
}

fun LauncherState.forgetPackage(profileKey: String): LauncherState = pairs.filter { pair -> pair.members.any { profileKeyOf(it) == profileKey } }
    .fold(this) { state, pair -> state.removePair(pair.id) }.forgetApps(profileKey)

private fun LauncherState.forgetApps(profileKey: String): LauncherState = copy(
    drawers = drawers.map { drawer -> drawer.copy(apps = drawer.apps.filterNot { profileKeyOf(it) == profileKey }) },
    favourites = favourites.filterNot { profileKeyOf(it) == profileKey },
    launches = launches.filterKeys { profileKeyOf(it) != profileKey },
    shortcuts = shortcuts.filterNot { "${it.packageName}#${it.userSerial}" == profileKey },
)

private fun LauncherState.keepLocks(drawers: List<Drawer>): LauncherState =
    drawers.filter { it.locked }.flatMap { it.apps }.fold(this) { state, key -> state.lock(key) }

private fun LauncherState.lock(key: String): LauncherState =
    (pairOf(key)?.members ?: listOf(key)).fold(this) { state, member -> state.updateApp(member) { it.copy(locked = true) } }

val DrawerCategory.drawerId get() = if (this == DrawerCategory.Other) APP_BOX_ID else "auto:$name"

fun LauncherState.autoSortAll(installed: List<AppEntry>): LauncherState {
    val looks = drawers.associateBy { it.id }
    val sorted = keepLocks(drawers).copy(drawers = emptyList(), settings = settings.copy(autoSort = true)).reconcile(installed)
    val dressed = sorted.copy(pairs = emptyList(), drawers = sorted.drawers.map { it.copy(glyph = looks[it.id]?.glyph, accent = looks[it.id]?.accent) })
    return pairs.fold(dressed) { state, pair -> state.addPair(pair) }
}

fun LauncherState.moveApp(key: String, drawerId: String, before: String? = null): LauncherState {
    val target = drawers.firstOrNull { it.id == drawerId } ?: return this
    if (key == before) return this
    val leavingLock = !target.locked && drawers.any { it.locked && key in it.apps }
    val base = if (leavingLock) lock(key) else this
    return base.copy(
        drawers = drawers.map { drawer ->
            val without = drawer.apps - key
            when {
                drawer.id == drawerId -> drawer.copy(apps = without.insertBefore(key, before))
                without.size != drawer.apps.size -> drawer.copy(apps = without)
                else -> drawer
            }
        },
    )
}

fun LauncherState.addFavourite(key: String, before: String? = null): LauncherState =
    if (key == before) this else copy(favourites = (favourites - key).insertBefore(key, before))

fun LauncherState.seedDock(defaults: () -> List<String>): LauncherState =
    if (dockReady) this else copy(dockReady = true, favourites = favourites.ifEmpty(defaults))

fun LauncherState.removeFavourite(key: String) = copy(favourites = favourites - key)

fun LauncherState.orderDrawers(ids: List<String>): LauncherState = copy(drawers = drawers.inOrder(ids) { it.id })

fun LauncherState.orderFavourites(keys: List<String>): LauncherState = copy(favourites = favourites.inOrder(keys) { it })

fun LauncherState.orderCards(ids: List<String>): LauncherState = copy(cards = cards.inOrder(ids) { it.id })

fun LauncherState.orderShownCards(ids: List<String>): LauncherState {
    val shown = cards.filter { it.id in ids }.inOrder(ids) { it.id }.iterator()
    return orderCards(cards.map { if (it.id in ids) shown.next().id else it.id })
}

private fun <T> List<T>.inOrder(ids: List<String>, id: (T) -> String): List<T> {
    val places = ids.withIndex().associate { it.value to it.index }
    return sortedBy { places[id(it)] ?: Int.MAX_VALUE }
}

fun LauncherState.togglePin(shortcut: PinnedShortcut): LauncherState {
    val same = shortcuts.filterNot { it.packageName == shortcut.packageName && it.id == shortcut.id && it.userSerial == shortcut.userSerial }
    if (same.size < shortcuts.size) return copy(shortcuts = same)
    return copy(shortcuts = shortcuts + shortcut, cards = if (cards.any { it is Card.Shortcuts }) cards else cards + Card.Shortcuts("shortcuts"))
}

fun LauncherState.sortDrawerByName(id: String, installed: List<AppEntry>): LauncherState {
    val names = installed.associate { it.key to (appPrefs[it.key]?.label ?: it.label).lowercase() }
    return updateDrawer(id) { drawer -> drawer.copy(apps = drawer.apps.sortedBy { names[it] ?: "\uffff" }) }
}

fun LauncherState.sortDrawerByUse(id: String): LauncherState =
    updateDrawer(id) { drawer -> drawer.copy(apps = drawer.apps.sortedByDescending { launches[it]?.sum() ?: 0 }) }

fun LauncherState.collapseAll(collapsed: Boolean): LauncherState = copy(drawers = drawers.map { it.copy(collapsed = collapsed) })

private fun List<String>.insertBefore(key: String, before: String?): List<String> {
    val index = before?.let(::indexOf) ?: -1
    return if (index < 0) this + key else toMutableList().apply { add(index, key) }
}

fun LauncherState.addDrawer(name: String, id: String = UUID.randomUUID().toString()): LauncherState =
    copy(drawers = listOf(Drawer(id, name.trim())) + drawers)

fun LauncherState.updateDrawer(id: String, change: (Drawer) -> Drawer): LauncherState =
    copy(drawers = drawers.map { if (it.id == id) change(it) else it })

fun LauncherState.shiftDrawer(id: String, offset: Int): LauncherState {
    val ids = homeDrawers.map { it.id }.toMutableList()
    val from = ids.indexOf(id)
    val to = from + offset
    if (from < 0 || to !in ids.indices) return this
    ids.add(to, ids.removeAt(from))
    return orderDrawers(ids)
}

fun LauncherState.deleteDrawer(id: String): LauncherState {
    val target = drawers.firstOrNull { it.id == id } ?: return this
    val rest = drawers - target
    if (target.apps.isEmpty()) return copy(drawers = rest)
    if (id == APP_BOX_ID) return this
    val withBox = if (rest.any { it.id == APP_BOX_ID }) rest else rest + Drawer(APP_BOX_ID, DrawerCategory.Other.title)
    return keepLocks(listOf(target)).copy(drawers = withBox.map { if (it.id == APP_BOX_ID) it.copy(apps = it.apps + target.apps) else it })
}

fun LauncherState.updateApp(key: String, change: (AppPrefs) -> AppPrefs): LauncherState {
    val next = change(appPrefs[key] ?: AppPrefs())
    return copy(appPrefs = if (next == AppPrefs()) appPrefs - key else appPrefs + (key to next))
}

fun LauncherState.recordLaunch(key: String, hour: Int): LauncherState {
    val counts = (launches[key] ?: List(DAY_PARTS) { 0 }).toMutableList()
    counts[dayPart(hour)]++
    val updated = if (counts.sum() > 400) counts.map { it / 2 } else counts
    return copy(launches = launches + (key to updated))
}

fun dayPart(hour: Int) = (hour.coerceIn(0, 23) * DAY_PARTS) / 24

fun LauncherState.launchScore(key: String, hour: Int): Int {
    val counts = launches[key] ?: return 0
    return counts.sum() + 3 * counts.getOrElse(dayPart(hour)) { 0 }
}

fun LauncherState.suggestions(installed: List<AppEntry>, hour: Int, limit: Int): List<AppEntry> =
    installed.asSequence()
        .filter { it.key !in hiddenKeys && (settings.suggestDocked || it.key !in favourites) }
        .map { it to launchScore(it.key, hour) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .take(limit)
        .map { it.first }
        .toList()

fun LauncherState.updateCard(id: String, change: (Card) -> Card): LauncherState =
    copy(cards = cards.map { if (it.id == id) change(it) else it })


fun LauncherState.withoutDeviceBindings(): LauncherState = copy(
    cards = cards.filterNot { it is Card.Widget },
    launches = emptyMap(),
    focus = focus.idle(),
    timer = TimerState(),
    shortcuts = emptyList(),
)

fun LauncherState.restore(backup: LauncherState): LauncherState = backup.copy(
    onboarded = true,
    cards = backup.cards.filterNot { it is Card.Widget } + cards.filterIsInstance<Card.Widget>(),
    launches = launches,
    focus = backup.focus.idle().copy(log = focus.log, loggedUntil = focus.loggedUntil),
    timer = timer,
    shortcuts = shortcuts,
    setupSeen = setupSeen,
    touring = touring,
    scores = (backup.scores.keys + scores.keys).associateWith { maxOf(backup.scores[it] ?: 0, scores[it] ?: 0) },
)

fun LauncherState.recordScore(game: String, score: Int): LauncherState = if (score <= (scores[game] ?: 0)) this else copy(scores = scores + (game to score))
