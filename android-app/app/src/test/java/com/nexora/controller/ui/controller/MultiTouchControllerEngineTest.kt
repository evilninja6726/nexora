package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import com.nexora.controller.domain.model.NormalizedOffset
import com.nexora.controller.domain.model.RightLookMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiTouchControllerEngineTest {

    @Test
    fun `supports simultaneous left stick right stick analog trigger and chorded action buttons`() {
        val engine = MultiTouchControllerEngine()
        val profile = ControllerProfile.builtInPresets().first { it.id == "layout-1" }
        engine.updateViewport(2400f, 1080f, profile)

        val zones = ControllerLayoutMetrics.compute(2400f, 1080f, profile)

        val snap = engine.onTouchEvents(
            listOf(
                TouchPoint(1L, zones.leftStickCenter.x, zones.leftStickCenter.y, TouchPhase.DOWN),
                TouchPoint(1L, zones.leftStickCenter.x + zones.stickRadius * 0.8f, zones.leftStickCenter.y - zones.stickRadius * 0.8f, TouchPhase.MOVE),
                TouchPoint(2L, zones.rightStickCenter.x, zones.rightStickCenter.y, TouchPhase.DOWN),
                TouchPoint(2L, zones.rightStickCenter.x - zones.stickRadius * 0.7f, zones.rightStickCenter.y, TouchPhase.MOVE),
                TouchPoint(3L, zones.l2Rect.centerX, zones.l2Rect.top + zones.l2Rect.height * 0.75f, TouchPhase.DOWN),
                TouchPoint(4L, zones.buttonA.center.x, zones.buttonA.center.y, TouchPhase.DOWN),
            )
        )

        assertTrue("Left stick X should be positive", snap.state.leftStickX > 0.3f)
        assertTrue("Left stick Y should be positive (forward)", snap.state.leftStickY > 0.3f)
        assertTrue("Right stick X should be negative (look left)", snap.state.rightStickX < -0.3f)
        assertTrue("L2 analog trigger should be > 0.5, got ${snap.state.leftTrigger}", snap.state.leftTrigger > 0.5f)
        assertTrue("Button A should be pressed", snap.state.isButtonPressed(ControllerButtons.A))

        val afterLiftLeft = engine.onTouchEvents(
            listOf(TouchPoint(1L, zones.leftStickCenter.x, zones.leftStickCenter.y, TouchPhase.UP))
        )
        assertEquals(0f, afterLiftLeft.state.leftStickX, 0.001f)
        assertEquals(0f, afterLiftLeft.state.leftStickY, 0.001f)
        assertTrue(afterLiftLeft.state.rightStickX < -0.3f)
        assertTrue(afterLiftLeft.state.isButtonPressed(ControllerButtons.A))

        val cleared = engine.releaseAll()
        assertTrue(cleared.state.isNeutral)
    }

    @Test
    fun `Layout 2 touch swipe camera moves camera on right screen drag and stops cleanly when thumb pauses`() {
        val engine = MultiTouchControllerEngine()
        val touchProfile = ControllerProfile.builtInPresets().first() // Default Recommended (RajatLayout TOUCH_SWIPE)
        assertEquals("recommended", touchProfile.id)
        assertEquals("Recommended", touchProfile.name)
        assertEquals(RightLookMode.TOUCH_SWIPE, touchProfile.rightLookMode)
        engine.updateViewport(2400f, 1080f, touchProfile)
        val zones = engine.currentZones()
        assertTrue(zones.isTouchLookMode)

        // Touch open area on right half (away from buttons) and swipe right + up while holding Left Stick forward
        val swipeStartX = 1480f
        val swipeStartY = 820f
        val movingSnap = engine.onTouchEvents(
            listOf(
                TouchPoint(1L, zones.leftStickCenter.x, zones.leftStickCenter.y, TouchPhase.DOWN, timestampMs = 1000L),
                TouchPoint(1L, zones.leftStickCenter.x, zones.leftStickCenter.y - zones.stickRadius * 0.9f, TouchPhase.MOVE, timestampMs = 1016L),
                TouchPoint(2L, swipeStartX, swipeStartY, TouchPhase.DOWN, timestampMs = 1000L),
                TouchPoint(2L, swipeStartX + 55f, swipeStartY - 30f, TouchPhase.MOVE, timestampMs = 1016L),
            )
        )

        assertTrue("Left stick forward active", movingSnap.state.leftStickY > 0.5f)
        assertTrue("Touch swipe right turns camera right, got ${movingSnap.state.rightStickX}", movingSnap.state.rightStickX > 0.3f)
        assertTrue("Touch swipe up pitches camera up, got ${movingSnap.state.rightStickY}", movingSnap.state.rightStickY > 0.15f)
        assertTrue(movingSnap.touchLookActive)

        // Simulate thumb resting stationary on glass for ~90ms -> camera velocity decays to 0 while Left Stick stays forward!
        var decayed = movingSnap
        for (step in 1..5) {
            engine.tickTouchLookDecay(1016L + step * 30L)?.let { decayed = it }
        }
        assertEquals("Camera X stops when finger pauses on glass", 0f, decayed.state.rightStickX, 0.001f)
        assertEquals("Camera Y stops when finger pauses on glass", 0f, decayed.state.rightStickY, 0.001f)
        assertTrue("Left stick stays active while right thumb rests", decayed.state.leftStickY > 0.5f)
    }

    @Test
    fun `live individual button dragging updates hit test position immediately without reconnecting`() {
        val engine = MultiTouchControllerEngine()
        val baseProfile = ControllerProfile.builtInPresets().first()
        engine.updateViewport(2400f, 1080f, baseProfile)
        val initialZones = engine.currentZones()
        val oldACenter = initialZones.buttonA.center

        // Drag ONLY Button A significantly left and up (PUBG claw style)
        val draggedProfile = baseProfile.copy(
            zoneOffsets = mapOf(ControlZoneId.BUTTON_A to NormalizedOffset(dx = -0.22f, dy = -0.20f))
        )
        assertEquals(ControlZoneId.BUTTON_A, findNearestEditableZone(oldACenter.x, oldACenter.y, initialZones))

        // Live viewport update without creating a new engine or reconnecting
        engine.updateViewport(2400f, 1080f, draggedProfile)
        val updatedZones = engine.currentZones()
        val newACenter = updatedZones.buttonA.center

        // Old position no longer triggers A; new dragged position triggers A immediately!
        val tapOld = engine.onTouchEvents(listOf(TouchPoint(7L, oldACenter.x, oldACenter.y, TouchPhase.DOWN)))
        assertFalse("Old Button A position should no longer fire A", tapOld.state.isButtonPressed(ControllerButtons.A))
        engine.onTouchEvents(listOf(TouchPoint(7L, oldACenter.x, oldACenter.y, TouchPhase.UP)))

        val tapNew = engine.onTouchEvents(listOf(TouchPoint(8L, newACenter.x, newACenter.y, TouchPhase.DOWN)))
        assertTrue("Dragged Button A position fires immediately", tapNew.state.isButtonPressed(ControllerButtons.A))
    }

    @Test
    fun `default PlayStation Symmetrical layout aligns both analog sticks evenly along bottom`() {
        val sym = ControllerLayoutMetrics.compute(2400f, 1080f, ControllerProfile(id = "ps", name = "Layout 1"))
        assertEquals(sym.leftStickCenter.y, sym.rightStickCenter.y, 0.01f)
        assertEquals(sym.dpadCenter.y, sym.abxyCenter.y, 0.01f)
        assertTrue("Sticks sit below D-Pad and ABXY in Symmetrical layout", sym.leftStickCenter.y > sym.dpadCenter.y)
    }

    @Test
    fun `individual per control size scaling resizes single button or stick independently`() {
        val base = ControllerProfile.builtInPresets().first { it.id == "layout-1" }
        val zDefault = ControllerLayoutMetrics.compute(2400f, 1080f, base)

        val resized = base.copy(
            zoneScales = mapOf(
                ControlZoneId.BUTTON_A to 1.65f,
                ControlZoneId.LEFT_STICK to 1.40f,
                ControlZoneId.R2 to 1.50f,
            )
        )
        val zScaled = ControllerLayoutMetrics.compute(2400f, 1080f, resized)

        assertTrue("Button A should be ~1.65x bigger while Button B stays original size", zScaled.buttonA.radius > zDefault.buttonA.radius * 1.5f)
        assertEquals(zDefault.buttonB.radius, zScaled.buttonB.radius, 0.01f)
        assertTrue("Left stick grows while Right stick stays original size", zScaled.leftStickRadius > zDefault.leftStickRadius * 1.3f)
        assertEquals(zDefault.rightStickRadius, zScaled.rightStickRadius, 0.01f)
        assertTrue("R2 trigger grows independently", zScaled.r2Rect.width > zDefault.r2Rect.width * 1.4f)
    }

    @Test
    fun `joystick and camera rotation sensitivity scale movement and camera speed accurately`() {
        val engineLow = MultiTouchControllerEngine()
        val engineHigh = MultiTouchControllerEngine()
        val base = ControllerProfile.builtInPresets().first() // Recommended

        val lowSens = base.copy(
            leftStickConfig = base.leftStickConfig.copy(sensitivity = 0.40f),
            rightStickConfig = base.rightStickConfig.copy(sensitivity = 0.40f),
        )
        val highSens = base.copy(
            leftStickConfig = base.leftStickConfig.copy(sensitivity = 2.20f),
            rightStickConfig = base.rightStickConfig.copy(sensitivity = 2.50f),
        )

        engineLow.updateViewport(1600f, 702f, lowSens)
        engineHigh.updateViewport(1600f, 702f, highSens)
        val z = engineLow.currentZones()

        val events = listOf(
            TouchPoint(1L, z.leftStickCenter.x, z.leftStickCenter.y, TouchPhase.DOWN, 1000L),
            TouchPoint(1L, z.leftStickCenter.x + z.leftStickRadius * 0.4f, z.leftStickCenter.y, TouchPhase.MOVE, 1016L),
            TouchPoint(2L, 1050f, 400f, TouchPhase.DOWN, 1000L),
            TouchPoint(2L, 1068f, 390f, TouchPhase.MOVE, 1016L),
        )
        val outLow = engineLow.onTouchEvents(events).state
        val outHigh = engineHigh.onTouchEvents(events).state

        assertTrue("Higher joystick sensitivity produces stronger movement (${outHigh.leftStickX} vs ${outLow.leftStickX})", outHigh.leftStickX > outLow.leftStickX * 2.5f)
        assertTrue("Higher camera sensitivity produces faster rotation (${outHigh.rightStickX} vs ${outLow.rightStickX})", outHigh.rightStickX > outLow.rightStickX * 2.5f)
    }

    @Test
    fun `left handed layout mirrors movement and action sides cleanly`() {
        val rightHanded = ControllerLayoutMetrics.compute(2400f, 1080f, ControllerProfile(id = "rh", name = "RH", handedness = HandednessLayout.RIGHT_HANDED))
        val leftHanded = ControllerLayoutMetrics.compute(2400f, 1080f, ControllerProfile(id = "lh", name = "LH", handedness = HandednessLayout.LEFT_HANDED))

        assertTrue(rightHanded.buttonA.center.x > 1200f)
        assertTrue("In left-handed mode ABXY moves to left half", leftHanded.buttonA.center.x < 1200f)
    }
}
