package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiTouchControllerEngineTest {

    @Test
    fun `supports simultaneous left stick right stick analog trigger and chorded action buttons`() {
        val engine = MultiTouchControllerEngine()
        val profile = ControllerProfile.builtInPresets().first()
        // Landscape 2400x1080 phone screen
        engine.updateViewport(2400f, 1080f, profile)

        val zones = ControllerLayoutMetrics.compute(2400f, 1080f, profile)

        // 4 fingers touching simultaneously!
        val snap = engine.onTouchEvents(
            listOf(
                // Finger 1: Left stick pushed forward-right
                TouchPoint(1L, zones.leftStickCenter.x, zones.leftStickCenter.y, TouchPhase.DOWN),
                TouchPoint(1L, zones.leftStickCenter.x + zones.stickRadius * 0.8f, zones.leftStickCenter.y - zones.stickRadius * 0.8f, TouchPhase.MOVE),
                // Finger 2: Right stick pushed left
                TouchPoint(2L, zones.rightStickCenter.x, zones.rightStickCenter.y, TouchPhase.DOWN),
                TouchPoint(2L, zones.rightStickCenter.x - zones.stickRadius * 0.7f, zones.rightStickCenter.y, TouchPhase.MOVE),
                // Finger 3: L2 analog trigger pulled 75% down
                TouchPoint(3L, zones.l2Rect.centerX, zones.l2Rect.top + zones.l2Rect.height * 0.75f, TouchPhase.DOWN),
                // Finger 4: Pressing A button
                TouchPoint(4L, zones.buttonA.center.x, zones.buttonA.center.y, TouchPhase.DOWN),
            )
        )

        assertTrue("Left stick X should be positive", snap.state.leftStickX > 0.3f)
        assertTrue("Left stick Y should be positive (forward)", snap.state.leftStickY > 0.3f)
        assertTrue("Right stick X should be negative (look left)", snap.state.rightStickX < -0.3f)
        assertTrue("L2 analog trigger should be > 0.5, got ${snap.state.leftTrigger}", snap.state.leftTrigger > 0.5f)
        assertTrue("Button A should be pressed", snap.state.isButtonPressed(ControllerButtons.A))

        // Lifting Finger 1 returns ONLY left stick to center while keeping Right Stick + L2 + A active!
        val afterLiftLeft = engine.onTouchEvents(
            listOf(TouchPoint(1L, zones.leftStickCenter.x, zones.leftStickCenter.y, TouchPhase.UP))
        )
        assertEquals(0f, afterLiftLeft.state.leftStickX, 0.001f)
        assertEquals(0f, afterLiftLeft.state.leftStickY, 0.001f)
        assertTrue(afterLiftLeft.state.rightStickX < -0.3f)
        assertTrue(afterLiftLeft.state.isButtonPressed(ControllerButtons.A))

        // Emergency releaseAll clears every button, trigger, and stick immediately
        val cleared = engine.releaseAll()
        assertTrue(cleared.state.isNeutral)
    }

    @Test
    fun `default PlayStation Symmetrical layout aligns both analog sticks evenly along bottom`() {
        val sym = ControllerLayoutMetrics.compute(2400f, 1080f, ControllerProfile(id = "ps", name = "PS"))
        assertEquals(sym.leftStickCenter.y, sym.rightStickCenter.y, 0.01f)
        assertEquals(sym.dpadCenter.y, sym.abxyCenter.y, 0.01f)
        assertTrue("Sticks sit below D-Pad and ABXY in Option 2 Symmetrical layout", sym.leftStickCenter.y > sym.dpadCenter.y)
    }

    @Test
    fun `left handed layout mirrors movement and action sides cleanly`() {
        val rightHanded = ControllerLayoutMetrics.compute(2400f, 1080f, ControllerProfile(id = "rh", name = "RH", handedness = HandednessLayout.RIGHT_HANDED))
        val leftHanded = ControllerLayoutMetrics.compute(2400f, 1080f, ControllerProfile(id = "lh", name = "LH", handedness = HandednessLayout.LEFT_HANDED))

        assertTrue(rightHanded.buttonA.center.x > 1200f)
        assertTrue("In left-handed mode ABXY moves to left half", leftHanded.buttonA.center.x < 1200f)
    }
}
