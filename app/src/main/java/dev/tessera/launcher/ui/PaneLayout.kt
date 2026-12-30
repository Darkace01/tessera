package dev.tessera.launcher.ui

enum class Space { Cards, Tiles, Conversations }

data class Hinge(val vertical: Boolean, val start: Float, val end: Float)

sealed interface PaneLayout {
    data object Pager : PaneLayout
    data class SideBySide(val first: Float, val gap: Float) : PaneLayout
    data class Stacked(val first: Float, val gap: Float) : PaneLayout
    data class Triple(val side: Float) : PaneLayout
}

fun paneLayout(width: Float, height: Float, hinge: Hinge?): PaneLayout {
    if (hinge != null && hinge.vertical && minOf(hinge.start, width - hinge.end) >= 260f) {
        return PaneLayout.SideBySide(hinge.start, hinge.end - hinge.start)
    }
    if (hinge != null && !hinge.vertical && minOf(hinge.start, height - hinge.end) >= 260f) {
        return PaneLayout.Stacked(hinge.start, hinge.end - hinge.start)
    }
    return when {
        width >= 1080f -> PaneLayout.Triple((width * 0.27f).coerceIn(300f, 400f))
        width >= 600f -> PaneLayout.SideBySide((width * 0.42f).coerceIn(270f, 400f), 0f)
        else -> PaneLayout.Pager
    }
}
