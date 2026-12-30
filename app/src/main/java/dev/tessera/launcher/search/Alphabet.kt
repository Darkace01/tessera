package dev.tessera.launcher.search

import dev.tessera.launcher.data.AppEntry

fun letterOf(label: String): String {
    val first = AppMatcher.normalize(label).firstOrNull { it.isLetterOrDigit() } ?: return "#"
    return if (first.isLetter()) first.uppercase() else "#"
}

fun byLetter(apps: Collection<AppEntry>): Map<String, List<AppEntry>> =
    apps.sortedBy { AppMatcher.normalize(it.label) }.groupBy { letterOf(it.label) }.toSortedMap()
