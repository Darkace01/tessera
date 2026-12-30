package dev.tessera.launcher

import dev.tessera.launcher.ui.Hinge
import dev.tessera.launcher.ui.PaneLayout
import dev.tessera.launcher.ui.paneLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaneLayoutTest {
    @Test
    fun widthPicksTheLayout() {
        assertEquals(PaneLayout.Pager, paneLayout(411f, 900f, null))
        assertTrue(paneLayout(673f, 841f, null) is PaneLayout.SideBySide)
        assertTrue(paneLayout(900f, 411f, null) is PaneLayout.SideBySide)
        assertTrue(paneLayout(1280f, 800f, null) is PaneLayout.Triple)
    }

    @Test
    fun contentAvoidsTheHinge() {
        assertEquals(PaneLayout.SideBySide(400f, 24f), paneLayout(824f, 700f, Hinge(true, 400f, 424f)))
        assertEquals(PaneLayout.Stacked(420f, 0f), paneLayout(673f, 841f, Hinge(false, 420f, 420f)))
        assertEquals(PaneLayout.Pager, paneLayout(500f, 900f, Hinge(true, 250f, 250f)))
    }

    @Test
    fun middlePaneStaysUsable() {
        for (width in 600..2000 step 20) {
            when (val layout = paneLayout(width.toFloat(), 900f, null)) {
                is PaneLayout.SideBySide -> assertTrue(width - layout.first >= 300)
                is PaneLayout.Triple -> assertTrue(width - 2 * layout.side >= 420)
                else -> error("unexpected layout at $width")
            }
        }
    }
}
