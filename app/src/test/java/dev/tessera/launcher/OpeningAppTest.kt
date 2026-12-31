package dev.tessera.launcher

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.tessera.launcher.ui.growing
import org.junit.Assert.assertEquals
import org.junit.Test

class OpeningAppTest {
    private val icon = Rect(280f, 1787f, 390f, 1897f)
    private val screen = Size(1080f, 2400f)

    @Test
    fun startsAtTheIcon() = assertEquals(icon, growing(icon, screen, 0f))

    @Test
    fun endsCoveringTheScreen() = assertEquals(Rect(0f, 0f, 1080f, 2400f), growing(icon, screen, 1f))
}
