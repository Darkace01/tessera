package dev.tessera.launcher.usage

data class ForegroundEvent(val packageName: String, val className: String, val resumed: Boolean, val time: Long)

const val SCREEN_OFF = ""

fun foregroundTime(events: List<ForegroundEvent>, start: Long, end: Long): Map<String, Long> {
    val open = HashMap<String, Long>()
    val active = HashMap<String, HashSet<String>>()
    val seen = HashSet<String>()
    val totals = HashMap<String, Long>()
    var screenWentOff = false

    fun close(packageName: String, time: Long) {
        val since = open.remove(packageName) ?: return
        val duration = minOf(time, end) - maxOf(since, start)
        if (duration > 0) totals.merge(packageName, duration, Long::plus)
    }

    for (event in events) {
        if (event.packageName == SCREEN_OFF) {
            open.keys.toList().forEach { close(it, event.time) }
            active.clear()
            screenWentOff = true
            continue
        }
        val classes = active.getOrPut(event.packageName) { HashSet() }
        if (event.resumed) {
            classes += event.className
            open.putIfAbsent(event.packageName, event.time)
        } else {
            if (event.packageName !in seen && !screenWentOff) open[event.packageName] = start
            classes -= event.className
            if (classes.isEmpty()) close(event.packageName, event.time)
        }
        seen += event.packageName
    }
    open.keys.toList().forEach { close(it, end) }
    return totals
}

fun formatDuration(millis: Long): String {
    val minutes = millis / 60_000
    return when {
        minutes < 1 -> "<1m"
        minutes < 60 -> "${minutes}m"
        minutes % 60 == 0L -> "${minutes / 60}h"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}
