package com.nexora.controller.ui.controller

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.unit.dp
import com.nexora.controller.domain.model.ConnectionPhase
import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerButtons
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.ui.theme.NexoraPalette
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
    onOpenCustomize: () -> Unit,
    onDisconnectOrHub: () -> Unit,
) {
    val engine = remember { MultiTouchControllerEngine() }
    val currentProfileState = rememberUpdatedState(profile)
    val editModeState = rememberUpdatedState(isLayoutEditMode)
    val onSnapshotState = rememberUpdatedState(onSnapshotChanged)
    val onNudgeState = rememberUpdatedState(onNudgeZone)

    // Guarantee all held inputs release immediately if screen disposes or rotates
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
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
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
                    engine.updateViewport(sz.width.toFloat(), sz.height.toFloat(), currentProfileState.value)
                }
            }
            .pointerInput(profile.id, profile.alignment, profile.buttonScale, profile.joystickScale, profile.handedness, profile.zoneOffsets) {
                engine.updateViewport(size.width.toFloat(), size.height.toFloat(), currentProfileState.value)
                if (!editModeState.value) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (editModeState.value) continue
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
                    // Drag-to-reposition layout customization mode
                    awaitEachGesture {
                        val down = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.pressed } ?: return@awaitEachGesture
                        val zones = ControllerLayoutMetrics.compute(size.width.toFloat(), size.height.toFloat(), currentProfileState.value)
                        val draggedZone = findNearestEditableZone(down.position.x, down.position.y, zones) ?: return@awaitEachGesture
                        var prevPos = down.position
                        down.consume()

                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Main)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val dx = (ch.position.x - prevPos.x) / size.width.coerceAtLeast(1)
                            val dy = (ch.position.y - prevPos.y) / size.height.coerceAtLeast(1)
                            prevPos = ch.position
                            ch.consume()
                            onNudgeState.value(draggedZone, dx, dy)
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

                    // Subtle carbon ergonomic grip contour lines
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

                    // Phase-deferred read: 120Hz joystick motion only triggers Draw, NEVER Composition!
                    val snap = visualSnapshotProvider()
                    val st = snap.state
                    val alpha = profile.controlOpacity.coerceIn(0.25f, 1.0f)

                    // 1. L2 / R2 Analog Triggers with live analog fill bar
                    drawAnalogTrigger(zones.l2Rect, "L2 / LT", st.leftTrigger, alpha, NexoraPalette.CyberCyan, labelPaint, subLabelPaint)
                    drawAnalogTrigger(zones.r2Rect, "R2 / RT", st.rightTrigger, alpha, NexoraPalette.CyberCyan, labelPaint, subLabelPaint)

                    // 2. L1 / R1 Tactile Shoulder Bumpers
                    drawShoulderBumper(zones.l1Rect, "L1 / LB", st.isButtonPressed(ControllerButtons.L1_LB), alpha, labelPaint)
                    drawShoulderBumper(zones.r1Rect, "R1 / RB", st.isButtonPressed(ControllerButtons.R1_RB), alpha, labelPaint)

                    // 3. Left & Right 360-Degree Analog Joysticks
                    drawAnalogStick(
                        center = zones.leftStickCenter,
                        radius = zones.stickRadius,
                        knobDx = snap.leftKnobOffsetPxX,
                        knobDy = snap.leftKnobOffsetPxY,
                        deflection = hypot(st.leftStickX, st.leftStickY),
                        accent = NexoraPalette.CyberCyan,
                        label = "LS",
                        alpha = alpha,
                        subLabelPaint = subLabelPaint,
                    )
                    drawAnalogStick(
                        center = zones.rightStickCenter,
                        radius = zones.stickRadius,
                        knobDx = snap.rightKnobOffsetPxX,
                        knobDy = snap.rightKnobOffsetPxY,
                        deflection = hypot(st.rightStickX, st.rightStickY),
                        accent = NexoraPalette.VioletGlow,
                        label = "RS",
                        alpha = alpha,
                        subLabelPaint = subLabelPaint,
                    )

                    // 4. Sculpted 8-Way D-Pad
                    drawDPad(
                        center = zones.dpadCenter,
                        radius = zones.dpadRadius,
                        mask = st.buttonsMask,
                        alpha = alpha,
                        reusablePath = dpadPath,
                    )

                    // 5. Console ABXY Action Cluster
                    drawActionButton(zones.buttonA, "A", st.isButtonPressed(ControllerButtons.A), NexoraPalette.EmeraldReady, alpha, labelPaint)
                    drawActionButton(zones.buttonB, "B", st.isButtonPressed(ControllerButtons.B), NexoraPalette.CrimsonAlert, alpha, labelPaint)
                    drawActionButton(zones.buttonX, "X", st.isButtonPressed(ControllerButtons.X), NexoraPalette.CyberCyan, alpha, labelPaint)
                    drawActionButton(zones.buttonY, "Y", st.isButtonPressed(ControllerButtons.Y), NexoraPalette.SolarAmber, alpha, labelPaint)

                    // 6. Dedicated L3 & R3 Stick-Click Buttons
                    drawActionButton(zones.buttonL3, "L3", st.isButtonPressed(ControllerButtons.L3), NexoraPalette.CyberCyan, alpha, subLabelPaint)
                    drawActionButton(zones.buttonR3, "R3", st.isButtonPressed(ControllerButtons.R3), NexoraPalette.VioletGlow, alpha, subLabelPaint)

                    // 7. Center Select / Illuminated NEXORA Home / Start Cluster
                    drawPillButton(zones.buttonSelect, "SELECT", st.isButtonPressed(ControllerButtons.SELECT_BACK), alpha, subLabelPaint)
                    drawPillButton(zones.buttonStart, "START", st.isButtonPressed(ControllerButtons.START), alpha, subLabelPaint)
                    drawHomeButton(zones.buttonHome, st.isButtonPressed(ControllerButtons.HOME_GUIDE), alpha)

                    if (isLayoutEditMode) {
                        drawEditBoundsOverlay(zones, dashEffect)
                    }
                }
            }
            .testTag("controller_surface"),
    ) {
        // Minimal Floating Top-Center HUD Bar (keeps thumb zones 100% unobstructed)
        Surface(
            color = NexoraPalette.CardSurface.copy(alpha = 0.86f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                val (ledColor, statusText) = when (connectionPhase) {
                    is ConnectionPhase.Connected ->
                        NexoraPalette.EmeraldReady to "${connectionPhase.activeInputMode.uppercase()} • ${"%.1f".format(connectionPhase.rttMs)} ms"
                    is ConnectionPhase.Reconnecting ->
                        NexoraPalette.SolarAmber to "RECONNECTING (${connectionPhase.attempt})"
                    else ->
                        NexoraPalette.TextMuted to "LOCAL PREVIEW • ${profile.name.uppercase()}"
                }

                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ledColor))
                Text(
                    text = if (isLayoutEditMode) "DRAG ANY CONTROL TO REPOSITION" else statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isLayoutEditMode) NexoraPalette.CyberCyan else NexoraPalette.TextPrimary,
                )

                HudIconAction(
                    icon = Icons.Default.OpenWith,
                    tint = if (isLayoutEditMode) NexoraPalette.CyberCyan else NexoraPalette.TextSecondary,
                    contentDesc = "Edit Layout Positions",
                    onClick = onToggleLayoutEdit,
                )

                if (isLayoutEditMode) {
                    HudIconAction(
                        icon = Icons.Default.RestartAlt,
                        tint = NexoraPalette.SolarAmber,
                        contentDesc = "Reset Layout",
                        onClick = onResetLayoutOffsets,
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
            .size(28.dp)
            .clip(CircleShape)
            .background(NexoraPalette.CardElevated)
            .border(1.dp, tint.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(15.dp))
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

    labelPaint.textSize = (rect.height * 0.24f).coerceIn(22f, 34f)
    labelPaint.alpha = (alpha * 255).toInt()
    drawContext.canvas.nativeCanvas.drawText(label, rect.centerX, rect.centerY + labelPaint.textSize * 0.12f, labelPaint)

    if (pull > 0.02f) {
        subPaint.textSize = (rect.height * 0.18f).coerceIn(16f, 24f)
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
    labelPaint.textSize = (rect.height * 0.34f).coerceIn(22f, 32f)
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
    // Outer housing well
    drawCircle(
        color = Color(0xFF0A0C18).copy(alpha = 0.90f * alpha),
        radius = radius,
        center = baseOffset,
    )
    // Precision calibration ticks ring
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

    // Concave anodized thumbstick cap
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

    subLabelPaint.textSize = (capRadius * 0.38f).coerceIn(18f, 28f)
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
    // Outer Dish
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

    // Cross body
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

    // Directional active highlights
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

    paint.textSize = (zone.radius * 0.78f).coerceIn(20f, 44f)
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
    paint.textSize = (rect.height * 0.36f).coerceIn(15f, 24f)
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
    // Geometric diamond nexus emblem inside Home button
    val d = zone.radius * 0.42f
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x, c.y - d), Offset(c.x + d, c.y), 2.5f)
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x + d, c.y), Offset(c.x, c.y + d), 2.5f)
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x, c.y + d), Offset(c.x - d, c.y), 2.5f)
    drawLine(NexoraPalette.CyberCyan.copy(alpha = alpha), Offset(c.x - d, c.y), Offset(c.x, c.y - d), 2.5f)
}

private fun DrawScope.drawEditBoundsOverlay(zones: ControllerLayoutZones, dash: PathEffect) {
    val stroke = Stroke(width = 2.5f, pathEffect = dash)
    val c = NexoraPalette.CyberCyan.copy(alpha = 0.78f)
    drawCircle(c, zones.stickRadius * 1.1f, Offset(zones.leftStickCenter.x, zones.leftStickCenter.y), style = stroke)
    drawCircle(c, zones.stickRadius * 1.1f, Offset(zones.rightStickCenter.x, zones.rightStickCenter.y), style = stroke)
    drawCircle(c, zones.dpadRadius * 1.15f, Offset(zones.dpadCenter.x, zones.dpadCenter.y), style = stroke)
    drawCircle(c, zones.buttonA.radius * 3.0f, Offset(zones.abxyCenter.x, zones.abxyCenter.y), style = stroke)
    drawCircle(c, zones.buttonL3.radius * 1.25f, Offset(zones.buttonL3.center.x, zones.buttonL3.center.y), style = stroke)
    drawCircle(c, zones.buttonR3.radius * 1.25f, Offset(zones.buttonR3.center.x, zones.buttonR3.center.y), style = stroke)
}

private fun findNearestEditableZone(x: Float, y: Float, z: ControllerLayoutZones): ControlZoneId? {
    if (z.l2Rect.contains(x, y, 20f)) return ControlZoneId.L2
    if (z.r2Rect.contains(x, y, 20f)) return ControlZoneId.R2
    if (z.l1Rect.contains(x, y, 20f)) return ControlZoneId.L1
    if (z.r1Rect.contains(x, y, 20f)) return ControlZoneId.R1
    if (z.buttonL3.contains(x, y, 20f)) return ControlZoneId.L3
    if (z.buttonR3.contains(x, y, 20f)) return ControlZoneId.R3
    if (z.buttonHome.contains(x, y, 60f) || z.buttonSelect.contains(x, y, 20f) || z.buttonStart.contains(x, y, 20f)) {
        return ControlZoneId.CENTER_BAR
    }
    if (CircleZone(z.abxyCenter, z.buttonA.radius * 3.2f).contains(x, y)) return ControlZoneId.ABXY_CLUSTER
    if (CircleZone(z.dpadCenter, z.dpadRadius * 1.25f).contains(x, y)) return ControlZoneId.DPAD
    if (CircleZone(z.leftStickCenter, z.stickRadius * 1.35f).contains(x, y)) return ControlZoneId.LEFT_STICK
    if (CircleZone(z.rightStickCenter, z.stickRadius * 1.35f).contains(x, y)) return ControlZoneId.RIGHT_STICK
    return null
}
