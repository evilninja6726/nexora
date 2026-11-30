package com.nexora.controller.ui.controller

import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.ControllerState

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
)

data class ControllerVisualSnapshot(
    val state: ControllerState = ControllerState.NEUTRAL,
    val leftKnobOffsetPxX: Float = 0f,
    val leftKnobOffsetPxY: Float = 0f,
    val rightKnobOffsetPxX: Float = 0f,
    val rightKnobOffsetPxY: Float = 0f,
)

class MultiTouchControllerEngine {
    fun updateViewport(widthPx: Float, heightPx: Float, profile: ControllerProfile) {
        TODO("RED: implement MultiTouchControllerEngine.updateViewport")
    }

    fun onTouchEvents(points: List<TouchPoint>): ControllerVisualSnapshot {
        TODO("RED: implement MultiTouchControllerEngine.onTouchEvents")
    }

    fun releaseAll(): ControllerVisualSnapshot {
        TODO("RED: implement MultiTouchControllerEngine.releaseAll")
    }
}
