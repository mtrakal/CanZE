package lu.fisch.canze.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonShadesTest {
    private val light = 0xFFD6D7D7.toInt()
    private val dark = 0xFF5A595B.toInt()

    @Test
    fun theThemeIsTakenFromTheRedPart() {
        assertFalse(ButtonShades.isDark(light))
        assertTrue(ButtonShades.isDark(dark))
        assertTrue(ButtonShades.isDark(0xFFA00000.toInt()))
        assertFalse(ButtonShades.isDark(0xFFA10000.toInt()))
    }

    @Test
    fun light_warmerTakesGreenAndBlue_colderTakesRedAndGreen() {
        assertEquals(light, ButtonShades.heat(light, 0))
        assertEquals(0xFFD6D2D2.toInt(), ButtonShades.heat(light, 5))
        assertEquals(0xFFD1D2D7.toInt(), ButtonShades.heat(light, -5))
    }

    @Test
    fun dark_warmerAddsRed_colderAddsBlue() {
        assertEquals(dark, ButtonShades.heat(dark, 0))
        assertEquals(0xFF5F595B.toInt(), ButtonShades.heat(dark, 5))
        assertEquals(0xFF5A5960.toInt(), ButtonShades.heat(dark, -5))
    }

    @Test
    fun theDeltaIsClampedTo62() {
        assertEquals(ButtonShades.heat(light, 62), ButtonShades.heat(light, 500))
        assertEquals(ButtonShades.heat(dark, -62), ButtonShades.heat(dark, -500))
        assertEquals(0xFFD69999.toInt(), ButtonShades.heat(light, 62))
        assertEquals(0xFF5A5999.toInt(), ButtonShades.heat(dark, -62))
    }

    @Test
    fun alarm() {
        assertEquals(0xFFD6B7B7.toInt(), ButtonShades.alarm(light))
        assertEquals(0xFF7A595B.toInt(), ButtonShades.alarm(dark))
    }
}
