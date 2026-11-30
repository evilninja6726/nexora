package com.nexora.controller.domain.processor

import com.nexora.controller.domain.model.JoystickConfig

data class StickVector(
    val x: Float,
    val y: Float,
    val magnitude: Float,
) {
    fun toInt16X(): Short = TODO("RED: implement StickVector.toInt16X")
    fun toInt16Y(): Short = TODO("RED: implement StickVector.toInt16Y")
}

object StickProcessor {
    fun process(
        rawDeltaX: Float,
        rawDeltaY: Float,
        maxRadiusPx: Float,
        config: JoystickConfig,
    ): StickVector = TODO("RED: implement StickProcessor.process")
}
