package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControlZoneId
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

        val leftXPrimary = if (!mirrored) w * 0.19f else w * 0.81f
        val leftXSecondary = if (!mirrored) w * 0.33f else w * 0.67f
        val rightXPrimary = if (!mirrored) w * 0.81f else w * 0.19f
        val rightXSecondary = if (!mirrored) w * 0.67f else w * 0.33f

        // Ergonomic asymmetrical modern console layout (Left Stick upper-left, D-pad lower-inner-left,
        // ABXY upper-right, Right Stick lower-inner-right)
        val stickRadius = (unit * 0.155f * stickScale).coerceIn(36f, h * 0.25f)
        val leftStickCenter = applyZoneOffset(Vec2(leftXPrimary, h * 0.46f), ControlZoneId.LEFT_STICK)
        val dpadCenter = applyZoneOffset(Vec2(leftXSecondary, h * 0.77f), ControlZoneId.DPAD)
        val dpadRadius = (unit * 0.125f * btnScale).coerceIn(32f, h * 0.20f)

        val abxyCenter = applyZoneOffset(Vec2(rightXPrimary, h * 0.45f), ControlZoneId.ABXY_CLUSTER)
        val actionBtnRadius = (unit * 0.064f * btnScale).coerceIn(22f, h * 0.10f)
        val actionSpread = actionBtnRadius * 1.92f

        val buttonA = CircleZone(Vec2(abxyCenter.x, abxyCenter.y + actionSpread), actionBtnRadius)
        val buttonB = CircleZone(Vec2(abxyCenter.x + actionSpread, abxyCenter.y), actionBtnRadius)
        val buttonX = CircleZone(Vec2(abxyCenter.x - actionSpread, abxyCenter.y), actionBtnRadius)
        val buttonY = CircleZone(Vec2(abxyCenter.x, abxyCenter.y - actionSpread), actionBtnRadius)

        val rightStickCenter = applyZoneOffset(Vec2(rightXSecondary, h * 0.76f), ControlZoneId.RIGHT_STICK)

        // Dedicated tactile L3 / R3 buttons positioned ergonomically near each stick
        val clickRadius = (unit * 0.045f * btnScale).coerceIn(18f, 44f)
        val l3Center = applyZoneOffset(
            Vec2(if (!mirrored) w * 0.11f else w * 0.89f, h * 0.78f),
            ControlZoneId.L3
        )
        val r3Center = applyZoneOffset(
            Vec2(if (!mirrored) w * 0.89f else w * 0.11f, h * 0.78f),
            ControlZoneId.R3
        )

        // Top shoulder (L1/R1) & analog pull trigger (L2/R2) zones
        val trigW = (w * 0.115f * btnScale).coerceIn(64f, w * 0.18f)
        val trigH = (h * 0.165f * btnScale).coerceIn(48f, h * 0.24f)
        val bumpW = (w * 0.115f * btnScale).coerceIn(64f, w * 0.18f)
        val bumpH = (h * 0.105f * btnScale).coerceIn(36f, h * 0.16f)

        val topRowY = h * 0.115f
        val l2Center = applyZoneOffset(Vec2(w * 0.105f, topRowY + trigH * 0.18f), ControlZoneId.L2)
        val l1Center = applyZoneOffset(Vec2(w * 0.245f, topRowY), ControlZoneId.L1)
        val r1Center = applyZoneOffset(Vec2(w * 0.755f, topRowY), ControlZoneId.R1)
        val r2Center = applyZoneOffset(Vec2(w * 0.895f, topRowY + trigH * 0.18f), ControlZoneId.R2)

        val l2Rect = RectZone(l2Center.x - trigW * 0.5f, l2Center.y - trigH * 0.5f, l2Center.x + trigW * 0.5f, l2Center.y + trigH * 0.5f)
        val l1Rect = RectZone(l1Center.x - bumpW * 0.5f, l1Center.y - bumpH * 0.5f, l1Center.x + bumpW * 0.5f, l1Center.y + bumpH * 0.5f)
        val r1Rect = RectZone(r1Center.x - bumpW * 0.5f, r1Center.y - bumpH * 0.5f, r1Center.x + bumpW * 0.5f, r1Center.y + bumpH * 0.5f)
        val r2Rect = RectZone(r2Center.x - trigW * 0.5f, r2Center.y - trigH * 0.5f, r2Center.x + trigW * 0.5f, r2Center.y + trigH * 0.5f)

        // Center Console Cluster: Select/Back, Home/Guide, Start
        val centerOrigin = applyZoneOffset(Vec2(w * 0.50f, h * 0.50f), ControlZoneId.CENTER_BAR)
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
