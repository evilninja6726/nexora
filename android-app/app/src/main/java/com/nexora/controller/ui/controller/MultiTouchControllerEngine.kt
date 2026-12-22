package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.ControllerState
import com.nexora.controller.domain.model.RightLookMode
import com.nexora.controller.domain.processor.StickProcessor
import kotlin.math.atan2
import kotlin.math.hypot

enum class TouchPhase {
    DOWN,
    MOVE,
    UP,
    CANCEL,
}

data class TouchPoint(
    val pointerId: Long,
    val x: Float,
    val y: Float,
    val phase: TouchPhase,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class ControllerVisualSnapshot(
    val state: ControllerState = ControllerState.NEUTRAL,
    val leftKnobOffsetPxX: Float = 0f,
    val leftKnobOffsetPxY: Float = 0f,
    val rightKnobOffsetPxX: Float = 0f,
    val rightKnobOffsetPxY: Float = 0f,
    val touchLookActive: Boolean = false,
    val touchLookOriginX: Float = 0f,
    val touchLookOriginY: Float = 0f,
    val touchLookCurrentX: Float = 0f,
    val touchLookCurrentY: Float = 0f,
)

private sealed interface PointerAssignment {
    data class LeftStick(val originX: Float, val originY: Float, var currentX: Float, var currentY: Float) : PointerAssignment
    data class RightStick(val originX: Float, val originY: Float, var currentX: Float, var currentY: Float) : PointerAssignment
    data class TouchLookSwipe(
        val originX: Float,
        val originY: Float,
        var prevX: Float,
        var prevY: Float,
        var currentX: Float,
        var currentY: Float,
        var velX: Float = 0f,
        var velY: Float = 0f,
        var lastMoveMs: Long,
    ) : PointerAssignment
    data class LeftTrigger(var currentY: Float) : PointerAssignment
    data class RightTrigger(var currentY: Float) : PointerAssignment
    data class DPad(var currentX: Float, var currentY: Float) : PointerAssignment
    data class ActionCluster(var currentX: Float, var currentY: Float) : PointerAssignment
    data class DirectButton(val mask: Int) : PointerAssignment
}

/**
 * Per-frame multi-pointer gamepad engine supporting simultaneous dual 360-degree analog joysticks,
 * PUBG-style touch-screen camera swiping, analog triggers, 8-way D-pad sliding, and chorded buttons.
 */
class MultiTouchControllerEngine {
    private var profile: ControllerProfile = ControllerProfile.builtInPresets().first()
    private var zones: ControllerLayoutZones = ControllerLayoutMetrics.compute(1920f, 1080f, profile)
    private val activePointers = LinkedHashMap<Long, PointerAssignment>()

    @Synchronized
    fun updateViewport(widthPx: Float, heightPx: Float, profile: ControllerProfile) {
        this.profile = profile
        this.zones = ControllerLayoutMetrics.compute(widthPx, heightPx, profile)
    }

    @Synchronized
    fun currentZones(): ControllerLayoutZones = zones

    @Synchronized
    fun hasActiveTouchLook(): Boolean =
        activePointers.values.any { it is PointerAssignment.TouchLookSwipe }

    @Synchronized
    fun tickTouchLookDecay(nowMs: Long = System.currentTimeMillis()): ControllerVisualSnapshot? {
        var changed = false
        for (assignment in activePointers.values) {
            if (assignment is PointerAssignment.TouchLookSwipe) {
                if ((assignment.velX != 0f || assignment.velY != 0f) && (nowMs - assignment.lastMoveMs) > 26L) {
                    assignment.velX *= 0.32f
                    assignment.velY *= 0.32f
                    if (hypot(assignment.velX, assignment.velY) < 0.02f) {
                        assignment.velX = 0f
                        assignment.velY = 0f
                    }
                    changed = true
                }
            }
        }
        return if (changed) synthesizeSnapshot() else null
    }

    @Synchronized
    fun onTouchEvents(points: List<TouchPoint>): ControllerVisualSnapshot {
        for (pt in points) {
            when (pt.phase) {
                TouchPhase.DOWN -> {
                    val assigned = hitTestZone(pt.x, pt.y, pt.timestampMs)
                    if (assigned != null) {
                        activePointers[pt.pointerId] = assigned
                    }
                }
                TouchPhase.MOVE -> {
                    when (val existing = activePointers[pt.pointerId]) {
                        is PointerAssignment.LeftStick -> {
                            existing.currentX = pt.x
                            existing.currentY = pt.y
                        }
                        is PointerAssignment.RightStick -> {
                            existing.currentX = pt.x
                            existing.currentY = pt.y
                        }
                        is PointerAssignment.TouchLookSwipe -> {
                            val dx = pt.x - existing.prevX
                            val dy = pt.y - existing.prevY
                            existing.prevX = pt.x
                            existing.prevY = pt.y
                            existing.currentX = pt.x
                            existing.currentY = pt.y

                            val rawDt = pt.timestampMs - existing.lastMoveMs
                            val dtMs = if (rawDt <= 1L) 14f else rawDt.coerceIn(5L, 50L).toFloat()
                            existing.lastMoveMs = pt.timestampMs

                            val baseUnit = minOf(zones.widthPx * 0.45f, zones.heightPx)
                            val refSpeedPxPerMs = (baseUnit * 0.150f * 0.014f).coerceAtLeast(0.65f)
                            val sens = profile.rightStickConfig.sensitivity.coerceIn(0.10f, 4.00f)
                            val vertMult = profile.cameraVerticalMultiplier.coerceIn(0.25f, 2.00f)
                            var instVx = (dx / dtMs) / refSpeedPxPerMs * sens
                            var instVy = (-dy / dtMs) / refSpeedPxPerMs * sens * vertMult

                            val mag = hypot(instVx, instVy)
                            if (mag > 1f) {
                                instVx /= mag
                                instVy /= mag
                            } else if (mag < 0.012f) {
                                instVx = 0f
                                instVy = 0f
                            }

                            existing.velX = (existing.velX * 0.28f + instVx * 0.72f).coerceIn(-1f, 1f)
                            existing.velY = (existing.velY * 0.28f + instVy * 0.72f).coerceIn(-1f, 1f)
                        }
                        is PointerAssignment.LeftTrigger -> existing.currentY = pt.y
                        is PointerAssignment.RightTrigger -> existing.currentY = pt.y
                        is PointerAssignment.DPad -> {
                            existing.currentX = pt.x
                            existing.currentY = pt.y
                        }
                        is PointerAssignment.ActionCluster -> {
                            existing.currentX = pt.x
                            existing.currentY = pt.y
                        }
                        is PointerAssignment.DirectButton, null -> Unit
                    }
                }
                TouchPhase.UP, TouchPhase.CANCEL -> {
                    activePointers.remove(pt.pointerId)
                }
            }
        }
        return synthesizeSnapshot()
    }

    @Synchronized
    fun releaseAll(): ControllerVisualSnapshot {
        activePointers.clear()
        return ControllerVisualSnapshot()
    }

    private fun hitTestZone(x: Float, y: Float, timestampMs: Long): PointerAssignment? {
        val z = zones
        val slop = 14f

        // 1. Triggers & Bumpers
        if (z.l2Rect.contains(x, y, slop)) return PointerAssignment.LeftTrigger(y)
        if (z.r2Rect.contains(x, y, slop)) return PointerAssignment.RightTrigger(y)
        if (z.l1Rect.contains(x, y, slop)) return PointerAssignment.DirectButton(ControllerButtons.L1_LB)
        if (z.r1Rect.contains(x, y, slop)) return PointerAssignment.DirectButton(ControllerButtons.R1_RB)

        // 2. Dedicated L3 / R3 & Center Buttons
        if (z.buttonL3.contains(x, y, slop)) return PointerAssignment.DirectButton(ControllerButtons.L3)
        if (z.buttonR3.contains(x, y, slop)) return PointerAssignment.DirectButton(ControllerButtons.R3)
        if (z.buttonHome.contains(x, y, slop)) return PointerAssignment.DirectButton(ControllerButtons.HOME_GUIDE)
        if (z.buttonSelect.contains(x, y, slop)) return PointerAssignment.DirectButton(ControllerButtons.SELECT_BACK)
        if (z.buttonStart.contains(x, y, slop)) return PointerAssignment.DirectButton(ControllerButtons.START)

        // 3. Action Buttons (A, B, X, Y) — checks each button directly so individual button dragging works seamlessly!
        if (computeAbxyMask(x, y, z) != 0) {
            return PointerAssignment.ActionCluster(x, y)
        }

        // 4. D-Pad (8-way directional pad)
        if (CircleZone(z.dpadCenter, z.dpadRadius * 1.22f).contains(x, y, slop)) {
            return PointerAssignment.DPad(x, y)
        }

        // 5. Left Analog Joystick
        if (CircleZone(z.leftStickCenter, z.leftStickRadius * 1.38f).contains(x, y, slop)) {
            return PointerAssignment.LeftStick(z.leftStickCenter.x, z.leftStickCenter.y, x, y)
        }

        // 6. Right Camera Input: either traditional Right Joystick OR PUBG-style Touch-Screen Swipe
        if (profile.rightLookMode == RightLookMode.TOUCH_SWIPE) {
            if (z.touchLookRect.contains(x, y, slop = 24f)) {
                return PointerAssignment.TouchLookSwipe(
                    originX = x,
                    originY = y,
                    prevX = x,
                    prevY = y,
                    currentX = x,
                    currentY = y,
                    lastMoveMs = timestampMs,
                )
            }
        } else {
            if (CircleZone(z.rightStickCenter, z.rightStickRadius * 1.38f).contains(x, y, slop)) {
                return PointerAssignment.RightStick(z.rightStickCenter.x, z.rightStickCenter.y, x, y)
            }
        }

        return null
    }

    private fun synthesizeSnapshot(): ControllerVisualSnapshot {
        val z = zones
        var mask = 0
        var lx = 0f
        var ly = 0f
        var rx = 0f
        var ry = 0f
        var lt = 0f
        var rt = 0f
        var leftKnobX = 0f
        var leftKnobY = 0f
        var rightKnobX = 0f
        var rightKnobY = 0f
        var touchLookActive = false
        var touchOriginX = 0f
        var touchOriginY = 0f
        var touchCurrX = 0f
        var touchCurrY = 0f

        for (assignment in activePointers.values) {
            when (assignment) {
                is PointerAssignment.DirectButton -> {
                    mask = mask or assignment.mask
                }
                is PointerAssignment.LeftTrigger -> {
                    lt = maxOf(lt, computeTriggerPull(assignment.currentY, z.l2Rect))
                }
                is PointerAssignment.RightTrigger -> {
                    rt = maxOf(rt, computeTriggerPull(assignment.currentY, z.r2Rect))
                }
                is PointerAssignment.DPad -> {
                    mask = mask or computeDpadMask(assignment.currentX, assignment.currentY, z.dpadCenter, z.dpadRadius)
                }
                is PointerAssignment.ActionCluster -> {
                    mask = mask or computeAbxyMask(assignment.currentX, assignment.currentY, z)
                }
                is PointerAssignment.LeftStick -> {
                    val rawDx = assignment.currentX - assignment.originX
                    val rawDy = assignment.currentY - assignment.originY
                    val vec = StickProcessor.process(rawDx, rawDy, z.leftStickRadius, profile.leftStickConfig)
                    lx = vec.x
                    ly = vec.y
                    val dist = hypot(rawDx, rawDy)
                    val clampScale = if (dist > z.leftStickRadius && dist > 0f) z.leftStickRadius / dist else 1f
                    leftKnobX = rawDx * clampScale
                    leftKnobY = rawDy * clampScale
                }
                is PointerAssignment.RightStick -> {
                    val rawDx = assignment.currentX - assignment.originX
                    val rawDy = assignment.currentY - assignment.originY
                    val vec = StickProcessor.process(rawDx, rawDy, z.rightStickRadius, profile.rightStickConfig)
                    val vertMult = profile.cameraVerticalMultiplier.coerceIn(0.25f, 2.00f)
                    rx = vec.x
                    ry = (vec.y * vertMult).coerceIn(-1f, 1f)
                    val dist = hypot(rawDx, rawDy)
                    val clampScale = if (dist > z.rightStickRadius && dist > 0f) z.rightStickRadius / dist else 1f
                    rightKnobX = rawDx * clampScale
                    rightKnobY = rawDy * clampScale
                }
                is PointerAssignment.TouchLookSwipe -> {
                    rx = assignment.velX.coerceIn(-1f, 1f)
                    ry = assignment.velY.coerceIn(-1f, 1f)
                    touchLookActive = true
                    touchOriginX = assignment.originX
                    touchOriginY = assignment.originY
                    touchCurrX = assignment.currentX
                    touchCurrY = assignment.currentY
                }
            }
        }

        return ControllerVisualSnapshot(
            state = ControllerState(
                buttonsMask = mask,
                leftStickX = lx,
                leftStickY = ly,
                rightStickX = rx,
                rightStickY = ry,
                leftTrigger = lt,
                rightTrigger = rt,
            ),
            leftKnobOffsetPxX = leftKnobX,
            leftKnobOffsetPxY = leftKnobY,
            rightKnobOffsetPxX = rightKnobX,
            rightKnobOffsetPxY = rightKnobY,
            touchLookActive = touchLookActive,
            touchLookOriginX = touchOriginX,
            touchLookOriginY = touchOriginY,
            touchLookCurrentX = touchCurrX,
            touchLookCurrentY = touchCurrY,
        )
    }

    private fun computeTriggerPull(touchY: Float, rect: RectZone): Float {
        if (rect.height <= 1f) return 1f
        val normalized = ((touchY - rect.top) / rect.height).coerceIn(0f, 1.25f)
        return (0.25f + normalized * 0.85f).coerceIn(0.25f, 1.0f)
    }

    private fun computeDpadMask(x: Float, y: Float, center: Vec2, radius: Float): Int {
        val dx = x - center.x
        val dy = y - center.y
        val dist = hypot(dx, dy)
        if (dist < radius * 0.16f) return 0

        val angleDeg = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0
        return when {
            angleDeg >= 337.5 || angleDeg < 22.5 -> ControllerButtons.DPAD_RIGHT
            angleDeg < 67.5 -> ControllerButtons.DPAD_RIGHT or ControllerButtons.DPAD_DOWN
            angleDeg < 112.5 -> ControllerButtons.DPAD_DOWN
            angleDeg < 157.5 -> ControllerButtons.DPAD_DOWN or ControllerButtons.DPAD_LEFT
            angleDeg < 202.5 -> ControllerButtons.DPAD_LEFT
            angleDeg < 247.5 -> ControllerButtons.DPAD_LEFT or ControllerButtons.DPAD_UP
            angleDeg < 292.5 -> ControllerButtons.DPAD_UP
            else -> ControllerButtons.DPAD_UP or ControllerButtons.DPAD_RIGHT
        }
    }

    private fun computeAbxyMask(x: Float, y: Float, z: ControllerLayoutZones): Int {
        var mask = 0
        if (z.buttonA.contains(x, y, z.buttonA.radius * 0.36f)) mask = mask or ControllerButtons.A
        if (z.buttonB.contains(x, y, z.buttonB.radius * 0.36f)) mask = mask or ControllerButtons.B
        if (z.buttonX.contains(x, y, z.buttonX.radius * 0.36f)) mask = mask or ControllerButtons.X
        if (z.buttonY.contains(x, y, z.buttonY.radius * 0.36f)) mask = mask or ControllerButtons.Y
        return mask
    }
}
