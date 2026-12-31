package dev.tessera.launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.tessera.launcher.ui.cards.dropPlace
import org.junit.Assert.assertEquals
import org.junit.Test

class CardDragTest {
    private val stack = listOf(Rect(0f, 0f, 400f, 100f), Rect(0f, 110f, 400f, 510f), Rect(0f, 520f, 400f, 620f))

    @Test
    fun aCardMovesOnlyPastTheMiddleOfAnother() {
        assertEquals(0, dropPlace(stack, 0, Offset(200f, 300f)))
        assertEquals(1, dropPlace(stack, 0, Offset(200f, 320f)))
        assertEquals(2, dropPlace(stack, 2, Offset(200f, 320f)))
        assertEquals(1, dropPlace(stack, 2, Offset(200f, 300f)))
    }

    @Test
    fun swappingWithATallCardDoesNotFlicker() {
        val swapped = listOf(Rect(0f, 0f, 400f, 400f), Rect(0f, 410f, 400f, 510f), Rect(0f, 520f, 400f, 620f))
        assertEquals(1, dropPlace(swapped, 1, Offset(200f, 320f)))
    }

    @Test
    fun outsideTheCardsMeansFirstOrLast() {
        assertEquals(2, dropPlace(stack, 0, Offset(200f, 900f)))
        assertEquals(0, dropPlace(stack, 2, Offset(200f, -40f)))
        assertEquals(1, dropPlace(stack, 1, Offset(200f, 515f)))
        assertEquals(-1, dropPlace(stack, -1, Offset(200f, 300f)))
    }

    @Test
    fun cardsSideBySideSwapAcross() {
        val row = listOf(Rect(0f, 0f, 195f, 100f), Rect(205f, 0f, 400f, 100f))
        assertEquals(0, dropPlace(row, 0, Offset(250f, 50f)))
        assertEquals(1, dropPlace(row, 0, Offset(320f, 50f)))
        assertEquals(0, dropPlace(row, 1, Offset(50f, 50f)))
    }
}
