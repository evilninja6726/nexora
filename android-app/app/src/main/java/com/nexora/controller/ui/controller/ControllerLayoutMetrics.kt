package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerAlignment
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import com.nexora.controller.domain.model.NormalizedOffset
import com.nexora.controller.domain.model.RightLookMode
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
    val isTouchLookMode: Boolean,
    val touchLookRect: RectZone,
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
        val isTouchLook = profile.rightLookMode == RightLookMode.TOUCH_SWIPE

        val edgePadX = unit * 0.06f
        val edgePadY = unit * 0.06f

        fun applyZoneOffset(base: Vec2, zone: ControlZoneId, extraZone: ControlZoneId? = null): Vec2 {
            val off1: NormalizedOffset? = profile.zoneOffsets[zone]
            val off2: NormalizedOffset? = extraZone?.let { profile.zoneOffsets[it] }
            val totalDx = (off1?.dx ?: 0f) + (off2?.dx ?: 0f)
            val totalDy = (off1?.dy ?: 0f) + (off2?.dy ?: 0f)
            if (totalDx == 0f && totalDy == 0f) return base
            return Vec2(
                x = (base.x + totalDx * w).coerceIn(edgePadX, w - edgePadX),
                y = (base.y + totalDy * h).coerceIn(edgePadY, h - edgePadY),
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
        val abxyBaseCenter: Vec2
        val l3Center: Vec2
        val r3Center: Vec2
        val l2Base: Vec2
        val l1Base: Vec2
        val r1Base: Vec2
        val r2Base: Vec2
        val centerBase: Vec2
        val trigH: Float

        if (profile.alignment == ControllerAlignment.SYMMETRICAL_PS) {
            val upperOuterLeftX = if (!mirrored) w * 0.18f else w * 0.82f
            val upperOuterRightX = if (!mirrored) {
                if (isTouchLook) w * 0.85f else w * 0.82f
            } else {
                if (isTouchLook) w * 0.15f else w * 0.18f
            }
            val bottomStickLeftX = if (!mirrored) w * 0.30f else w * 0.70f
            val bottomStickRightX = if (!mirrored) w * 0.68f else w * 0.32f

            dpadCenter = applyZoneOffset(Vec2(upperOuterLeftX, h * 0.44f), ControlZoneId.DPAD)
            abxyBaseCenter = applyZoneOffset(
                Vec2(upperOuterRightX, if (isTouchLook) h * 0.56f else h * 0.44f),
                ControlZoneId.ABXY_CLUSTER,
            )
            leftStickCenter = applyZoneOffset(Vec2(bottomStickLeftX, h * 0.75f), ControlZoneId.LEFT_STICK)
            rightStickCenter = applyZoneOffset(Vec2(bottomStickRightX, h * 0.75f), ControlZoneId.RIGHT_STICK)

            l3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.15f else w * 0.85f, h * 0.81f), ControlZoneId.L3)
            r3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.89f else w * 0.11f, h * 0.84f), ControlZoneId.R3)

            trigH = (h * 0.125f * btnScale).coerceIn(40f, h * 0.19f)
            l2Base = Vec2(w * 0.12f, h * 0.115f)
            l1Base = Vec2(w * 0.26f, h * 0.115f)
            r1Base = Vec2(w * 0.74f, h * 0.115f)
            r2Base = Vec2(w * 0.88f, h * 0.115f)
            centerBase = Vec2(w * 0.50f, if (isTouchLook) h * 0.22f else h * 0.44f)
        } else {
            val leftXPrimary = if (!mirrored) w * 0.19f else w * 0.81f
            val leftXSecondary = if (!mirrored) w * 0.33f else w * 0.67f
            val rightXPrimary = if (!mirrored) {
                if (isTouchLook) w * 0.85f else w * 0.81f
            } else {
                if (isTouchLook) w * 0.15f else w * 0.19f
            }
            val rightXSecondary = if (!mirrored) w * 0.67f else w * 0.33f

            leftStickCenter = applyZoneOffset(Vec2(leftXPrimary, h * 0.48f), ControlZoneId.LEFT_STICK)
            dpadCenter = applyZoneOffset(Vec2(leftXSecondary, h * 0.78f), ControlZoneId.DPAD)
            abxyBaseCenter = applyZoneOffset(
                Vec2(rightXPrimary, if (isTouchLook) h * 0.56f else h * 0.45f),
                ControlZoneId.ABXY_CLUSTER,
            )
            rightStickCenter = applyZoneOffset(Vec2(rightXSecondary, h * 0.76f), ControlZoneId.RIGHT_STICK)

            l3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.11f else w * 0.89f, h * 0.80f), ControlZoneId.L3)
            r3Center = applyZoneOffset(Vec2(if (!mirrored) w * 0.89f else w * 0.11f, h * 0.84f), ControlZoneId.R3)

            trigH = (h * 0.155f * btnScale).coerceIn(46f, h * 0.23f)
            val topRowY = h * 0.115f
            l2Base = Vec2(w * 0.105f, topRowY + trigH * 0.14f)
            l1Base = Vec2(w * 0.245f, topRowY)
            r1Base = Vec2(w * 0.755f, topRowY)
            r2Base = Vec2(w * 0.895f, topRowY + trigH * 0.14f)
            centerBase = Vec2(w * 0.50f, if (isTouchLook) h * 0.22f else h * 0.50f)
        }

        val centerA = applyZoneOffset(Vec2(abxyBaseCenter.x, abxyBaseCenter.y + actionSpread), ControlZoneId.BUTTON_A)
        val centerB = applyZoneOffset(Vec2(abxyBaseCenter.x + actionSpread, abxyBaseCenter.y), ControlZoneId.BUTTON_B)
        val centerX = applyZoneOffset(Vec2(abxyBaseCenter.x - actionSpread, abxyBaseCenter.y), ControlZoneId.BUTTON_X)
        val centerY = applyZoneOffset(Vec2(abxyBaseCenter.x, abxyBaseCenter.y - actionSpread), ControlZoneId.BUTTON_Y)

        val buttonA = CircleZone(centerA, actionBtnRadius)
        val buttonB = CircleZone(centerB, actionBtnRadius)
        val buttonX = CircleZone(centerX, actionBtnRadius)
        val buttonY = CircleZone(centerY, actionBtnRadius)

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

        val selectCenter = applyZoneOffset(Vec2(centerOrigin.x - centerGap, centerOrigin.y), ControlZoneId.BUTTON_SELECT)
        val startCenter = applyZoneOffset(Vec2(centerOrigin.x + centerGap, centerOrigin.y), ControlZoneId.BUTTON_START)
        val homeCenter = applyZoneOffset(centerOrigin, ControlZoneId.BUTTON_HOME)

        val selectRect = RectZone(
            selectCenter.x - pillW * 0.5f,
            selectCenter.y - pillH * 0.5f,
            selectCenter.x + pillW * 0.5f,
            selectCenter.y + pillH * 0.5f,
        )
        val startRect = RectZone(
            startCenter.x - pillW * 0.5f,
            startCenter.y - pillH * 0.5f,
            startCenter.x + pillW * 0.5f,
            startCenter.y + pillH * 0.5f,
        )
        val homeCircle = CircleZone(homeCenter, homeRadius)

        val touchLookRect = if (!mirrored) {
            RectZone(w * 0.44f, h * 0.14f, w * 0.985f, h * 0.96f)
        } else {
            RectZone(w * 0.015f, h * 0.14f, w * 0.56f, h * 0.96f)
        }

        return ControllerLayoutZones(
            widthPx = w,
            heightPx = h,
            leftStickCenter = leftStickCenter,
            rightStickCenter = rightStickCenter,
            stickRadius = stickRadius,
            isTouchLookMode = isTouchLook,
            touchLookRect = touchLookRect,
            dpadCenter = dpadCenter,
            dpadRadius = dpadRadius,
            abxyCenter = abxyBaseCenter,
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
