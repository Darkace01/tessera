package dev.tessera.launcher

import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.ui.touch.Touch
import dev.tessera.launcher.ui.touch.TouchGate
import dev.tessera.launcher.ui.touch.notch
import dev.tessera.launcher.ui.touch.touchScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsTest {
    @Test
    fun strengthRaisesEveryTouchWithoutPassingTheLimit() {
        Touch.entries.forEach { touch ->
            val scales = (1..10).map { touchScale(touch, it / 10f) }
            assertEquals(scales.sorted().distinct(), scales)
            assertTrue(scales.first() > 0.1f)
            assertTrue(touchScale(touch, 5f) <= 1f)
        }
    }

    @Test
    fun ordinaryTapsAreEasyToFeelAtTheUsualStrength() {
        assertTrue(touchScale(Touch.Tap, Settings().touchStrength) >= 0.6f)
        assertTrue(touchScale(Touch.Step, Settings().touchStrength) >= 0.45f)
    }

    @Test
    fun turningItOffSilencesEveryTouch() {
        val off = Settings(haptics = false, hapticStrength = 1f)
        assertEquals(0f, off.touchStrength)
        Touch.entries.forEach { assertEquals(0f, touchScale(it, off.touchStrength)) }
        assertEquals(1f, off.copy(haptics = true).touchStrength)
    }

    @Test
    fun crowdedTouchesPlayOnlyWhenStronger() {
        val gate = TouchGate(35)
        assertTrue(gate.allows(Touch.Tap, 1_000))
        assertFalse(gate.allows(Touch.Tap, 1_010))
        assertFalse(gate.allows(Touch.Step, 1_020))
        assertTrue(gate.allows(Touch.Hold, 1_025))
        assertFalse(gate.allows(Touch.Hold, 1_059))
        assertTrue(gate.allows(Touch.Step, 1_060))
    }

    @Test
    fun slidersTickOncePerStep() {
        assertEquals((0..9).toList(), (1..10).map { notch(it / 10f, 0.1f..1f, 8) })
        assertEquals(20, notch(0.9f, 0f..0.9f, 0))
    }

    @Test
    fun olderSettingsKeepHapticsOn() {
        val settings = LauncherJson.decodeFromString(Settings.serializer(), "{}")
        assertTrue(settings.haptics)
        assertEquals(0.6f, settings.hapticStrength)
        val changed = settings.copy(haptics = false, hapticStrength = 0.3f)
        assertEquals(changed, LauncherJson.decodeFromString(Settings.serializer(), LauncherJson.encodeToString(Settings.serializer(), changed)))
    }
}
