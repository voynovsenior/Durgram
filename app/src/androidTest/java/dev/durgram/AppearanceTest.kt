package dev.durgram

import android.test.InstrumentationTestCase

@Suppress("DEPRECATION")
class AppearanceTest : InstrumentationTestCase() {
    fun testSixPresetsRoundTrip() {
        assertEquals(6,GravityPalettes.size)
        assertEquals(6,GravityPalettes.map { it.name }.toSet().size)
        GravityPalettes.forEach { assertEquals(it,GravityPalette.parse(it.json())) }
    }
    fun testCustomPaletteValidation() {
        val theme=GravityPalettes[1].copy(name="Test",glass=999,glow=-10)
        val decoded=GravityPalette.parse(theme.json())
        assertEquals(100,decoded.glass)
        assertEquals(0,decoded.glow)
        try {
            GravityPalette.parse(theme.copy(name="").json())
            fail("Empty palette name accepted")
        } catch (_: IllegalArgumentException) {}
    }
}
