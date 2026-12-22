package com.nexora.controller.ui.customization

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexora.controller.domain.model.ControllerAlignment
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import com.nexora.controller.domain.model.JoystickConfig
import com.nexora.controller.domain.model.ResponseCurve
import com.nexora.controller.domain.model.RightLookMode
import com.nexora.controller.ui.theme.NexoraPalette

private val FRIENDLY_MAC_KEYS = listOf(
    "SPACE" to "Spacebar",
    "MOUSE_LEFT" to "Left Mouse Click",
    "MOUSE_RIGHT" to "Right Mouse Click",
    "MOUSE_MIDDLE" to "Middle Mouse Click",
    "SCROLL_UP" to "Mouse Scroll Up",
    "SCROLL_DOWN" to "Mouse Scroll Down",
    "W" to "W Key",
    "A" to "A Key",
    "S" to "S Key",
    "D" to "D Key",
    "E" to "E Key",
    "F" to "F Key",
    "Q" to "Q Key",
    "R" to "R Key",
    "C" to "C Key",
    "V" to "V Key",
    "H" to "H Key",
    "G" to "G Key",
    "X" to "X Key",
    "Z" to "Z Key",
    "LEFT_SHIFT" to "Shift",
    "LEFT_CTRL" to "Ctrl",
    "LEFT_ALT" to "Option / Alt",
    "TAB" to "Tab",
    "ESCAPE" to "Esc",
    "ENTER" to "Enter",
    "1" to "Number 1",
    "2" to "Number 2",
    "3" to "Number 3",
    "4" to "Number 4",
    "UP_ARROW" to "Up Arrow",
    "DOWN_ARROW" to "Down Arrow",
    "LEFT_ARROW" to "Left Arrow",
    "RIGHT_ARROW" to "Right Arrow",
)

private fun friendlyKeyLabel(raw: String): String =
    FRIENDLY_MAC_KEYS.firstOrNull { it.first == raw }?.second ?: raw

private fun friendlyCurveLabel(curve: ResponseCurve): String = when (curve) {
    ResponseCurve.LINEAR -> "Normal"
    ResponseCurve.PRECISION -> "Smooth Aim"
    ResponseCurve.AGGRESSIVE -> "Fast Turn"
    ResponseCurve.S_CURVE -> "Balanced"
}

@Composable
fun CustomizationDialog(
    profiles: List<ControllerProfile>,
    activeProfile: ControllerProfile,
    onSelectProfile: (String) -> Unit,
    onUpdateProfile: ((ControllerProfile) -> ControllerProfile) -> Unit,
    onCreateProfile: (String, String, String?) -> Unit,
    onDeleteProfile: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var newProfileName by remember { mutableStateOf("") }
    var newGameName by remember { mutableStateOf("") }
    var copySourceId by remember(activeProfile.id) { mutableStateOf(activeProfile.id) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 32.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = NexoraPalette.ChassisSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.94f),
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Controller Settings", style = MaterialTheme.typography.titleMedium, color = NexoraPalette.CyberCyan)
                            Text("Active: ${activeProfile.name}", fontSize = 12.sp, color = NexoraPalette.TextSecondary)
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = NexoraPalette.ElectricViolet),
                        ) {
                            Text("Done")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = NexoraPalette.CardSurface,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                    ) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Layouts & Controls") })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Sensitivity") })
                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Keyboard Mode") })
                    }

                    Spacer(Modifier.height(12.dp))

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            0 -> LayoutAndProfilesTab(
                                profiles = profiles,
                                active = activeProfile,
                                newName = newProfileName,
                                newGame = newGameName,
                                copySourceId = copySourceId,
                                onNewName = { newProfileName = it },
                                onNewGame = { newGameName = it },
                                onSelectCopySource = { copySourceId = it },
                                onSelectProfile = onSelectProfile,
                                onUpdateProfile = onUpdateProfile,
                                onCreateProfile = {
                                    onCreateProfile(newProfileName, newGameName, copySourceId)
                                    newProfileName = ""
                                    newGameName = ""
                                },
                                onDeleteProfile = onDeleteProfile,
                            )
                            1 -> StickTuningTab(active = activeProfile, onUpdateProfile = onUpdateProfile)
                            2 -> KeyMappingTab(active = activeProfile, onUpdateProfile = onUpdateProfile)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutAndProfilesTab(
    profiles: List<ControllerProfile>,
    active: ControllerProfile,
    newName: String,
    newGame: String,
    copySourceId: String,
    onNewName: (String) -> Unit,
    onNewGame: (String) -> Unit,
    onSelectCopySource: (String) -> Unit,
    onSelectProfile: (String) -> Unit,
    onUpdateProfile: ((ControllerProfile) -> ControllerProfile) -> Unit,
    onCreateProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SliderSetting(
                title = "Camera Rotation Sensitivity: ${(active.rightStickConfig.sensitivity * 100).toInt()}%",
                value = active.rightStickConfig.sensitivity.coerceIn(0.10f, 4.00f),
                range = 0.10f..4.00f,
                onChange = { v ->
                    onUpdateProfile { it.copy(rightStickConfig = it.rightStickConfig.copy(sensitivity = v)) }
                },
            )
            SliderSetting(
                title = "Joystick Sensitivity (Movement): ${(active.leftStickConfig.sensitivity * 100).toInt()}%",
                value = active.leftStickConfig.sensitivity.coerceIn(0.10f, 3.00f),
                range = 0.10f..3.00f,
                onChange = { v ->
                    onUpdateProfile { it.copy(leftStickConfig = it.leftStickConfig.copy(sensitivity = v)) }
                },
            )
            SliderSetting(
                title = "All Buttons Size: ${(active.buttonScale * 100).toInt()}%",
                value = active.buttonScale,
                range = 0.50f..1.80f,
                onChange = { v -> onUpdateProfile { it.copy(buttonScale = v) } },
            )
            SliderSetting(
                title = "Thumbstick Size: ${(active.joystickScale * 100).toInt()}%",
                value = active.joystickScale,
                range = 0.50f..1.80f,
                onChange = { v -> onUpdateProfile { it.copy(joystickScale = v) } },
            )
            SliderSetting(
                title = "Button Brightness / Visibility: ${(active.controlOpacity * 100).toInt()}%",
                value = active.controlOpacity,
                range = 0.25f..1.00f,
                onChange = { v -> onUpdateProfile { it.copy(controlOpacity = v) } },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Right Camera", color = NexoraPalette.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = active.rightLookMode == RightLookMode.JOYSTICK,
                        onClick = { onUpdateProfile { it.copy(rightLookMode = RightLookMode.JOYSTICK) } },
                        label = { Text("Thumbstick") },
                    )
                    FilterChip(
                        selected = active.rightLookMode == RightLookMode.TOUCH_SWIPE,
                        onClick = { onUpdateProfile { it.copy(rightLookMode = RightLookMode.TOUCH_SWIPE) } },
                        label = { Text("Touch Screen") },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Left Stick Position", color = NexoraPalette.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = active.alignment == ControllerAlignment.SYMMETRICAL_PS,
                        onClick = { onUpdateProfile { it.copy(alignment = ControllerAlignment.SYMMETRICAL_PS) } },
                        label = { Text("Bottom") },
                    )
                    FilterChip(
                        selected = active.alignment == ControllerAlignment.ASYMMETRICAL_XBOX,
                        onClick = { onUpdateProfile { it.copy(alignment = ControllerAlignment.ASYMMETRICAL_XBOX) } },
                        label = { Text("Top") },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Hand Mode", color = NexoraPalette.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = active.handedness == HandednessLayout.RIGHT_HANDED,
                        onClick = { onUpdateProfile { it.copy(handedness = HandednessLayout.RIGHT_HANDED) } },
                        label = { Text("Right-Handed") },
                    )
                    FilterChip(
                        selected = active.handedness == HandednessLayout.LEFT_HANDED,
                        onClick = { onUpdateProfile { it.copy(handedness = HandednessLayout.LEFT_HANDED) } },
                        label = { Text("Left-Handed") },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Phone Vibration", color = NexoraPalette.TextPrimary)
                Switch(
                    checked = active.hapticsEnabled,
                    onCheckedChange = { c -> onUpdateProfile { it.copy(hapticsEnabled = c) } },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Use Console Controller Mode", color = NexoraPalette.TextPrimary)
                    Text("Turn off only if an older game requires Keyboard & Mouse", fontSize = 11.sp, color = NexoraPalette.TextSecondary)
                }
                Switch(
                    checked = active.preferXInput,
                    onCheckedChange = { c -> onUpdateProfile { it.copy(preferXInput = c) } },
                )
            }
        }

        Column(
            modifier = Modifier.weight(0.95f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Choose a Layout", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NexoraPalette.VioletGlow)
            for (p in profiles) {
                val isSelected = p.id == active.id
                Surface(
                    color = if (isSelected) NexoraPalette.ElectricViolet.copy(alpha = 0.28f) else NexoraPalette.CardSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isSelected) NexoraPalette.CyberCyan else NexoraPalette.BorderSubtle),
                    modifier = Modifier.fillMaxWidth().clickable { onSelectProfile(p.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(p.name, fontWeight = FontWeight.Bold, color = NexoraPalette.TextPrimary)
                            Text(p.gameTitle, fontSize = 11.sp, color = NexoraPalette.TextSecondary)
                        }
                        if (isSelected) {
                            Text("Selected", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NexoraPalette.CyberCyan)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("Create a New Layout", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NexoraPalette.CyberCyan)

            val selectedSource = profiles.firstOrNull { it.id == copySourceId } ?: active
            var sourceDropdownOpen by remember { mutableStateOf(false) }
            Surface(
                color = NexoraPalette.CardSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
                modifier = Modifier.fillMaxWidth().clickable { sourceDropdownOpen = true },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Copy From Layout", fontSize = 12.sp, color = NexoraPalette.TextSecondary)
                    Box {
                        Text(
                            text = "${selectedSource.name} (${selectedSource.gameTitle}) ▾",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NexoraPalette.CyberCyan,
                        )
                        DropdownMenu(expanded = sourceDropdownOpen, onDismissRequest = { sourceDropdownOpen = false }) {
                            for (candidate in profiles) {
                                DropdownMenuItem(
                                    text = { Text("${candidate.name} — ${candidate.gameTitle}") },
                                    onClick = {
                                        onSelectCopySource(candidate.id)
                                        sourceDropdownOpen = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = onNewName,
                    label = { Text("Layout Name") },
                    placeholder = { Text("Layout ${profiles.size + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = newGame,
                    onValueChange = onNewGame,
                    label = { Text("Note (Optional)") },
                    placeholder = { Text("Copied from ${selectedSource.name}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onCreateProfile, modifier = Modifier.weight(1f)) {
                    Text("Create Layout")
                }
                if (active.id.startsWith("custom-")) {
                    OutlinedButton(onClick = onDeleteProfile) {
                        Text("Delete", color = NexoraPalette.CrimsonAlert)
                    }
                }
            }
        }
    }
}

@Composable
private fun StickTuningTab(
    active: ControllerProfile,
    onUpdateProfile: ((ControllerProfile) -> ControllerProfile) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        StickColumnEditor(
            title = "Joystick Sensitivity (Movement)",
            config = active.leftStickConfig,
            showRestZoneAndFeel = true,
            speedLabel = "Joystick Sensitivity",
            maxSensitivity = 3.00f,
            verticalMultiplier = null,
            onVerticalMultiplierChange = {},
            onResetSensitivity = {
                onUpdateProfile { it.copy(leftStickConfig = it.leftStickConfig.copy(sensitivity = 1.0f)) }
            },
            onChange = { cfg -> onUpdateProfile { it.copy(leftStickConfig = cfg) } },
            modifier = Modifier.weight(1f),
        )
        StickColumnEditor(
            title = if (active.rightLookMode == RightLookMode.TOUCH_SWIPE) {
                "Camera Rotation Sensitivity (Touch Screen)"
            } else {
                "Camera Rotation Sensitivity (Right Stick)"
            },
            config = active.rightStickConfig,
            showRestZoneAndFeel = active.rightLookMode == RightLookMode.JOYSTICK,
            speedLabel = "Camera Sensitivity",
            maxSensitivity = 4.00f,
            verticalMultiplier = active.cameraVerticalMultiplier,
            onVerticalMultiplierChange = { vm ->
                onUpdateProfile { it.copy(cameraVerticalMultiplier = vm) }
            },
            onResetSensitivity = {
                onUpdateProfile {
                    it.copy(
                        rightStickConfig = it.rightStickConfig.copy(sensitivity = 1.0f),
                        cameraVerticalMultiplier = 1.0f,
                    )
                }
            },
            onChange = { cfg -> onUpdateProfile { it.copy(rightStickConfig = cfg) } },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StickColumnEditor(
    title: String,
    config: JoystickConfig,
    showRestZoneAndFeel: Boolean,
    speedLabel: String,
    maxSensitivity: Float,
    verticalMultiplier: Float?,
    onVerticalMultiplierChange: (Float) -> Unit,
    onResetSensitivity: () -> Unit,
    onChange: (JoystickConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = NexoraPalette.CardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
        modifier = modifier.fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NexoraPalette.CyberCyan)
                OutlinedButton(
                    onClick = onResetSensitivity,
                ) {
                    Text("Reset 100%", fontSize = 11.sp)
                }
            }
            SliderSetting(
                title = "$speedLabel: ${(config.sensitivity * 100).toInt()}%",
                value = config.sensitivity.coerceIn(0.10f, maxSensitivity),
                range = 0.10f..maxSensitivity,
                onChange = { onChange(config.copy(sensitivity = it)) },
            )
            if (verticalMultiplier != null) {
                SliderSetting(
                    title = "Vertical (Up / Down) Camera Sensitivity: ${(verticalMultiplier * 100).toInt()}%",
                    value = verticalMultiplier.coerceIn(0.25f, 2.00f),
                    range = 0.25f..2.00f,
                    onChange = onVerticalMultiplierChange,
                )
            }
            if (showRestZoneAndFeel) {
                SliderSetting(
                    title = "Center Rest Zone: ${(config.deadZone * 100).toInt()}% (stops accidental movement)",
                    value = config.deadZone,
                    range = 0.0f..0.40f,
                    onChange = { onChange(config.copy(deadZone = it)) },
                )
                Text("Stick Feel", color = NexoraPalette.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (curve in ResponseCurve.entries) {
                        FilterChip(
                            selected = config.responseCurve == curve,
                            onClick = { onChange(config.copy(responseCurve = curve)) },
                            label = { Text(friendlyCurveLabel(curve), fontSize = 11.sp) },
                        )
                    }
                }
            } else {
                Text(
                    text = "Tip: You can also tap the Speed icon in the top bar while playing to adjust joystick & camera sensitivity live.",
                    fontSize = 12.sp,
                    color = NexoraPalette.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun KeyMappingTab(
    active: ControllerProfile,
    onUpdateProfile: ((ControllerProfile) -> ControllerProfile) -> Unit,
) {
    val orderedSlots = remember {
        listOf(
            "MOVE_UP" to "Move Forward (Left Stick Up)",
            "MOVE_DOWN" to "Move Back (Left Stick Down)",
            "MOVE_LEFT" to "Move Left (Left Stick Left)",
            "MOVE_RIGHT" to "Move Right (Left Stick Right)",
            "A" to "A Button (Bottom)",
            "B" to "B Button (Right)",
            "X" to "X Button (Left)",
            "Y" to "Y Button (Top)",
            "L1" to "L1 Shoulder Button",
            "R1" to "R1 Shoulder Button",
            "L2" to "L2 Trigger",
            "R2" to "R2 Trigger",
            "L3" to "L3 Button",
            "R3" to "R3 Button",
            "DPAD_UP" to "D-Pad Up",
            "DPAD_DOWN" to "D-Pad Down",
            "DPAD_LEFT" to "D-Pad Left",
            "DPAD_RIGHT" to "D-Pad Right",
            "START" to "Start / Pause",
            "SELECT" to "Select / Map",
            "HOME" to "Center NEXORA Button",
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Only used when Keyboard Mode is selected for older games (camera look automatically moves the mouse):",
            style = MaterialTheme.typography.bodyMedium,
            color = NexoraPalette.TextSecondary,
        )
        for (chunk in orderedSlots.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                for ((slotKey, label) in chunk) {
                    KeyBindingSelectorCard(
                        label = label,
                        currentBinding = active.customKeyMappings[slotKey] ?: "SPACE",
                        onSelectBinding = { chosen ->
                            onUpdateProfile { p ->
                                p.copy(customKeyMappings = p.customKeyMappings + (slotKey to chosen))
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (chunk.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun KeyBindingSelectorCard(
    label: String,
    currentBinding: String,
    onSelectBinding: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = NexoraPalette.CardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
        modifier = modifier.clickable { expanded = true },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontSize = 12.sp, color = NexoraPalette.TextPrimary)
            Box {
                Text(friendlyKeyLabel(currentBinding), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = NexoraPalette.CyberCyan)
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    for ((rawKey, friendlyName) in FRIENDLY_MAC_KEYS) {
                        DropdownMenuItem(
                            text = { Text(friendlyName) },
                            onClick = {
                                onSelectBinding(rawKey)
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderSetting(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Text(title, fontSize = 12.sp, color = NexoraPalette.TextPrimary)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
