package com.nexora.controller.domain.model

import kotlinx.serialization.Serializable

/**
 * Standard XInput + Home/Guide button bitmask definitions used identically across
 * Android, wire UDP packets, macOS Companion, and CrossOver XInput DLL.
 */
object ControllerButtons {
    const val DPAD_UP: Int        = 0x0001
    const val DPAD_DOWN: Int      = 0x0002
    const val DPAD_LEFT: Int      = 0x0004
    const val DPAD_RIGHT: Int     = 0x0008
    const val START: Int          = 0x0010
    const val SELECT_BACK: Int    = 0x0020
    const val L3: Int             = 0x0040
    const val R3: Int             = 0x0080
    const val L1_LB: Int          = 0x0100
    const val R1_RB: Int          = 0x0200
    const val HOME_GUIDE: Int     = 0x0400
    const val A: Int              = 0x1000
    const val B: Int              = 0x2000
    const val X: Int              = 0x4000
    const val Y: Int              = 0x8000
    const val ALL_VALID_MASK: Int = 0xF7FF
}

/**
 * Immutable snapshot of the complete NEXORA controller input state.
 * Stick axes are normalized [-1f, 1f] (X right-positive, Y up-positive) and converted
 * to signed 16-bit [-32767, 32767] on wire transmission.
 */
data class ControllerState(
    val buttonsMask: Int = 0,
    val leftStickX: Float = 0f,
    val leftStickY: Float = 0f,
    val rightStickX: Float = 0f,
    val rightStickY: Float = 0f,
    val leftTrigger: Float = 0f,   // 0f..1f -> 0..255 on wire
    val rightTrigger: Float = 0f,  // 0f..1f -> 0..255 on wire
) {
    fun isButtonPressed(mask: Int): Boolean = (buttonsMask and mask) != 0

    val isNeutral: Boolean
        get() = buttonsMask == 0 &&
            leftStickX == 0f && leftStickY == 0f &&
            rightStickX == 0f && rightStickY == 0f &&
            leftTrigger == 0f && rightTrigger == 0f

    companion object {
        val NEUTRAL = ControllerState()
    }
}

@Serializable
enum class ResponseCurve {
    LINEAR,
    PRECISION,
    AGGRESSIVE,
    S_CURVE,
}

@Serializable
enum class HandednessLayout {
    RIGHT_HANDED,
    LEFT_HANDED,
}

@Serializable
enum class ControllerAlignment {
    SYMMETRICAL_PS,
    ASYMMETRICAL_XBOX,
}

@Serializable
enum class RightLookMode {
    JOYSTICK,
    TOUCH_SWIPE,
}

@Serializable
data class JoystickConfig(
    val deadZone: Float = 0.12f,
    val sensitivity: Float = 1.0f,
    val responseCurve: ResponseCurve = ResponseCurve.PRECISION,
)

@Serializable
enum class ControlZoneId {
    LEFT_STICK,
    RIGHT_STICK,
    DPAD,
    ABXY_CLUSTER,
    BUTTON_A,
    BUTTON_B,
    BUTTON_X,
    BUTTON_Y,
    L1,
    R1,
    L2,
    R2,
    L3,
    R3,
    CENTER_BAR,
    BUTTON_SELECT,
    BUTTON_HOME,
    BUTTON_START,
    ;

    fun friendlyName(): String = when (this) {
        LEFT_STICK -> "Left Stick"
        RIGHT_STICK -> "Right Stick"
        DPAD -> "D-Pad"
        ABXY_CLUSTER -> "Action Buttons"
        BUTTON_A -> "A Button"
        BUTTON_B -> "B Button"
        BUTTON_X -> "X Button"
        BUTTON_Y -> "Y Button"
        L1 -> "L1 Button"
        R1 -> "R1 Button"
        L2 -> "L2 Trigger"
        R2 -> "R2 Trigger"
        L3 -> "L3 Button"
        R3 -> "R3 Button"
        CENTER_BAR -> "Center Buttons"
        BUTTON_SELECT -> "Select Button"
        BUTTON_HOME -> "Home Button"
        BUTTON_START -> "Start Button"
    }
}

@Serializable
data class NormalizedOffset(
    val dx: Float = 0f,
    val dy: Float = 0f,
)

@Serializable
data class CustomKeyMapping(
    val buttonOrAction: String,
    val macKeyName: String,
)

@Serializable
data class ControllerProfile(
    val id: String,
    val name: String,
    val gameTitle: String = "Default Layout",
    val preferXInput: Boolean = true,
    val buttonScale: Float = 1.0f,
    val joystickScale: Float = 1.0f,
    val controlOpacity: Float = 0.90f,
    val hapticsEnabled: Boolean = true,
    val alignment: ControllerAlignment = ControllerAlignment.SYMMETRICAL_PS,
    val rightLookMode: RightLookMode = RightLookMode.JOYSTICK,
    val handedness: HandednessLayout = HandednessLayout.RIGHT_HANDED,
    val leftStickConfig: JoystickConfig = JoystickConfig(deadZone = 0.12f, sensitivity = 1.0f, responseCurve = ResponseCurve.LINEAR),
    val rightStickConfig: JoystickConfig = JoystickConfig(deadZone = 0.10f, sensitivity = 1.0f, responseCurve = ResponseCurve.PRECISION),
    val cameraVerticalMultiplier: Float = 1.0f,
    val zoneOffsets: Map<ControlZoneId, NormalizedOffset> = emptyMap(),
    val zoneScales: Map<ControlZoneId, Float> = emptyMap(),
    val customKeyMappings: Map<String, String> = defaultKeyMappings(),
) {
    companion object {
        val LEGACY_BUILTIN_IDS: Set<String> = setOf(
            "crossover-xinput",
            "outlast-2",
            "fps-competitive",
            "gta-openworld",
            "racing-pro",
            "layout-5",
            "layout-6",
        )

        fun defaultKeyMappings(): Map<String, String> = mapOf(
            "MOVE_UP" to "W",
            "MOVE_DOWN" to "S",
            "MOVE_LEFT" to "A",
            "MOVE_RIGHT" to "D",
            "A" to "SPACE",
            "B" to "LEFT_CTRL",
            "X" to "MOUSE_LEFT",
            "Y" to "R",
            "L1" to "LEFT_ALT",
            "R1" to "MOUSE_RIGHT",
            "L2" to "Q",
            "R2" to "E",
            "L3" to "LEFT_SHIFT",
            "R3" to "F",
            "DPAD_UP" to "SCROLL_UP",
            "DPAD_DOWN" to "SCROLL_DOWN",
            "DPAD_LEFT" to "V",
            "DPAD_RIGHT" to "H",
            "START" to "ESCAPE",
            "SELECT" to "TAB",
            "HOME" to "C",
        )

        fun builtInPresets(): List<ControllerProfile> = listOf(
            ControllerProfile(
                id = "recommended",
                name = "Recommended",
                gameTitle = "Touch camera + ergonomic thumb layout",
                preferXInput = true,
                alignment = ControllerAlignment.SYMMETRICAL_PS,
                rightLookMode = RightLookMode.TOUCH_SWIPE,
                leftStickConfig = JoystickConfig(deadZone = 0.10f, sensitivity = 1.00f, responseCurve = ResponseCurve.LINEAR),
                rightStickConfig = JoystickConfig(deadZone = 0.04f, sensitivity = 1.15f, responseCurve = ResponseCurve.LINEAR),
                zoneOffsets = mapOf(
                    ControlZoneId.LEFT_STICK to NormalizedOffset(dx = -0.1067f, dy = -0.0027f),
                    ControlZoneId.DPAD to NormalizedOffset(dx = -0.0894f, dy = 0.0258f),
                    ControlZoneId.L3 to NormalizedOffset(dx = -0.0850f, dy = -0.0678f),
                    ControlZoneId.R3 to NormalizedOffset(dx = 0.0234f, dy = 0.0168f),
                    ControlZoneId.BUTTON_Y to NormalizedOffset(dx = 0.0328f, dy = 0.0042f),
                    ControlZoneId.BUTTON_X to NormalizedOffset(dx = 0.0378f, dy = -0.0059f),
                    ControlZoneId.BUTTON_B to NormalizedOffset(dx = 0.0278f, dy = -0.0037f),
                    ControlZoneId.BUTTON_A to NormalizedOffset(dx = 0.0297f, dy = -0.0187f),
                    ControlZoneId.R1 to NormalizedOffset(dx = -0.0060f, dy = 0.0f),
                    ControlZoneId.BUTTON_SELECT to NormalizedOffset(dx = -0.0020f, dy = 0.0f),
                ),
                zoneScales = mapOf(
                    ControlZoneId.LEFT_STICK to 0.70f,
                    ControlZoneId.DPAD to 0.80f,
                    ControlZoneId.BUTTON_Y to 0.90f,
                    ControlZoneId.BUTTON_X to 0.90f,
                    ControlZoneId.BUTTON_B to 0.90f,
                    ControlZoneId.BUTTON_A to 0.90f,
                    ControlZoneId.BUTTON_SELECT to 0.60f,
                ),
            ),
            ControllerProfile(
                id = "layout-1",
                name = "Layout 1",
                gameTitle = "Both thumbsticks at bottom",
                preferXInput = true,
                alignment = ControllerAlignment.SYMMETRICAL_PS,
                rightLookMode = RightLookMode.JOYSTICK,
            ),
            ControllerProfile(
                id = "layout-2",
                name = "Layout 2",
                gameTitle = "Touch screen on right to move camera",
                preferXInput = true,
                alignment = ControllerAlignment.ASYMMETRICAL_XBOX,
                rightLookMode = RightLookMode.TOUCH_SWIPE,
                leftStickConfig = JoystickConfig(deadZone = 0.10f, sensitivity = 1.05f, responseCurve = ResponseCurve.LINEAR),
                rightStickConfig = JoystickConfig(deadZone = 0.04f, sensitivity = 1.15f, responseCurve = ResponseCurve.LINEAR),
            ),
            ControllerProfile(
                id = "layout-3",
                name = "Layout 3",
                gameTitle = "Left stick at top, right stick at bottom",
                preferXInput = true,
                alignment = ControllerAlignment.ASYMMETRICAL_XBOX,
                rightLookMode = RightLookMode.JOYSTICK,
                leftStickConfig = JoystickConfig(deadZone = 0.10f, sensitivity = 1.05f, responseCurve = ResponseCurve.LINEAR),
                rightStickConfig = JoystickConfig(deadZone = 0.08f, sensitivity = 1.15f, responseCurve = ResponseCurve.PRECISION),
            ),
            ControllerProfile(
                id = "layout-4",
                name = "Layout 4",
                gameTitle = "Bottom stick + touch screen camera",
                preferXInput = true,
                alignment = ControllerAlignment.SYMMETRICAL_PS,
                rightLookMode = RightLookMode.TOUCH_SWIPE,
                rightStickConfig = JoystickConfig(deadZone = 0.04f, sensitivity = 1.20f, responseCurve = ResponseCurve.LINEAR),
            ),
        )
    }
}

data class DiscoveredHost(
    val serverId: String,
    val hostName: String,
    val address: String,
    val controlPort: Int = 47991,
    val udpPort: Int = 47992,
    val requiresPin: Boolean = true,
    val lastSeenEpochMs: Long = System.currentTimeMillis(),
)

sealed interface ConnectionPhase {
    data object Disconnected : ConnectionPhase
    data class Connecting(val host: String, val attempt: Int = 1) : ConnectionPhase
    data class Connected(
        val serverName: String,
        val hostAddress: String,
        val sessionId: Int,
        val rttMs: Float = 0f,
        val activeInputMode: String = "XInput",
    ) : ConnectionPhase
    data class Reconnecting(val host: String, val attempt: Int, val reason: String) : ConnectionPhase
    data class AuthFailed(val message: String) : ConnectionPhase
}
