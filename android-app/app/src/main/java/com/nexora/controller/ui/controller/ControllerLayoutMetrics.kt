package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControllerProfile

data class Vec2(val x: Float, val y: Float)
data class CircleZone(val center: Vec2, val radius: Float)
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
    fun compute(widthPx: Float, heightPx: Float, profile: ControllerProfile): ControllerLayoutZones =
        TODO("RED: implement ControllerLayoutMetrics.compute")
}
