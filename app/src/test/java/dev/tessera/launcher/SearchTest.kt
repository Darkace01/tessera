package dev.tessera.launcher

import dev.tessera.launcher.search.AppMatcher
import dev.tessera.launcher.search.Calculator
import dev.tessera.launcher.search.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun calc(text: String) = Calculator.evaluate(text)?.let(Calculator::format)

    @Test
    fun arithmetic() {
        assertEquals("14", calc("2+3*4"))
        assertEquals("20", calc("(2+3)×4"))
        assertEquals("0.3", calc("0.1+0.2"))
        assertEquals("1234", calc("1,000 + 234"))
        assertEquals("-4", calc("-2^2"))
        assertEquals("512", calc("2^3^2"))
        assertEquals("3", calc("sqrt(9)"))
        assertEquals("-6", calc("2*-3"))
    }

    @Test
    fun percentages() {
        assertEquals("110", calc("100+10%"))
        assertEquals("80", calc("100-20%"))
        assertEquals("30", calc("15% * 200"))
        assertEquals("130", calc("100 + 10% * 300"))
    }

    @Test
    fun notSums() {
        listOf("hello", "42", "-5", "1/0", "2+", "(3", "x", "", "3 4 + 1").forEach { assertNull(it, calc(it)) }
        assertNull(calc("(".repeat(150) + "1"))
    }

    @Test
    fun conversions() {
        assertEquals("3.10686 mi", UnitConverter.convert("5 km to miles")?.to)
        assertEquals("212 °F", UnitConverter.convert("100c in f")?.to)
        assertEquals("2.54 cm", UnitConverter.convert("1 inch to cm")?.to)
        assertEquals("30 cm", UnitConverter.convert("0.3 m to cm")?.to)
        assertNull(UnitConverter.convert("5 km to kg"))
        assertNull(UnitConverter.convert("km to mi"))
    }

    @Test
    fun matchQualityOrder() {
        val scores = listOf("Maps", "Google Maps", "Bitmaps").map { AppMatcher.score("maps", it) }
        assertEquals(scores.sortedDescending(), scores)
        assertTrue(scores.last() > 0)
    }

    @Test
    fun toleratesTyposAccentsAndAcronyms() {
        assertTrue(AppMatcher.score("spotfy", "Spotify") > 0)
        assertTrue(AppMatcher.score("yuotube", "YouTube") > 0)
        assertTrue(AppMatcher.score("pokemon", "Pokémon GO") > 0)
        assertTrue(AppMatcher.score("gm", "Google Maps") > 0)
        assertTrue(AppMatcher.score("yt", "YouTube") > 0)
        assertEquals(0, AppMatcher.score("zebra", "Calendar"))
        assertEquals(0, AppMatcher.score("", "Calendar"))
    }
}
