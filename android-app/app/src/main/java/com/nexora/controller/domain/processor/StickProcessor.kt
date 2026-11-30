package com.nexora.controller.domain.processor

import com.nexora.controller.domain.model.JoystickConfig
import com.nexora.controller.domain.model.ResponseCurve
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

data class StickVector(
    val x: Float,
    val y: Float,
    val magnitude: Float,
) {
    fun toInt16X(): Short = (x.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort()
    fun toInt16Y(): Short = (y.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort()

    companion object {
        val ZERO = StickVector(0f, 0f, 0f)
    }
}

object StickProcessor {
    fun process(
        rawDeltaX: Float,
        rawDeltaY: Float,
        maxRadiusPx: Float,
        config: JoystickConfig,
    ): StickVector {
        if (maxRadiusPx <= 1f) return StickVector.ZERO

        val normX = rawDeltaX / maxRadiusPx
        // Invert Android screen Y (down-positive) into XInput Y (up-positive)
        val normY = -rawDeltaY / maxRadiusPx
        val rawMag = hypot(normX, normY)
        val deadZone = config.deadZone.coerceIn(0f, 0.45f)

        if (rawMag <= deadZone || rawMag < 1e-5f) {
            return StickVector.ZERO
        }

        val unitX = normX / rawMag
        val unitY = normY / rawMag

        // Smooth radial rescaling from [deadZone, 1.0] -> [0.0, 1.0]
        val clampedMag = rawMag.coerceAtMost(1f)
        val rescaled = ((clampedMag - deadZone) / (1f - deadZone)).coerceIn(0f, 1f)

        val curved = when (config.responseCurve) {
            ResponseCurve.LINEAR -> rescaled
            ResponseCurve.PRECISION -> rescaled.pow(1.85f)
            ResponseCurve.AGGRESSIVE -> rescaled.pow(0.65f)
            ResponseCurve.S_CURVE -> rescaled * rescaled * (3f - 2f * rescaled)
        }

        val finalMag = (curved * config.sensitivity.coerceIn(0.25f, 2.50f)).coerceIn(0f, 1f)
        return StickVector(
            x = (unitX * finalMag).coerceIn(-1f, 1f),
            y = (unitY * finalMag).coerceIn(-1f, 1f),
            magnitude = finalMag,
        )
    }
}
