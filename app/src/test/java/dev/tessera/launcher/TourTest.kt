package dev.tessera.launcher

import dev.tessera.launcher.data.DrawerPosition
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.SwipeDownAction
import dev.tessera.launcher.data.SwipeUpAction
import dev.tessera.launcher.data.TourStep
import dev.tessera.launcher.data.outcome
import dev.tessera.launcher.data.restore
import dev.tessera.launcher.data.tourSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourTest {
    @Test
    fun theTourShowsEveryStepOnAPhone() {
        assertEquals(TourStep.entries.toList(), tourSteps(Settings(), paged = true))
    }

    @Test
    fun stepsThatCannotBeDoneAreLeftOut() {
        val settings = Settings(swipeUp = SwipeUpAction.Nothing, swipeDown = SwipeDownAction.Nothing)
        assertEquals(listOf(TourStep.Drawer, TourStep.App, TourStep.PullLeft, TourStep.Menu), tourSteps(settings, paged = false))
        assertNull(TourStep.Up.outcome(settings))
    }

    @Test
    fun theTextFollowsTheChosenGestures() {
        val swapped = Settings(swipeDownLeft = SwipeDownAction.Search, swipeDown = SwipeDownAction.Notifications)
        assertEquals("It opens search.", TourStep.PullLeft.outcome(swapped))
        assertEquals("It opens your notifications.", TourStep.PullRight.outcome(swapped))
    }

    @Test
    fun aBackupNeverStartsOrStopsTheTour() {
        assertFalse(LauncherState().restore(LauncherState(touring = true)).touring)
        assertTrue(LauncherState(touring = true).restore(LauncherState()).touring)
    }

    @Test
    fun drawersStartAtTheBottom() {
        assertEquals(DrawerPosition.Bottom, Settings().drawerPosition)
    }
}
