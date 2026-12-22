package com.nexora.controller.ui.controller

import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.controller.domain.model.ConnectionPhase
import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.RightLookMode
import com.nexora.controller.ui.theme.NexoraPalette
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun ControllerScreen(
    profile: ControllerProfile,
    connectionPhase: ConnectionPhase,
    isLayoutEditMode: Boolean,
    visualSnapshotProvider: () -> ControllerVisualSnapshot,
    onSnapshotChanged: (ControllerVisualSnapshot) -> Unit,
    onToggleLayoutEdit: () -> Unit,
    onResetLayoutOffsets: () -> Unit,
    onNudgeZone: (ControlZoneId, Float, Float) -> Unit,
    onScaleZone: (ControlZoneId, Float) -> Unit = { _, _ -> },
    onScaleAllControls: (Float) -> Unit = {},
    onChangeJoystickSensitivity: (Float) -> Unit = {},
    onChangeCameraSensitivity: (Float) -> Unit = {},
    onCommitZoneDrag: () -> Unit = {},
    onOpenCustomize: () -> Unit,
    onDisconnectOrHub: () -> Unit,
) {
    val engine = remember { MultiTouchControllerEngine() }
    var viewportWidth by remember { mutableFloatStateOf(0f) }
    var viewportHeight by remember { mutableFloatStateOf(0f) }
    var selectedEditZone by remember(profile.id) { mutableStateOf<ControlZoneId?>(null) }
    var isSensitivityBarOpen by remember { mutableStateOf(false) }

    val currentProfileState = rememberUpdatedState(profile)
    val onSnapshotState = rememberUpdatedState(onSnapshotChanged)
    val onNudgeState = rememberUpdatedState(onNudgeZone)
    val onScaleZoneState = rememberUpdatedState(onScaleZone)
    val onScaleAllState = rememberUpdatedState(onScaleAllControls)
    val onCommitDragState = rememberUpdatedState(onCommitZoneDrag)

    // Always keep hit-test zones synced immediately whenever buttons are dragged or resized (no reconnect needed!)
    SideEffect {
        if (viewportWidth > 0f && viewportHeight > 0f) {
            engine.updateViewport(viewportWidth, viewportHeight, profile)
        }
    }

    LaunchedEffect(isLayoutEditMode) {
        if (!isLayoutEditMode) {
            selectedEditZone = null
        }
    }

    // Smoothly stop camera pan when thumb pauses on screen in Touch-Swipe (PUBG) camera mode
    LaunchedEffect(isLayoutEditMode, profile.rightLookMode) {
        if (!isLayoutEditMode && profile.rightLookMode == RightLookMode.TOUCH_SWIPE) {
            while (true) {
                delay(16L)
                if (engine.hasActiveTouchLook()) {
                    val decayed = engine.tickTouchLookDecay(SystemClock.uptimeMillis())
                    if (decayed != null) {
                        onSnapshotState.value(decayed)
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onSnapshotState.value(engine.releaseAll())
        }
    }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.WHITE
        }
    }
    val subLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.argb(200, 180, 196, 224)
        }
    }
    val dpadPath = remember { Path() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoraPalette.ObsidianBg)
            .onSizeChanged { sz ->
                if (sz.width > 0 && sz.height > 0) {
                    viewportWidth = sz.width.toFloat()
                    viewportHeight = sz.height.toFloat()
                    engine.updateViewport(viewportWidth, viewportHeight, currentProfileState.value)
                }
            }
            .pointerInput(isLayoutEditMode, profile.id) {
                engine.updateViewport(size.width.toFloat(), size.height.toFloat(), currentProfileState.value)
                if (!isLayoutEditMode) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val batch = ArrayList<TouchPoint>(event.changes.size)
                            for (change in event.changes) {
                                val phase = when {
                                    change.pressed && !change.previousPressed -> TouchPhase.DOWN
                                    change.pressed && change.previousPressed -> TouchPhase.MOVE
                                    !change.pressed && change.previousPressed -> TouchPhase.UP
                                    else -> continue
                                }
                                batch.add(
                                    TouchPoint(
                                        pointerId = change.id.value,
                                        x = change.position.x,
                                        y = change.position.y,
                                        phase = phase,
                                        timestampMs = change.uptimeMillis,
                                    )
                                )
                                change.consume()
                            }
                            if (batch.isNotEmpty()) {
                                val snap = engine.onTouchEvents(batch)
                                onSnapshotState.value(snap)
                            }
                        }
                    }
                } else {
                    // Live Move & Pinch-to-Resize mode for every individual button & stick
                    engine.releaseAll()
                    awaitEachGesture {
                        val down = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.pressed }
                            ?: return@awaitEachGesture
                        val zones = ControllerLayoutMetrics.compute(
                            size.width.toFloat(),
                            size.height.toFloat(),
                            currentProfileState.value,
                        )
                        val tappedZone = findNearestEditableZone(down.position.x, down.position.y, zones)
                        if (tappedZone != null) {
                            selectedEditZone = tappedZone
                        }
                        val draggedZone = tappedZone ?: selectedEditZone ?: return@awaitEachGesture
                        var prevPos = down.position
                        var prevPinchSpan: Float? = null
                        down.consume()

                        try {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Main)
                                val pressedPointers = ev.changes.filter { it.pressed }
                                if (pressedPointers.isEmpty()) {
                                    ev.changes.forEach { it.consume() }
                                    break
                                }

                                if (pressedPointers.size >= 2) {
                                    // 2-finger pinch to resize the selected button smoothly!
                                    val p1 = pressedPointers[0].position
                                    val p2 = pressedPointers[1].position
                                    val span = hypot(p2.x - p1.x, p2.y - p1.y).coerceAtLeast(10f)
                                    val lastSpan = prevPinchSpan
                                    if (lastSpan != null && lastSpan > 10f) {
                                        val ratio = span / lastSpan
                                        val curScale = currentProfileState.value.zoneScales[draggedZone] ?: 1.0f
                                        onScaleZoneState.value(draggedZone, (curScale * ratio).coerceIn(0.50f, 2.00f))
                                    }
                                    prevPinchSpan = span
                                    pressedPointers.forEach { it.consume() }
                                } else {
                                    prevPinchSpan = null
                                    val ch = pressedPointers.firstOrNull { it.id == down.id } ?: break
                                    if (tappedZone != null) {
                                        val dx = (ch.position.x - prevPos.x) / size.width.coerceAtLeast(1)
                                        val dy = (ch.position.y - prevPos.y) / size.height.coerceAtLeast(1)
                                        prevPos = ch.position
                                        if (dx != 0f || dy != 0f) {
                                            onNudgeState.value(tappedZone, dx, dy)
                                        }
                                    }
                                    ch.consume()
                                }
                            }
                        } finally {
                            onCommitDragState.value()
                        }
                    }
                }
            }
            .drawWithCache {
                val zones = ControllerLayoutMetrics.compute(size.width, size.height, profile)
                val chassisBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFF141830), Color(0xFF090B16), Color(0xFF06070F)),
                    center = Offset(size.width * 0.5f, size.height * 0.35f),
                    radius = size.width * 0.72f,
                )
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)

                onDrawBehind {
                    drawRect(brush = chassisBrush)

                    val contourColor = NexoraPalette.BorderSubtle.copy(alpha = 0.28f)
                    drawArc(
                        color = contourColor,
                        startAngle = -55f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(-size.width * 0.08f, size.height * 0.14f),
                        size = Size(size.width * 0.42f, size.height * 0.88f),
                        style = Stroke(width = 2f),
                    )
                    drawArc(
                        color = contourColor,
                        startAngle = 125f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.66f, size.height * 0.14f),
                        size = Size(size.width * 0.42f, size.height * 0.88f),
                        style = Stroke(width = 2f),
                    )

                    val snap = visualSnapshotProvider()
                    val st = snap.state
                    val alpha = profile.controlOpacity.coerceIn(0.25f, 1.0f)

                    if (zones.isTouchLookMode) {
                        drawTouchLookPad(zones.touchLookRect, snap, alpha, subLabelPaint)
                    }

                    // 1. L2 / R2 Analog Triggers
                    drawAnalogTrigger(zones.l2Rect, "L2", st.leftTrigger, alpha, NexoraPalette.CyberCyan, labelPaint, subLabelPaint)
                    drawAnalogTrigger(zones.r2Rect, "R2", st.rightTrigger, alpha, NexoraPalette.CyberCyan, labelPaint, subLabelPaint)

                    // 2. L1 / R1 Shoulder Buttons
                    drawShoulderBumper(zones.l1Rect, "L1", st.isButtonPressed(ControllerButtons.L1_LB), alpha, labelPaint)
                    drawShoulderBumper(zones.r1Rect, "R1", st.isButtonPressed(ControllerButtons.R1_RB), alpha, labelPaint)

                    // 3. Left Stick & Right Stick
                    drawAnalogStick(
                        center = zones.leftStickCenter,
                        radius = zones.leftStickRadius,
                        knobDx = snap.leftKnobOffsetPxX,
                        knobDy = snap.leftKnobOffsetPxY,
                        deflection = hypot(st.leftStickX, st.leftStickY),
                        accent = NexoraPalette.CyberCyan,
                        label = "L",
                        alpha = alpha,
                        subLabelPaint = subLabelPaint,
                    )
                    if (!zones.isTouchLookMode) {
                        drawAnalogStick(
                            center = zones.rightStickCenter,
                            radius = zones.rightStickRadius,
                            knobDx = snap.rightKnobOffsetPxX,
                            knobDy = snap.rightKnobOffsetPxY,
                            deflection = hypot(st.rightStickX, st.rightStickY),
                            accent = NexoraPalette.VioletGlow,
                            label = "R",
                            alpha = alpha,
                            subLabelPaint = subLabelPaint,
                        )
                    }

                    // 4. 8-Way D-Pad
                    drawDPad(
                        center = zones.dpadCenter,
                        radius = zones.dpadRadius,
                        mask = st.buttonsMask,
                        alpha = alpha,
                        reusablePath = dpadPath,
                    )

                    // 5. ABXY Action Buttons
                    drawActionButton(zones.buttonA, "A", st.isButtonPressed(ControllerButtons.A), NexoraPalette.EmeraldReady, alpha, labelPaint)
                    drawActionButton(zones.buttonB, "B", st.isButtonPressed(ControllerButtons.B), NexoraPalette.CrimsonAlert, alpha, labelPaint)
                    drawActionButton(zones.buttonX, "X", st.isButtonPressed(ControllerButtons.X), NexoraPalette.CyberCyan, alpha, labelPaint)
                    drawActionButton(zones.buttonY, "Y", st.isButtonPressed(ControllerButtons.Y), NexoraPalette.SolarAmber, alpha, labelPaint)

                    // 6. L3 & R3 Buttons
                    drawActionButton(zones.buttonL3, "L3", st.isButtonPressed(ControllerButtons.L3), NexoraPalette.CyberCyan, alpha, subLabelPaint)
                    drawActionButton(zones.buttonR3, "R3", st.isButtonPressed(ControllerButtons.R3), NexoraPalette.VioletGlow, alpha, subLabelPaint)

                    // 7. Select / Home / Start
                    drawPillButton(zones.buttonSelect, "SELECT", st.isButtonPressed(ControllerButtons.SELECT_BACK), alpha, subLabelPaint)
                    drawPillButton(zones.buttonStart, "START", st.isButtonPressed(ControllerButtons.START), alpha, subLabelPaint)
                    drawHomeButton(zones.buttonHome, st.isButtonPressed(ControllerButtons.HOME_GUIDE), alpha)

                    if (isLayoutEditMode) {
                        drawEditBoundsOverlay(zones, selectedEditZone, dashEffect)
                    }
                }
            }
            .testTag("controller_surface"),
    ) {
        // Floating Top-Center HUD + Live Size Bar in Edit Mode
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        ) {
            Surface(
                color = NexoraPalette.CardSurface.copy(alpha = 0.90f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (isLayoutEditMode) NexoraPalette.CyberCyan else NexoraPalette.BorderSubtle),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    val (ledColor, statusText) = when (connectionPhase) {
                        is ConnectionPhase.Connected ->
                            NexoraPalette.EmeraldReady to "Connected • ${profile.name}"
                        is ConnectionPhase.Reconnecting ->
                            NexoraPalette.SolarAmber to "Reconnecting..."
                        else ->
                            NexoraPalette.TextMuted to "Preview • ${profile.name}"
                    }

                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (isLayoutEditMode) NexoraPalette.CyberCyan else ledColor))
                    Text(
                        text = if (isLayoutEditMode) "Tap or drag any control to move & resize" else statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLayoutEditMode) NexoraPalette.CyberCyan else NexoraPalette.TextPrimary,
                    )

                    if (isLayoutEditMode) {
                        Surface(
                            color = NexoraPalette.EmeraldReady.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, NexoraPalette.EmeraldReady),
                            modifier = Modifier.clickable(onClick = onToggleLayoutEdit),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Done", tint = NexoraPalette.EmeraldReady, modifier = Modifier.size(14.dp))
                                Text("Done", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        HudIconAction(
                            icon = Icons.Default.RestartAlt,
                            tint = NexoraPalette.SolarAmber,
                            contentDesc = "Reset Layout & Sizes",
                            onClick = {
                                selectedEditZone = null
                                onResetLayoutOffsets()
                            },
                        )
                    } else {
                        HudIconAction(
                            icon = Icons.Default.Speed,
                            tint = if (isSensitivityBarOpen) NexoraPalette.EmeraldReady else NexoraPalette.CyberCyan,
                            contentDesc = "Sensitivity",
                            onClick = { isSensitivityBarOpen = !isSensitivityBarOpen },
                        )

                        HudIconAction(
                            icon = Icons.Default.OpenWith,
                            tint = NexoraPalette.TextSecondary,
                            contentDesc = "Move & Resize Controls",
                            onClick = {
                                isSensitivityBarOpen = false
                                onToggleLayoutEdit()
                            },
                        )
                    }

                    HudIconAction(
                        icon = Icons.Default.Tune,
                        tint = NexoraPalette.VioletGlow,
                        contentDesc = "Controller Settings",
                        onClick = onOpenCustomize,
                    )

                    HudIconAction(
                        icon = Icons.Default.PowerSettingsNew,
                        tint = NexoraPalette.CrimsonAlert,
                        contentDesc = "Disconnect or Exit",
                        onClick = onDisconnectOrHub,
                    )
                }
            }

            // Live On-Screen Sensitivity Bar (adjust Joystick & Camera Sensitivity while playing!)
            if (isSensitivityBarOpen && !isLayoutEditMode) {
                val joySens = profile.leftStickConfig.sensitivity.coerceIn(0.10f, 3.00f)
                val camSens = profile.rightStickConfig.sensitivity.coerceIn(0.10f, 4.00f)

                Surface(
                    color = NexoraPalette.CardSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NexoraPalette.CyberCyan.copy(alpha = 0.70f)),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Joystick: ${(joySens * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.width(96.dp),
                            )
                            HudIconAction(
                                icon = Icons.Default.Remove,
                                tint = NexoraPalette.CyberCyan,
                                contentDesc = "Lower Joystick Sensitivity",
                                onClick = {
                                    onChangeJoystickSensitivity((joySens - 0.10f).coerceIn(0.10f, 3.00f))
                                    onCommitZoneDrag()
                                },
                            )
                            Slider(
                                value = joySens,
                                onValueChange = onChangeJoystickSensitivity,
                                onValueChangeFinished = onCommitZoneDrag,
                                valueRange = 0.10f..3.00f,
                                colors = SliderDefaults.colors(
                                    thumbColor = NexoraPalette.CyberCyan,
                                    activeTrackColor = NexoraPalette.CyberCyan,
                                ),
                                modifier = Modifier.width(150.dp).height(24.dp),
                            )
                            HudIconAction(
                                icon = Icons.Default.Add,
                                tint = NexoraPalette.CyberCyan,
                                contentDesc = "Raise Joystick Sensitivity",
                                onClick = {
                                    onChangeJoystickSensitivity((joySens + 0.10f).coerceIn(0.10f, 3.00f))
                                    onCommitZoneDrag()
                                },
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Camera: ${(camSens * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.width(96.dp),
                            )
                            HudIconAction(
                                icon = Icons.Default.Remove,
                                tint = NexoraPalette.VioletGlow,
                                contentDesc = "Lower Camera Sensitivity",
                                onClick = {
                                    onChangeCameraSensitivity((camSens - 0.10f).coerceIn(0.10f, 4.00f))
                                    onCommitZoneDrag()
                                },
                            )
                            Slider(
                                value = camSens,
                                onValueChange = onChangeCameraSensitivity,
                                onValueChangeFinished = onCommitZoneDrag,
                                valueRange = 0.10f..4.00f,
                                colors = SliderDefaults.colors(
                                    thumbColor = NexoraPalette.EmeraldReady,
                                    activeTrackColor = NexoraPalette.VioletGlow,
                                ),
                                modifier = Modifier.width(150.dp).height(24.dp),
                            )
                            HudIconAction(
                                icon = Icons.Default.Add,
                                tint = NexoraPalette.VioletGlow,
                                contentDesc = "Raise Camera Sensitivity",
                                onClick = {
                                    onChangeCameraSensitivity((camSens + 0.10f).coerceIn(0.10f, 4.00f))
                                    onCommitZoneDrag()
                                },
                            )
                        }
                    }
                }
            }

            // Live On-Screen Size Bar when Move & Resize Mode is active!
            if (isLayoutEditMode) {
                val targetZone = selectedEditZone
                val currentScale = if (targetZone != null) {
                    (profile.zoneScales[targetZone] ?: 1.0f).coerceIn(0.50f, 2.00f)
                } else {
                    profile.buttonScale.coerceIn(0.50f, 1.80f)
                }
                val minRange = 0.50f
                val maxRange = if (targetZone != null) 2.00f else 1.80f
                val titleLabel = targetZone?.friendlyName() ?: "All Controls"

                Surface(
                    color = NexoraPalette.CardSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, NexoraPalette.EmeraldReady.copy(alpha = 0.65f)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "$titleLabel Size: ${(currentScale * 100).toInt()}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )

                        HudIconAction(
                            icon = Icons.Default.Remove,
                            tint = NexoraPalette.CyberCyan,
                            contentDesc = "Smaller",
                            onClick = {
                                val next = (currentScale - 0.10f).coerceIn(minRange, maxRange)
                                if (targetZone != null) onScaleZone(targetZone, next) else onScaleAllControls(next)
                                onCommitZoneDrag()
                            },
                        )

                        Slider(
                            value = currentScale,
                            onValueChange = { v ->
                                if (targetZone != null) onScaleZone(targetZone, v) else onScaleAllControls(v)
                            },
                            onValueChangeFinished = onCommitZoneDrag,
                            valueRange = minRange..maxRange,
                            colors = SliderDefaults.colors(
                                thumbColor = NexoraPalette.EmeraldReady,
                                activeTrackColor = NexoraPalette.CyberCyan,
                            ),
                            modifier = Modifier
                                .width(150.dp)
                                .height(26.dp),
                        )

                        HudIconAction(
                            icon = Icons.Default.Add,
                            tint = NexoraPalette.CyberCyan,
                            contentDesc = "Bigger",
                            onClick = {
                                val next = (currentScale + 0.10f).coerceIn(minRange, maxRange)
                                if (targetZone != null) onScaleZone(targetZone, next) else onScaleAllControls(next)
                                onCommitZoneDrag()
                            },
                        )

                        if (targetZone != null) {
                            Surface(
                                color = NexoraPalette.CardElevated,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
                                modifier = Modifier.clickable { selectedEditZone = null },
                            ) {
                                Text(
                                    text = "All",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexoraPalette.CyberCyan,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    contentDesc: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(NexoraPalette.CardElevated)
            .border(1.dp, tint.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(14.dp))
    }
}

private fun DrawScope.drawTouchLookPad(
    rect: RectZone,
    snap: ControllerVisualSnapshot,
    alpha: Float,
    subPaint: Paint,
) {
    val cr = CornerRadius(28f, 28f)
    drawRoundRect(
        color = NexoraPalette.VioletGlow.copy(alpha = 0.04f * alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
    )
    drawRoundRect(
        color = NexoraPalette.VioletGlow.copy(alpha = (if (snap.touchLookActive) 0.42f else 0.16f) * alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
        style = Stroke(width = if (snap.touchLookActive) 2.6f else 1.5f),
    )

    subPaint.textSize = (rect.height * 0.036f).coerceIn(18f, 26f)
    subPaint.alpha = (alpha * 115).toInt()
    drawContext.canvas.nativeCanvas.drawText(
        "Touch & Drag to Move Camera",
        rect.left + rect.width * 0.42f,
        rect.bottom - 28f,
        subPaint,
    )

    if (snap.touchLookActive) {
        val origin = Offset(snap.touchLookOriginX, snap.touchLookOriginY)
        val curr = Offset(snap.touchLookCurrentX, snap.touchLookCurrentY)
        drawCircle(
            color = NexoraPalette.VioletGlow.copy(alpha = 0.22f * alpha),
            radius = 24f,
            center = origin,
            style = Stroke(width = 2f),
        )
        drawLine(
            color = NexoraPalette.CyberCyan.copy(alpha = 0.45f * alpha),
            start = origin,
            end = curr,
            strokeWidth = 3f,
        )
        drawCircle(
            color = NexoraPalette.CyberCyan.copy(alpha = 0.35f * alpha),
            radius = 34f,
            center = curr,
        )
        drawCircle(
            color = NexoraPalette.CyberCyan.copy(alpha = 0.90f * alpha),
            radius = 14f,
            center = curr,
        )
    }
}

private fun DrawScope.drawAnalogTrigger(
    rect: RectZone,
    label: String,
    pull: Float,
    alpha: Float,
    accent: Color,
    labelPaint: Paint,
    subPaint: Paint,
) {
    val cr = CornerRadius(22f, 22f)
    drawRoundRect(
        color = NexoraPalette.CardSurface.copy(alpha = 0.88f * alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
    )
    if (pull > 0.01f) {
        val fillH = rect.height * pull.coerceIn(0f, 1f)
        drawRoundRect(
            color = accent.copy(alpha = (0.28f + pull * 0.45f) * alpha),
            topLeft = Offset(rect.left, rect.bottom - fillH),
            size = Size(rect.width, fillH),
            cornerRadius = cr,
        )
    }
    drawRoundRect(
        color = if (pull > 0.05f) accent.copy(alpha = alpha) else NexoraPalette.BorderSubtle.copy(alpha = alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
        style = Stroke(width = if (pull > 0.05f) 3.5f else 2f),
    )

    labelPaint.textSize = (rect.height * 0.24f).coerceIn(18f, 42f)
    labelPaint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText(label, rect.centerX, rect.centerY + labelPaint.textSize * 0.12f, labelPaint)

    if (pull > 0.02f) {
        subPaint.textSize = (rect.height * 0.18f).coerceIn(14f, 26f)
        subPaint.alpha = (alpha * 235).toInt()
        drawContext.canvas.nativeCanvas.drawText("${(pull * 100).toInt()}%", rect.centerX, rect.bottom - 12f, subPaint)
    }
}

private fun DrawScope.drawShoulderBumper(
    rect: RectZone,
    label: String,
    pressed: Boolean,
    alpha: Float,
    labelPaint: Paint,
) {
    val cr = CornerRadius(18f, 18f)
    drawRoundRect(
        color = if (pressed) NexoraPalette.ElectricViolet.copy(alpha = 0.65f * alpha) else NexoraPalette.CardSurface.copy(alpha = 0.88f * alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
    )
    drawRoundRect(
        color = if (pressed) NexoraPalette.VioletGlow.copy(alpha = alpha) else NexoraPalette.BorderSubtle.copy(alpha = alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
        style = Stroke(width = if (pressed) 3.5f else 2f),
    )
    labelPaint.textSize = (rect.height * 0.34f).coerceIn(18f, 40f)
    labelPaint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText(label, rect.centerX, rect.centerY + labelPaint.textSize * 0.34f, labelPaint)
}

private fun DrawScope.drawAnalogStick(
    center: Vec2,
    radius: Float,
    knobDx: Float,
    knobDy: Float,
    deflection: Float,
    accent: Color,
    label: String,
    alpha: Float,
    subLabelPaint: Paint,
) {
    val baseOffset = Offset(center.x, center.y)
    drawCircle(
        color = Color(0xFF0A0C18).copy(alpha = 0.90f * alpha),
        radius = radius,
        center = baseOffset,
    )
    drawCircle(
        color = accent.copy(alpha = (0.24f + deflection * 0.55f) * alpha),
        radius = radius,
        center = baseOffset,
        style = Stroke(width = if (deflection > 0.05f) 4f else 2.2f),
    )
    drawCircle(
        color = NexoraPalette.BorderSubtle.copy(alpha = 0.45f * alpha),
        radius = radius * 0.62f,
        center = baseOffset,
        style = Stroke(width = 1.4f),
    )

    val knobCenter = Offset(center.x + knobDx, center.y + knobDy)
    if (deflection > 0.02f) {
        drawLine(
            color = accent.copy(alpha = 0.45f * alpha),
            start = baseOffset,
            end = knobCenter,
            strokeWidth = 3f,
        )
    }

    val capRadius = radius * 0.46f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF283056).copy(alpha = alpha), Color(0xFF14182E).copy(alpha = alpha)),
            center = knobCenter,
            radius = capRadius,
        ),
        radius = capRadius,
        center = knobCenter,
    )
    drawCircle(
        color = accent.copy(alpha = (0.55f + deflection * 0.45f) * alpha),
        radius = capRadius,
        center = knobCenter,
        style = Stroke(width = 2.8f),
    )
    drawCircle(
        color = NexoraPalette.BorderSubtle.copy(alpha = 0.65f * alpha),
        radius = capRadius * 0.66f,
        center = knobCenter,
        style = Stroke(width = 1.5f),
    )

    subLabelPaint.textSize = (capRadius * 0.38f).coerceIn(14f, 34f)
    subLabelPaint.alpha = (alpha * 210).toInt()
    drawContext.canvas.nativeCanvas.drawText(label, knobCenter.x, knobCenter.y + subLabelPaint.textSize * 0.35f, subLabelPaint)
}

private fun DrawScope.drawDPad(
    center: Vec2,
    radius: Float,
    mask: Int,
    alpha: Float,
    reusablePath: Path,
) {
    val armHalf = radius * 0.33f
    drawCircle(
        color = Color(0xFF0B0D1B).copy(alpha = 0.88f * alpha),
        radius = radius * 1.06f,
        center = Offset(center.x, center.y),
    )
    drawCircle(
        color = NexoraPalette.BorderSubtle.copy(alpha = 0.65f * alpha),
        radius = radius * 1.06f,
        center = Offset(center.x, center.y),
        style = Stroke(width = 2f),
    )

    reusablePath.rewind()
    reusablePath.moveTo(center.x - armHalf, center.y - radius)
    reusablePath.lineTo(center.x + armHalf, center.y - radius)
    reusablePath.lineTo(center.x + armHalf, center.y - armHalf)
    reusablePath.lineTo(center.x + radius, center.y - armHalf)
    reusablePath.lineTo(center.x + radius, center.y + armHalf)
    reusablePath.lineTo(center.x + armHalf, center.y + armHalf)
    reusablePath.lineTo(center.x + armHalf, center.y + radius)
    reusablePath.lineTo(center.x - armHalf, center.y + radius)
    reusablePath.lineTo(center.x - armHalf, center.y + armHalf)
    reusablePath.lineTo(center.x - radius, center.y + armHalf)
    reusablePath.lineTo(center.x - radius, center.y - armHalf)
    reusablePath.lineTo(center.x - armHalf, center.y - armHalf)
    reusablePath.close()

    drawPath(reusablePath, color = NexoraPalette.CardElevated.copy(alpha = 0.92f * alpha))
    drawPath(reusablePath, color = NexoraPalette.BorderSubtle.copy(alpha = alpha), style = Stroke(width = 2.4f))

    val activeCol = NexoraPalette.CyberCyan.copy(alpha = 0.65f * alpha)
    if ((mask and ControllerButtons.DPAD_UP) != 0) {
        drawRoundRect(activeCol, Offset(center.x - armHalf + 4f, center.y - radius + 4f), Size(armHalf * 2 - 8f, radius - armHalf), CornerRadius(8f, 8f))
    }
    if ((mask and ControllerButtons.DPAD_DOWN) != 0) {
        drawRoundRect(activeCol, Offset(center.x - armHalf + 4f, center.y + armHalf - 4f), Size(armHalf * 2 - 8f, radius - armHalf), CornerRadius(8f, 8f))
    }
    if ((mask and ControllerButtons.DPAD_LEFT) != 0) {
        drawRoundRect(activeCol, Offset(center.x - radius + 4f, center.y - armHalf + 4f), Size(radius - armHalf, armHalf * 2 - 8f), CornerRadius(8f, 8f))
    }
    if ((mask and ControllerButtons.DPAD_RIGHT) != 0) {
        drawRoundRect(activeCol, Offset(center.x + armHalf - 4f, center.y - armHalf + 4f), Size(radius - armHalf, armHalf * 2 - 8f), CornerRadius(8f, 8f))
    }
}

private fun DrawScope.drawActionButton(
    zone: CircleZone,
    label: String,
    pressed: Boolean,
    accent: Color,
    alpha: Float,
    paint: Paint,
) {
    val c = Offset(zone.center.x, zone.center.y)
    if (pressed) {
        drawCircle(
            color = accent.copy(alpha = 0.32f * alpha),
            radius = zone.radius * 1.24f,
            center = c,
        )
    }
    drawCircle(
        color = if (pressed) accent.copy(alpha = 0.45f * alpha) else NexoraPalette.CardElevated.copy(alpha = 0.92f * alpha),
        radius = zone.radius,
        center = c,
    )
    drawCircle(
        color = accent.copy(alpha = if (pressed) alpha else 0.72f * alpha),
        radius = zone.radius,
        center = c,
        style = Stroke(width = if (pressed) 4.2f else 2.6f),
    )

    paint.textSize = (zone.radius * 0.78f).coerceIn(16f, 56f)
    paint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText(label, c.x, c.y + paint.textSize * 0.35f, paint)
}

private fun DrawScope.drawPillButton(
    rect: RectZone,
    label: String,
    pressed: Boolean,
    alpha: Float,
    paint: Paint,
) {
    val cr = CornerRadius(rect.height * 0.5f, rect.height * 0.5f)
    drawRoundRect(
        color = if (pressed) NexoraPalette.ElectricViolet.copy(alpha = 0.55f * alpha) else NexoraPalette.CardSurface.copy(alpha = 0.90f * alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
    )
    drawRoundRect(
        color = if (pressed) NexoraPalette.CyberCyan.copy(alpha = alpha) else NexoraPalette.BorderSubtle.copy(alpha = alpha),
        topLeft = Offset(rect.left, rect.top),
        size = Size(rect.width, rect.height),
        cornerRadius = cr,
        style = Stroke(width = 2f),
    )
    paint.textSize = (rect.height * 0.36f).coerceIn(13f, 30f)
    paint.alpha = (alpha * 235).toInt()
    drawContext.canvas.nativeCanvas.drawText(label, rect.centerX, rect.centerY + paint.textSize * 0.35f, paint)
}

private fun DrawScope.drawHomeButton(zone: CircleZone, pressed: Boolean, alpha: Float) {
    val c = Offset(zone.center.x, zone.center.y)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                NexoraPalette.ElectricViolet.copy(alpha = (if (pressed) 0.85f else 0.38f) * alpha),
                NexoraPalette.CardSurface.copy(alpha = 0.95f * alpha),
            ),
            center = c,
            radius = zone.radius,
        ),
        radius = zone.radius,
        center = c,
    )
    drawCircle(
        color = if (pressed) NexoraPalette.CyberCyan.copy(alpha = alpha) else NexoraPalette.VioletGlow.copy(alpha = 0.8f * alpha),
        radius = zone.radius,
        center = c,
        style = Stroke(width = if (pressed) 3.8f else 2.4f),
    )
    val d = zone.radius * 0.42f
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x, c.y - d), Offset(c.x + d, c.y), 2.5f)
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x + d, c.y), Offset(c.x, c.y + d), 2.5f)
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x, c.y + d), Offset(c.x - d, c.y), 2.5f)
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x - d, c.y), Offset(c.x, c.y - d), 2.5f)
}

private fun DrawScope.drawEditBoundsOverlay(
    zones: ControllerLayoutZones,
    activeZone: ControlZoneId?,
    dash: PathEffect,
) {
    val normalStroke = Stroke(width = 2.4f, pathEffect = dash)
    val activeStroke = Stroke(width = 4.4f)
    val normalCol = NexoraPalette.CyberCyan.copy(alpha = 0.72f)
    val activeCol = NexoraPalette.EmeraldReady

    fun drawZoneCircle(id: ControlZoneId, center: Vec2, radius: Float) {
        val isSel = activeZone == id
        drawCircle(
            color = if (isSel) activeCol else normalCol,
            radius = radius,
            center = Offset(center.x, center.y),
            style = if (isSel) activeStroke else normalStroke,
        )
    }

    fun drawZoneRect(id: ControlZoneId, rect: RectZone) {
        val isSel = activeZone == id
        drawRoundRect(
            color = if (isSel) activeCol else normalCol,
            topLeft = Offset(rect.left - 5f, rect.top - 5f),
            size = Size(rect.width + 10f, rect.height + 10f),
            cornerRadius = CornerRadius(18f, 18f),
            style = if (isSel) activeStroke else normalStroke,
        )
    }

    drawZoneRect(ControlZoneId.L2, zones.l2Rect)
    drawZoneRect(ControlZoneId.R2, zones.r2Rect)
    drawZoneRect(ControlZoneId.L1, zones.l1Rect)
    drawZoneRect(ControlZoneId.R1, zones.r1Rect)
    drawZoneRect(ControlZoneId.BUTTON_SELECT, zones.buttonSelect)
    drawZoneRect(ControlZoneId.BUTTON_START, zones.buttonStart)
    drawZoneCircle(ControlZoneId.BUTTON_HOME, zones.buttonHome.center, zones.buttonHome.radius * 1.2f)

    drawZoneCircle(ControlZoneId.BUTTON_A, zones.buttonA.center, zones.buttonA.radius * 1.18f)
    drawZoneCircle(ControlZoneId.BUTTON_B, zones.buttonB.center, zones.buttonB.radius * 1.18f)
    drawZoneCircle(ControlZoneId.BUTTON_X, zones.buttonX.center, zones.buttonX.radius * 1.18f)
    drawZoneCircle(ControlZoneId.BUTTON_Y, zones.buttonY.center, zones.buttonY.radius * 1.18f)

    drawZoneCircle(ControlZoneId.L3, zones.buttonL3.center, zones.buttonL3.radius * 1.25f)
    drawZoneCircle(ControlZoneId.R3, zones.buttonR3.center, zones.buttonR3.radius * 1.25f)
    drawZoneCircle(ControlZoneId.DPAD, zones.dpadCenter, zones.dpadRadius * 1.15f)
    drawZoneCircle(ControlZoneId.LEFT_STICK, zones.leftStickCenter, zones.leftStickRadius * 1.1f)
    if (!zones.isTouchLookMode) {
        drawZoneCircle(ControlZoneId.RIGHT_STICK, zones.rightStickCenter, zones.rightStickRadius * 1.1f)
    }
}

internal fun findNearestEditableZone(x: Float, y: Float, z: ControllerLayoutZones): ControlZoneId? {
    data class Candidate(val id: ControlZoneId, val cx: Float, val cy: Float, val hitRadius: Float)

    val candidates = buildList {
        add(Candidate(ControlZoneId.BUTTON_A, z.buttonA.center.x, z.buttonA.center.y, z.buttonA.radius * 1.35f))
        add(Candidate(ControlZoneId.BUTTON_B, z.buttonB.center.x, z.buttonB.center.y, z.buttonB.radius * 1.35f))
        add(Candidate(ControlZoneId.BUTTON_X, z.buttonX.center.x, z.buttonX.center.y, z.buttonX.radius * 1.35f))
        add(Candidate(ControlZoneId.BUTTON_Y, z.buttonY.center.x, z.buttonY.center.y, z.buttonY.radius * 1.35f))
        add(Candidate(ControlZoneId.L3, z.buttonL3.center.x, z.buttonL3.center.y, z.buttonL3.radius * 1.55f))
        add(Candidate(ControlZoneId.R3, z.buttonR3.center.x, z.buttonR3.center.y, z.buttonR3.radius * 1.55f))
        add(Candidate(ControlZoneId.BUTTON_HOME, z.buttonHome.center.x, z.buttonHome.center.y, z.buttonHome.radius * 1.5f))
        add(Candidate(ControlZoneId.BUTTON_SELECT, z.buttonSelect.centerX, z.buttonSelect.centerY, maxOf(z.buttonSelect.width, z.buttonSelect.height) * 0.72f))
        add(Candidate(ControlZoneId.BUTTON_START, z.buttonStart.centerX, z.buttonStart.centerY, maxOf(z.buttonStart.width, z.buttonStart.height) * 0.72f))
        add(Candidate(ControlZoneId.L1, z.l1Rect.centerX, z.l1Rect.centerY, maxOf(z.l1Rect.width, z.l1Rect.height) * 0.68f))
        add(Candidate(ControlZoneId.R1, z.r1Rect.centerX, z.r1Rect.centerY, maxOf(z.r1Rect.width, z.r1Rect.height) * 0.68f))
        add(Candidate(ControlZoneId.L2, z.l2Rect.centerX, z.l2Rect.centerY, maxOf(z.l2Rect.width, z.l2Rect.height) * 0.68f))
        add(Candidate(ControlZoneId.R2, z.r2Rect.centerX, z.r2Rect.centerY, maxOf(z.r2Rect.width, z.r2Rect.height) * 0.68f))
        add(Candidate(ControlZoneId.DPAD, z.dpadCenter.x, z.dpadCenter.y, z.dpadRadius * 1.28f))
        add(Candidate(ControlZoneId.LEFT_STICK, z.leftStickCenter.x, z.leftStickCenter.y, z.leftStickRadius * 1.25f))
        if (!z.isTouchLookMode) {
            add(Candidate(ControlZoneId.RIGHT_STICK, z.rightStickCenter.x, z.rightStickCenter.y, z.rightStickRadius * 1.25f))
        }
    }

    var bestId: ControlZoneId? = null
    var bestNormalizedDist = Float.MAX_VALUE
    for (c in candidates) {
        val dist = hypot(x - c.cx, y - c.cy)
        if (dist <= c.hitRadius) {
            val norm = dist / c.hitRadius.coerceAtLeast(1f)
            if (norm < bestNormalizedDist) {
                bestNormalizedDist = norm
                bestId = c.id
            }
        }
    }
    return bestId
}
