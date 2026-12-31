package dev.tessera.launcher

import dev.tessera.launcher.widgets.previewLength
import dev.tessera.launcher.widgets.widgetName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetNameTest {
    @Test
    fun appNameIsNotRepeatedOnItsWidgets() {
        assertNull(widgetName("Clock", "Clock"))
        assertNull(widgetName("Clock", ""))
        assertEquals("Analogue", widgetName("Clock", "Clock - Analogue"))
        assertEquals("Search", widgetName("Google", "google Search"))
    }

    @Test
    fun previewsHaveRoomForTheWidgetsUsualSize() {
        assertEquals(276, previewLength(110f, 4, 73, 16))
        assertEquals(400, previewLength(400f, 2, 73, 16))
        assertEquals(130, previewLength(110f, 0, 73, 16))
        assertEquals(57, previewLength(0f, 0, 73, 16))
    }

    @Test
    fun otherNamesStayWhole() {
        assertEquals("Clockwork", widgetName("Clock", "Clockwork"))
        assertEquals("Month view", widgetName("Calendar", "Month view"))
    }
}
