package dev.tessera.launcher

import dev.tessera.launcher.apps.IconMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class IconMaskTest {
    private val side = 20
    private val blue = 0xFF2040E0.toInt()
    private val white = 0xFFFFFFFF.toInt()

    private fun picture(outside: Int, inside: Int) = IntArray(side * side) { if (it % side in 6..13 && it / side in 6..13) inside else outside }

    private fun assertGlyph(alpha: IntArray?) {
        assertEquals(IconMask.Box(6, 6, 8, 8), IconMask.contentBox(alpha!!, side))
        assertEquals(255, alpha[10 * side + 10])
        assertEquals(0, alpha[0])
    }

    @Test
    fun glyphIsLiftedOffItsBackground() = assertGlyph(IconMask.fromLayers(picture(blue, white), picture(blue, blue)))

    @Test
    fun fullBleedForegroundFallsBackToItsMainColour() = assertGlyph(IconMask.fromLayers(picture(blue, white), picture(white, white).also { it.fill(0xFF000000.toInt()) }))

    @Test
    fun solidLegacyTileKeepsOnlyTheGlyph() = assertGlyph(IconMask.legacy(picture(blue, white)))

    @Test
    fun transparentLegacyIconKeepsItsShape() = assertGlyph(IconMask.legacy(picture(0, blue)))

    @Test
    fun plainIconsHaveNoGlyph() {
        assertNull(IconMask.legacy(picture(blue, blue)))
        assertNull(IconMask.legacy(picture(0, 0)))
    }

    @Test
    fun shadedShapeBecomesSolidAndKeepsItsHole() {
        val side = 192
        val shaded = IntArray(side * side) { i ->
            val x = i % side
            val y = i / side
            when {
                x !in 30..161 || y !in 30..161 -> 0
                x in 86..105 && y in 86..105 -> 30
                else -> 255 - (y - 30)
            }
        }
        val sharp = IconMask.sharpen(shaded, side)
        assertEquals(255, sharp[40 * side + 40])
        assertEquals(255, sharp[155 * side + 40])
        assertEquals(0, sharp[95 * side + 95])
        assertEquals(0, sharp[10 * side + 10])
    }

    @Test
    fun cleanIconsAreLeftAlone() {
        val clean = IntArray(side * side) { if (it % side in 6..13) 255 else 0 }
        assertSame(clean, IconMask.sharpen(clean, side))
    }
}
