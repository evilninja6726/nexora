package com.nexora.controller.ui.controller

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticEngine(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var lastButtonsMask: Int = 0
    private var leftTriggerFullLatched: Boolean = false
    private var rightTriggerFullLatched: Boolean = false
    private var lastRumbleEpochMs: Long = 0L

    fun onStateTransition(newMask: Int, leftTrigger: Float, rightTrigger: Float, enabled: Boolean) {
        if (!enabled) {
            lastButtonsMask = newMask
            return
        }
        val newlyPressed = newMask and lastButtonsMask.inv()
        val newlyReleased = lastButtonsMask and newMask.inv()
        lastButtonsMask = newMask

        if (newlyPressed != 0) {
            pulse(durationMs = 11L, amplitude = 165)
        } else if (newlyReleased != 0) {
            pulse(durationMs = 6L, amplitude = 55)
        }

        // Tactile mechanical detent at 95% trigger pull
        if (leftTrigger >= 0.95f && !leftTriggerFullLatched) {
            leftTriggerFullLatched = true
            pulse(durationMs = 14L, amplitude = 200)
        } else if (leftTrigger < 0.85f) {
            leftTriggerFullLatched = false
        }

        if (rightTrigger >= 0.95f && !rightTriggerFullLatched) {
            rightTriggerFullLatched = true
            pulse(durationMs = 14L, amplitude = 200)
        } else if (rightTrigger < 0.85f) {
            rightTriggerFullLatched = false
        }
    }

    fun onGameRumble(leftMotor8: Int, rightMotor8: Int, enabled: Boolean) {
        if (!enabled) return
        val intensity = maxOf(leftMotor8 * 1.0f, rightMotor8 * 0.85f).toInt().coerceIn(0, 255)
        if (intensity < 12) return
        val now = System.currentTimeMillis()
        if (now - lastRumbleEpochMs < 45L) return
        lastRumbleEpochMs = now
        pulse(durationMs = 65L, amplitude = intensity)
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        }
    }
}
