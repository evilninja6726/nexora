package com.nexora.controller.domain.processor

import com.nexora.controller.domain.model.JoystickConfig
import com.nexora.controller.domain.model.ResponseCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class StickProcessorTest {

    @Test
    fun `radial deadzone zeroes small jitter and rescales smoothly without jump`() {
        val config = JoystickConfig(deadZone = 0.15f, sensitivity = 1.0f, responseCurve = ResponseCurve.LINEAR)
        val inside = StickProcessor.process(rawDeltaX = 10f, rawDeltaY = -5f, maxRadiusPx = 100f, config = config)
        assertEquals(0f, inside.x, 0.0001f)
        assertEquals(0f, inside.y, 0.0001f)
        assertEquals(0f, inside.magnitude, 0.0001f)

        // Just past deadzone (16px out of 100px => (0.16 - 0.15) / 0.85 = 0.01176)
        val edge = StickProcessor.process(rawDeltaX = 16f, rawDeltaY = 0f, maxRadiusPx = 100f, config = config)
        assertTrue("Edge output should be tiny and smooth, got ${edge.x}", edge.x in 0.005f..0.03f)
    }

    @Test
    fun `360 degree movement preserves exact angle and inverts screen Y to XInput up-positive`() {
        val config = JoystickConfig(deadZone = 0.0f, sensitivity = 1.0f, responseCurve = ResponseCurve.LINEAR)
        for (deg in 0 until 360 step 15) {
            val rad = Math.toRadians(deg.toDouble())
            val screenDx = (cos(rad) * 80.0).toFloat()
            // On Android screen, moving UP is negative Y, whereas XInput expects UP = positive Y
            val screenDy = (-sin(rad) * 80.0).toFloat()
            val out = StickProcessor.process(screenDx, screenDy, 100f, config)
            val outAngle = atan2(out.y.toDouble(), out.x.toDouble())
            val expectedAngle = atan2(sin(rad), cos(rad))
            assertEquals("Angle mismatch at $deg deg", expectedAngle, outAngle, 0.02)
            assertEquals(0.8f, out.magnitude, 0.02f)
        }
    }

    @Test
    fun `response curves shape mid-deflection predictably and clamp Int16`() {
        val linear = StickProcessor.process(50f, 0f, 100f, JoystickConfig(0f, 1f, ResponseCurve.LINEAR))
        val precision = StickProcessor.process(50f, 0f, 100f, JoystickConfig(0f, 1f, ResponseCurve.PRECISION))
        val aggressive = StickProcessor.process(50f, 0f, 100f, JoystickConfig(0f, 1f, ResponseCurve.AGGRESSIVE))

        assertTrue("Precision curve must be gentler than linear at 50%", precision.x < linear.x)
        assertTrue("Aggressive curve must be stronger than linear at 50%", aggressive.x > linear.x)

        // Over-drag beyond radius with high sensitivity clamps safely to [-32767, 32767]
        val maxed = StickProcessor.process(400f, -400f, 100f, JoystickConfig(0.1f, 2.0f, ResponseCurve.LINEAR))
        assertTrue(maxed.magnitude <= 1.0f)
        assertTrue(maxed.toInt16X() in -32767..32767)
        assertTrue(maxed.toInt16Y() in -32767..32767)
    }
}
