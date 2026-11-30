package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerAlignment
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import com.nexora.controller.domain.model.NormalizedOffset
import kotlin.math.min

data class Vec2(val x: Float, val y: Float)

data class CircleZone(val center: Vec2, val radius: Float) {
    fun contains(x: Float, y: Float, slop: Float = 0f): Boolean {
        val dx = x - center.x
        val dy = y - center.y
        val r = radius + slop
        return dx * dx + dy * dy <= r * r
    }
}

data class RectZone(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    fun contains(x: Float, y: Float, slop: Float = 0f): Boolean =
        x >= left - slop && x <= right + slop && y >= top - slop && y <= bottom + slop
}

data class ControllerLayoutZones(
    val widthPx: Float,
    val heightPx: Float,
    val leftStickCenter: Vec2,
    val rightStickCenter: Vec2,
    val stickRadius: Float,
    val dpadCenter: Vec2,
    val dpadRadius: Float,
    val abxyCenter: Vec2,
    val buttonA: CircleZone,
    val buttonB: CircleZone,
    val buttonX: CircleZone,
    val buttonY: CircleZone,
    val buttonL3: CircleZone,
    val buttonR3: CircleZone,
    val buttonSelect: RectZone,
    val buttonHome: CircleZone,
    val buttonStart: RectZone,
    val l1Rect: RectZone,
    val r1Rect: RectZone,
    val l2Rect: RectZone,
    val r2Rect: RectZone,
)

object ControllerLayoutMetrics {
    fun compute(widthPx: Float, heightPx: Float, profile: ControllerProfile): ControllerLayoutZones {
        val w = widthPx.coerceAtLeast(320f)
        val h = heightPx.coerceAtLeast(240f)
        val unit = min(w * 0.45f, h)

        val btnScale = profile.buttonScale.coerceIn(0.70f, 1.50f)
        val stickScale = profile.joystickScale.coerceIn(0.70f, 1.50f)
        val mirrored = profile.handedness == HandednessLayout.LEFT_HANDED

        fun applyZoneOffset(base: Vec2, zone: ControlZoneId): Vec2 {
            val off: NormalizedOffset = profile.zoneOffsets[zone] ?: return base
            return Vec2(
                x = (base.x + off.dx * w).coerceIn(unit * 0.08f, w - unit * 0.08f),
                y = (base.y + off.dy * h).coerceIn(unit * 0.08f, h - unit * 0.08f),
            )
        }

        val stickRadius = (unit * 0.150f * stickScale).coerceIn(36f, h * 0.24f)
        val dpadRadius = (unit * 0.120f * btnScale).coerceIn(32f, h * 0.19f)
        val actionBtnRadius = (unit * 0.062f * btnScale).coerceIn(22f, h * 0.098f)
        val actionSpread = actionBtnRadius * 1.92f
        val clickRadius = (unit * 0.044f * btnScale).coerceIn(18f, 42f)

        val leftStickCenter: Vec2
        val rightStickCenter: Vec2
        val dpadCenter: Vec2
        val abxyCenter: Vec2
        val l3Center: Vec2
        val r3Center: Vec2
        val l2Base: Vec2
        val l1Base: Vec2
        val r1Base: Vec2
        val r2Base: Vec2
        val centerBase: Vec2
        val trigH: Float

        if (profile.alignment == ControllerAlignment.SYMMETRICAL_PS) {
            // Option 2 — PlayStation Symmetrical (DualSense Style):
            // D-Pad & ABXY symmetrically at upper thumb height; both Analog Sticks aligned symmetrically along the bottom!
            val upperOuterLeftX = if (!mirrored) w * 0.18f else w * 0.82f
            val upperOuterRightX = if (!mirrored) w * 0.82f else w * 0.18f
            val bottomStickLeftX = if (!mirrored) w * 0.32f else w * 0.68f
            val bottomStickRightX = if (!mirrored) w * 0.68f else w * 0.32f

            dpadCenter = applyZoneOffset(Vec2(upperOuterLeftX, h * 0.44f), ControlZoneId.DPAD)
            abxyCenter = applyZoneOffset(Vec2(upperOuterRightX, h * 0.44f), ControlZoneId.ABXY_CLUSTER)
            leftStickCenter = applyZoneOffset(Vec2(bottomStickLeftX, h * 0.75f), ControlZoneId.LEFT_STICK)
            rightStickCenter = applyZoneOffset(Vec2(bottomStickRightX, h * 0.75f), ControlZoneId.RIGHT_STICK)

            l3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.16f else w * 0.84f, h * 0.81f), ControlZoneId.L3)
            r3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.84f else w * 0.16f, h * 0.81f), ControlZoneId.R3)

            trigH = (h * 0.125f * btnScale).coerceIn(40f, h * 0.19f)
            l2Base = Vec2(w * 0.12f, h * 0.115f)
            l1Base = Vec2(w * 0.26f, h * 0.115f)
            r1Base = Vec2(w * 0.74f, h * 0.115f)
            r2Base = Vec2(w * 0.88f, h * 0.115f)
            centerBase = Vec2(w * 0.50f, h * 0.44f)
        } else {
            // Asymmetrical Xbox Style:
            val leftXPrimary = if (!mirrored) w * 0.19f else w * 0.81f
            val leftXSecondary = if (!mirrored) w * 0.33f else w * 0.67f
            val rightXPrimary = if (!mirrored) w * 0.81f else w * 0.19f
            val rightXSecondary = if (!mirrored) w * 0.67f else w * 0.33f

            leftStickCenter = applyZoneOffset(Vec2(leftXPrimary, h * 0.46f), ControlZoneId.LEFT_STICK)
            dpadCenter = applyZoneOffset(Vec2(leftXSecondary, h * 0.77f), ControlZoneId.DPAD)
            abxyCenter = applyZoneOffset(Vec2(rightXPrimary, h * 0.45f), ControlZoneId.ABXY_CLUSTER)
            rightStickCenter = applyZoneOffset(Vec2(rightXSecondary, h * 0.76f), ControlZoneId.RIGHT_STICK)

            l3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.11f else w * 0.89f, h * 0.78f), ControlZoneId.L3)
            r3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.89f else w * 0.11f, h * 0.78f), ControlZoneId.R3)

            trigH = (h * 0.165f * btnScale).coerceIn(48f, h * 0.24f)
            val topRowY = h * 0.115f
            l2Base = Vec2(w * 0.105f, topRowY + trigH * 0.18f)
            l1Base = Vec2(w * 0.245f, topRowY)
            r1Base = Vec2(w * 0.755f, topRowY)
            r2Base = Vec2(w * 0.895f, topRowY + trigH * 0.18f)
            centerBase = Vec2(w * 0.50f, h * 0.50f)
        }

        val buttonA = CircleZone(Vec2(abxyCenter.x, abxyCenter.y + actionSpread), actionBtnRadius)
        val buttonB = CircleZone(Vec2(abxyCenter.x + actionSpread, abxyCenter.y), actionBtnRadius)
        val buttonX = CircleZone(Vec2(abxyCenter.x - actionSpread, abxyCenter.y), actionBtnRadius)
        val buttonY = CircleZone(Vec2(abxyCenter.x, abxyCenter.y - actionSpread), actionBtnRadius)

        val trigW = (w * 0.118f * btnScale).coerceIn(64f, w * 0.18f)
        val bumpW = (w * 0.115f * btnScale).coerceIn(64f, w * 0.18f)
        val bumpH = (h * 0.105f * btnScale).coerceIn(36f, h * 0.16f)

        val l2Center = applyZoneOffset(l2Base, ControlZoneId.L2)
        val l1Center = applyZoneOffset(l1Base, ControlZoneId.L1)
        val r1Center = applyZoneOffset(r1Base, ControlZoneId.R1)
        val r2Center = applyZoneOffset(r2Base, ControlZoneId.R2)

        val l2Rect = RectZone(l2Center.x - trigW * 0.5f, l2Center.y - trigH * 0.5f, l2Center.x + trigW * 0.5f, l2Center.y + trigH * 0.5f)
        val l1Rect = RectZone(l1Center.x - bumpW * 0.5f, l1Center.y - bumpH * 0.5f, l1Center.x + bumpW * 0.5f, l1Center.y + bumpH * 0.5f)
        val r1Rect = RectZone(r1Center.x - bumpW * 0.5f, r1Center.y - bumpH * 0.5f, r1Center.x + bumpW * 0.5f, r1Center.y + bumpH * 0.5f)
        val r2Rect = RectZone(r2Center.x - trigW * 0.5f, r2Center.y - trigH * 0.5f, r2Center.x + trigW * 0.5f, r2Center.y + trigH * 0.5f)

        val centerOrigin = applyZoneOffset(centerBase, ControlZoneId.CENTER_BAR)
        val homeRadius = (unit * 0.052f * btnScale).coerceIn(20f, 44f)
        val pillW = (unit * 0.095f * btnScale).coerceIn(42f, 92f)
        val pillH = (unit * 0.058f * btnScale).coerceIn(26f, 52f)
        val centerGap = homeRadius + pillW * 0.78f

        val selectRect = RectZone(
            centerOrigin.x - centerGap - pillW * 0.5f,
            centerOrigin.y - pillH * 0.5f,
            centerOrigin.x - centerGap + pillW * 0.5f,
            centerOrigin.y + pillH * 0.5f,
        )
        val startRect = RectZone(
            centerOrigin.x + centerGap - pillW * 0.5f,
            centerOrigin.y - pillH * 0.5f,
            centerOrigin.x + centerGap + pillW * 0.5f,
            centerOrigin.y + pillH * 0.5f,
        )
        val homeCircle = CircleZone(centerOrigin, homeRadius)

        return ControllerLayoutZones(
            widthPx = w,
            heightPx = h,
            leftStickCenter = leftStickCenter,
            rightStickCenter = rightStickCenter,
            stickRadius = stickRadius,
            dpadCenter = dpadCenter,
            dpadRadius = dpadRadius,
            abxyCenter = abxyCenter,
            buttonA = buttonA,
            buttonB = buttonB,
            buttonX = buttonX,
            buttonY = buttonY,
            buttonL3 = CircleZone(l3Center, clickRadius),
            buttonR3 = CircleZone(r3Center, clickRadius),
            buttonSelect = selectRect,
            buttonHome = homeCircle,
            buttonStart = startRect,
            l1Rect = l1Rect,
            r1Rect = r1Rect,
            l2Rect = l2Rect,
            r2Rect = r2Rect,
        )
    }
}
