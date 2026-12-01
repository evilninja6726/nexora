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
    val leftStickRadius: Float,
    val rightStickRadius: Float,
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
) {
    val stickRadius: Float get() = leftStickRadius
}

object ControllerLayoutMetrics {
    fun compute(widthPx: Float, heightPx: Float, profile: ControllerProfile): ControllerLayoutZones {
        val w = widthPx.coerceAtLeast(320f)
        val h = heightPx.coerceAtLeast(240f)
        val unit = min(w * 0.45f, h)

        val btnScale = profile.buttonScale.coerceIn(0.50f, 1.80f)
        val stickScale = profile.joystickScale.coerceIn(0.50f, 1.80f)
        val mirrored = profile.handedness == HandednessLayout.LEFT_HANDED
        val isTouchLook = profile.rightLookMode == RightLookMode.TOUCH_SWIPE

        val edgePadX = unit * 0.05f
        val edgePadY = unit * 0.05f

        fun zoneScale(zone: ControlZoneId): Float =
            (profile.zoneScales[zone] ?: 1.0f).coerceIn(0.50f, 2.00f)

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

        val baseStickRadius = (unit * 0.150f * stickScale).coerceIn(30f, h * 0.28f)
        val leftStickRadius = (baseStickRadius * zoneScale(ControlZoneId.LEFT_STICK)).coerceIn(26f, h * 0.34f)
        val rightStickRadius = (baseStickRadius * zoneScale(ControlZoneId.RIGHT_STICK)).coerceIn(26f, h * 0.34f)
        val dpadRadius = (unit * 0.120f * btnScale * zoneScale(ControlZoneId.DPAD)).coerceIn(24f, h * 0.28f)
        val actionBtnRadius = (unit * 0.062f * btnScale).coerceIn(18f, h * 0.14f)
        val actionSpread = actionBtnRadius * 1.92f
        val clickRadius = (unit * 0.044f * btnScale).coerceIn(14f, 64f)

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
        val baseTrigH: Float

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

            baseTrigH = (h * 0.125f * btnScale).coerceIn(32f, h * 0.24f)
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

            baseTrigH = (h * 0.155f * btnScale).coerceIn(36f, h * 0.28f)
            val topRowY = h * 0.115f
            l2Base = Vec2(w * 0.105f, topRowY + baseTrigH * 0.14f)
            l1Base = Vec2(w * 0.245f, topRowY)
            r1Base = Vec2(w * 0.755f, topRowY)
            r2Base = Vec2(w * 0.895f, topRowY + baseTrigH * 0.14f)
            centerBase = Vec2(w * 0.50f, if (isTouchLook) h * 0.22f else h * 0.50f)
        }

        val centerA = applyZoneOffset(Vec2(abxyBaseCenter.x, abxyBaseCenter.y + actionSpread), ControlZoneId.BUTTON_A)
        val centerB = applyZoneOffset(Vec2(abxyBaseCenter.x + actionSpread, abxyBaseCenter.y), ControlZoneId.BUTTON_B)
        val centerX = applyZoneOffset(Vec2(abxyBaseCenter.x - actionSpread, abxyBaseCenter.y), ControlZoneId.BUTTON_X)
        val centerY = applyZoneOffset(Vec2(abxyBaseCenter.x, abxyBaseCenter.y - actionSpread), ControlZoneId.BUTTON_Y)

        val buttonA = CircleZone(centerA, (actionBtnRadius * zoneScale(ControlZoneId.BUTTON_A)).coerceIn(16f, h * 0.20f))
        val buttonB = CircleZone(centerB, (actionBtnRadius * zoneScale(ControlZoneId.BUTTON_B)).coerceIn(16f, h * 0.20f))
        val buttonX = CircleZone(centerX, (actionBtnRadius * zoneScale(ControlZoneId.BUTTON_X)).coerceIn(16f, h * 0.20f))
        val buttonY = CircleZone(centerY, (actionBtnRadius * zoneScale(ControlZoneId.BUTTON_Y)).coerceIn(16f, h * 0.20f))

        val baseTrigW = (w * 0.118f * btnScale).coerceIn(48f, w * 0.24f)
        val baseBumpW = (w * 0.115f * btnScale).coerceIn(48f, w * 0.24f)
        val baseBumpH = (h * 0.105f * btnScale).coerceIn(28f, h * 0.22f)

        val l2Scale = zoneScale(ControlZoneId.L2)
        val r2Scale = zoneScale(ControlZoneId.R2)
        val l1Scale = zoneScale(ControlZoneId.L1)
        val r1Scale = zoneScale(ControlZoneId.R1)

        val l2W = baseTrigW * l2Scale
        val l2H = baseTrigH * l2Scale
        val r2W = baseTrigW * r2Scale
        val r2H = baseTrigH * r2Scale
        val l1W = baseBumpW * l1Scale
        val l1H = baseBumpH * l1Scale
        val r1W = baseBumpW * r1Scale
        val r1H = baseBumpH * r1Scale

        val l2Center = applyZoneOffset(l2Base, ControlZoneId.L2)
        val l1Center = applyZoneOffset(l1Base, ControlZoneId.L1)
        val r1Center = applyZoneOffset(r1Base, ControlZoneId.R1)
        val r2Center = applyZoneOffset(r2Base, ControlZoneId.R2)

        val l2Rect = RectZone(l2Center.x - l2W * 0.5f, l2Center.y - l2H * 0.5f, l2Center.x + l2W * 0.5f, l2Center.y + l2H * 0.5f)
        val l1Rect = RectZone(l1Center.x - l1W * 0.5f, l1Center.y - l1H * 0.5f, l1Center.x + l1W * 0.5f, l1Center.y + l1H * 0.5f)
        val r1Rect = RectZone(r1Center.x - r1W * 0.5f, r1Center.y - r1H * 0.5f, r1Center.x + r1W * 0.5f, r1Center.y + r1H * 0.5f)
        val r2Rect = RectZone(r2Center.x - r2W * 0.5f, r2Center.y - r2H * 0.5f, r2Center.x + r2W * 0.5f, r2Center.y + r2H * 0.5f)

        val centerOrigin = applyZoneOffset(centerBase, ControlZoneId.CENTER_BAR)
        val baseHomeRadius = (unit * 0.052f * btnScale).coerceIn(16f, 56f)
        val basePillW = (unit * 0.095f * btnScale).coerceIn(36f, 112f)
        val basePillH = (unit * 0.058f * btnScale).coerceIn(22f, 64f)
        val centerGap = baseHomeRadius + basePillW * 0.78f

        val selScale = zoneScale(ControlZoneId.BUTTON_SELECT)
        val startScale = zoneScale(ControlZoneId.BUTTON_START)
        val homeScale = zoneScale(ControlZoneId.BUTTON_HOME)

        val selectCenter = applyZoneOffset(Vec2(centerOrigin.x - centerGap, centerOrigin.y), ControlZoneId.BUTTON_SELECT)
        val startCenter = applyZoneOffset(Vec2(centerOrigin.x + centerGap, centerOrigin.y), ControlZoneId.BUTTON_START)
        val homeCenter = applyZoneOffset(centerOrigin, ControlZoneId.BUTTON_HOME)

        val selW = basePillW * selScale
        val selH = basePillH * selScale
        val stW = basePillW * startScale
        val stH = basePillH * startScale

        val selectRect = RectZone(
            selectCenter.x - selW * 0.5f,
            selectCenter.y - selH * 0.5f,
            selectCenter.x + selW * 0.5f,
            selectCenter.y + selH * 0.5f,
        )
        val startRect = RectZone(
            startCenter.x - stW * 0.5f,
            startCenter.y - stH * 0.5f,
            startCenter.x + stW * 0.5f,
            startCenter.y + stH * 0.5f,
        )
        val homeCircle = CircleZone(homeCenter, (baseHomeRadius * homeScale).coerceIn(14f, 72f))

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
            leftStickRadius = leftStickRadius,
            rightStickRadius = rightStickRadius,
            isTouchLookMode = isTouchLook,
            touchLookRect = touchLookRect,
            dpadCenter = dpadCenter,
            dpadRadius = dpadRadius,
            abxyCenter = abxyBaseCenter,
            buttonA = buttonA,
            buttonB = buttonB,
            buttonX = buttonX,
            buttonY = buttonY,
            buttonL3 = CircleZone(l3Center, (clickRadius * zoneScale(ControlZoneId.L3)).coerceIn(14f, 72f)),
            buttonR3 = CircleZone(r3Center, (clickRadius * zoneScale(ControlZoneId.R3)).coerceIn(14f, 72f)),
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
