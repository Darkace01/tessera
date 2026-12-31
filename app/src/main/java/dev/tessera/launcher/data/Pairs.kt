package dev.tessera.launcher.data

import kotlinx.serialization.Serializable

private const val PAIR = "pair:"

@Serializable
data class AppPair(val id: String, val first: String, val second: String, val label: String? = null) {
    val key get() = "$PAIR$id/pair#0"
    val members get() = listOf(first, second)

    fun entry(apps: Map<String, AppEntry>): AppEntry? {
        val one = apps[first] ?: return null
        val two = apps[second] ?: return null
        return AppEntry(key, "$PAIR$id", "pair", 0, label ?: "${one.label} + ${two.label}", DrawerCategory.Other)
    }
}

fun isPair(key: String) = key.startsWith(PAIR)

fun LauncherState.pairOf(key: String): AppPair? = if (isPair(key)) pairs.firstOrNull { it.key == key } else null

fun LauncherState.packagesOf(key: String): List<String> = pairOf(key)?.members?.map(::packageOf) ?: listOf(packageOf(key))

fun LauncherState.addPair(pair: AppPair): LauncherState {
    val home = drawers.firstOrNull { pair.first in it.apps }?.id
    return copy(
        pairs = pairs + pair,
        drawers = drawers.map { drawer ->
            if (drawer.id != home) return@map drawer
            val at = drawer.apps.indexOf(pair.first) + 1
            drawer.copy(apps = drawer.apps.take(at) + pair.key + drawer.apps.drop(at))
        },
    )
}

fun LauncherState.updatePair(id: String, change: (AppPair) -> AppPair) = copy(pairs = pairs.map { if (it.id == id) change(it) else it })

fun LauncherState.removePair(id: String): LauncherState {
    val key = pairs.firstOrNull { it.id == id }?.key ?: return this
    return copy(
        pairs = pairs.filterNot { it.id == id },
        drawers = drawers.map { it.copy(apps = it.apps - key) },
        favourites = favourites - key,
        launches = launches - key,
        appPrefs = appPrefs - key,
    )
}
