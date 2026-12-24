package com.example.letitsnow

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.*
import org.junit.Test

class VignetteTest {
    @Test fun legacySizesSelectDistinctCoverage() {
        val p = mutablePreferencesOf()
        val small = VignettePreferences.read(p, VignetteSize.SMALL)
        val medium = VignettePreferences.read(p, VignetteSize.MEDIUM)
        assertEquals(30, small.frost.coverage)
        assertEquals(75, medium.frost.coverage)
        assertFalse(small.frost.sync)
        assertEquals(1, VignetteStyle.entries.count { it == VignetteStyle.FROST_PATTERNS })
    }

    @Test fun roundTripKeepsInactiveStylesAndPaletteOrder() {
        val options = VignetteOptions(
            FrostOptions(0, 44, 0x45ABFF, true, true, 300),
            LightOptions(LightPalette.CUSTOM, listOf(0x123456, 0, 0xFEBE32, 0, 0xFFFFFF),
                LightMotion.CHASE, 13, 42, 76, 1),
            NeonOptions(NeonPalette.RAINBOW, 0x4312AD, 0x9967E0, NeonMotion.FLOW, true,
                83, 92, 7, 29, 40, 19),
            AuroraOptions(32, 45, 11, 0, 0xDEADAC)
        )
        val prefs = mutablePreferencesOf()
        VignettePreferences.write(prefs, options)
        assertEquals(options, VignettePreferences.read(prefs, VignetteSize.MEDIUM))
        assertEquals(options.copy(neon = NeonOptions()), options.reset(VignetteStyle.NEON))
    }

    @Test fun badPrefsAndEmptyColorsFallBackSafely() {
        val p = mutablePreferencesOf(
            intPreferencesKey("frost_coverage") to 155,
            intPreferencesKey("frost_seconds") to -1,
            stringPreferencesKey("neon_motion") to "future",
            stringPreferencesKey("lights_custom") to "bad,-1,16777216",
            stringPreferencesKey("aurora_height") to "broken"
        )
        val o = VignettePreferences.read(p, VignetteSize.SMALL)
        assertEquals(100, o.frost.coverage)
        assertEquals(5, o.frost.seconds)
        assertEquals(NeonOptions().motion, o.neon.motion)
        assertEquals(LightOptions().custom, o.lights.custom)
        assertEquals(AuroraOptions().height, o.aurora.height)
    }

    @Test fun changingSnowDoesNotChangeIndependentFrost() {
        val f = FrostOptions(color = 0x123456)
        SnowColorTheme.entries.forEach { assertEquals(0x123456, f.tint(it)) }
        assertNotEquals(f.tint(SnowColorTheme.PINK), f.copy(sync = true).tint(SnowColorTheme.PINK))
    }

    @Test fun growthStopsAtTargetAndRestartsAfterReset() {
        val c = FrostClock()
        val o = FrostOptions(grow = true, seconds = 60, coverage = 80)
        assertEquals(0, c.level(o, 10L))
        assertEquals(40, c.level(o, 30_000_000_010L))
        assertEquals(80, c.level(o, 90_000_000_010L))
        c.reset()
        assertEquals(0, c.level(o, 91_000_000_000L))
        assertEquals(80, c.level(o.copy(grow = false), 92_000_000_000L))
    }

    @Test fun channelsAndPalettesAreValid() {
        assertEquals(0x808080, blendRgb(0x000000, 0xFFFFFF, .5f))
        for (palette in LightPalette.entries) {
            val colors = LightOptions(palette = palette).colors()
            assertTrue(colors.isNotEmpty())
            assertTrue(colors.all { it in 0..0xFFFFFF })
        }
    }

    @Test fun frostGeometryIsStableAndGrowsInBothOrientations() {
        for ((width, height) in listOf(181 to 397, 397 to 181)) {
            val steps = FrostPattern(width, height).steps
            val rebuilt = FrostPattern(width, height).steps
            for (i in steps.indices) {
                steps[i].forEachIndexed { index, lines ->
                    val other = rebuilt[i][index]
                    assertEquals(lines.count, other.count)
                    assertArrayEquals(lines.data.copyOf(lines.count), other.data.copyOf(other.count), 0f)
                    for (j in 0 until lines.count step 2) {
                        val x = lines.data[j] / width
                        val y = lines.data[j + 1] / height
                        assertFalse(x in 0.3f..0.7f && y in 0.3f..0.7f)
                    }
                }
            }
            for (range in listOf(0..30, 31..70, 71..100)) {
                assertTrue(range.any { i -> steps[i].any { it.count > 0 } })
            }
        }
    }

}
