package com.nexora.controller.ui

import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.ui.controller.ControllerLayoutMetrics
import com.nexora.controller.ui.controller.MultiTouchControllerEngine
import com.nexora.controller.ui.controller.TouchPhase
import com.nexora.controller.ui.controller.TouchPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidControllerUiAndRotationTest {

    @Test
    fun `all 15 controller buttons transmit exact bitmask across compact flagship and tablet screen sizes`() {
        val screenViewports = listOf(
            640f to 360f,    // Compact Android landscape (360dp height)
            2400f to 1080f,  // Flagship 20:9 smartphone landscape
            2560f to 1600f,  // Android tablet landscape
        )
        val profile = ControllerProfile.builtInPresets().first() // Layout 1 preset

        for ((w, h) in screenViewports) {
            val engine = MultiTouchControllerEngine()
            engine.updateViewport(w, h, profile)
            val z = ControllerLayoutMetrics.compute(w, h, profile)

            val buttonProbes = listOf(
                Triple("A", z.buttonA.center.x to z.buttonA.center.y, ControllerButtons.A),
                Triple("B", z.buttonB.center.x to z.buttonB.center.y, ControllerButtons.B),
                Triple("X", z.buttonX.center.x to z.buttonX.center.y, ControllerButtons.X),
                Triple("Y", z.buttonY.center.x to z.buttonY.center.y, ControllerButtons.Y),
                Triple("L1", z.l1Rect.centerX to z.l1Rect.centerY, ControllerButtons.L1_LB),
                Triple("R1", z.r1Rect.centerX to z.r1Rect.centerY, ControllerButtons.R1_RB),
                Triple("L3", z.buttonL3.center.x to z.buttonL3.center.y, ControllerButtons.L3),
                Triple("R3", z.buttonR3.center.x to z.buttonR3.center.y, ControllerButtons.R3),
                Triple("START", z.buttonStart.centerX to z.buttonStart.centerY, ControllerButtons.START),
                Triple("SELECT", z.buttonSelect.centerX to z.buttonSelect.centerY, ControllerButtons.SELECT_BACK),
                Triple("HOME", z.buttonHome.center.x to z.buttonHome.center.y, ControllerButtons.HOME_GUIDE),
                Triple("DPAD_UP", z.dpadCenter.x to (z.dpadCenter.y - z.dpadRadius * 0.75f), ControllerButtons.DPAD_UP),
                Triple("DPAD_DOWN", z.dpadCenter.x to (z.dpadCenter.y + z.dpadRadius * 0.75f), ControllerButtons.DPAD_DOWN),
                Triple("DPAD_LEFT", (z.dpadCenter.x - z.dpadRadius * 0.75f) to z.dpadCenter.y, ControllerButtons.DPAD_LEFT),
                Triple("DPAD_RIGHT", (z.dpadCenter.x + z.dpadRadius * 0.75f) to z.dpadCenter.y, ControllerButtons.DPAD_RIGHT),
            )

            for ((name, coords, expectedMask) in buttonProbes) {
                val down = engine.onTouchEvents(listOf(TouchPoint(99L, coords.first, coords.second, TouchPhase.DOWN)))
                assertTrue("[$w x $h] Button $name failed to activate", down.state.isButtonPressed(expectedMask))
                val up = engine.onTouchEvents(listOf(TouchPoint(99L, coords.first, coords.second, TouchPhase.UP)))
                assertEquals("[$w x $h] Button $name stuck after UP", 0, up.state.buttonsMask)
            }
        }
    }

    @Test
    fun `viewport rotation or resize updates layout cleanly and releases held inputs on disposal`() {
        val engine = MultiTouchControllerEngine()
        val profile = ControllerProfile.builtInPresets().first()
        engine.updateViewport(2400f, 1080f, profile)
        val z = engine.currentZones()

        val held = engine.onTouchEvents(
            listOf(TouchPoint(1L, z.buttonA.center.x, z.buttonA.center.y, TouchPhase.DOWN))
        )
        assertTrue(held.state.isButtonPressed(ControllerButtons.A))

        // Simulate orientation / multi-window resize disposal release
        val released = engine.releaseAll()
        engine.updateViewport(1080f, 2400f, profile)
        assertTrue(released.state.isNeutral)
    }
}
