package com.kestriel.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CmykTest {
    @Test
    fun parse_accepts0to100() {
        val c = Cmyk.parse("75,55,20,72", Cmyk(0f, 0f, 0f, 1f))
        assertEquals(0.75f, c.c, 0.001f)
        assertEquals(0.55f, c.m, 0.001f)
        assertEquals(0.20f, c.y, 0.001f)
        assertEquals(0.72f, c.k, 0.001f)
    }

    @Test
    fun parse_accepts0to1() {
        val c = Cmyk.parse("0.1,0.2,0.3,0.4", Cmyk(0f, 0f, 0f, 1f))
        assertEquals(0.1f, c.c, 0.001f)
        assertEquals(0.4f, c.k, 0.001f)
    }

    @Test
    fun toColor_blackWhenK1() {
        val color = Cmyk(0f, 0f, 0f, 1f).toColor()
        assertEquals(0f, color.red, 0.001f)
        assertEquals(0f, color.green, 0.001f)
        assertEquals(0f, color.blue, 0.001f)
    }

    @Test
    fun themeWorlds_allIdsUnique() {
        val ids = ThemeWorlds.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ThemeWorlds.byId("lambo") != null)
        assertTrue(ThemeWorlds.byId("obsidian") != null)
    }
}
