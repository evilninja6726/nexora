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
import androidx.compose.foundation.layout.width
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
import com.nexora.controller.ui.theme.NexoraPalette

private val AVAILABLE_MAC_KEYS = listOf(
    "W", "A", "S", "D", "SPACE", "LEFT_SHIFT", "LEFT_CTRL", "LEFT_ALT",
    "E", "F", "Q", "R", "C", "V", "H", "G", "X", "Z",
    "TAB", "ESCAPE", "ENTER", "1", "2", "3", "4",
    "UP_ARROW", "DOWN_ARROW", "LEFT_ARROW", "RIGHT_ARROW",
    "MOUSE_LEFT", "MOUSE_RIGHT", "MOUSE_MIDDLE", "SCROLL_UP", "SCROLL_DOWN",
)

@Composable
fun CustomizationDialog(
    profiles: List<ControllerProfile>,
    activeProfile: ControllerProfile,
    onSelectProfile: (String) -> Unit,
    onUpdateProfile: ((ControllerProfile) -> ControllerProfile) -> Unit,
    onCreateProfile: (String, String) -> Unit,
    onDeleteProfile: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var newProfileName by remember { mutableStateOf("") }
    var newGameName by remember { mutableStateOf("") }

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
                            Text("CONTROLLER STUDIO", style = MaterialTheme.typography.titleMedium, color = NexoraPalette.CyberCyan)
                            Text("Active: ${activeProfile.name} (${activeProfile.gameTitle})", style = MaterialTheme.typography.labelMedium, color = NexoraPalette.TextSecondary)
                        }
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = NexoraPalette.ElectricViolet),
                        ) {
                            Text("DONE")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = NexoraPalette.CardSurface,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                    ) {
                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("LAYOUT & PROFILES") })
                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("ANALOG STICKS") })
                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("KEYBOARD MAPPING") })
                    }

                    Spacer(Modifier.height(12.dp))

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            0 -> LayoutAndProfilesTab(
                                profiles = profiles,
                                active = activeProfile,
                                newName = newProfileName,
                                newGame = newGameName,
                                onNewName = { newProfileName = it },
                                onNewGame = { newGameName = it },
                                onSelectProfile = onSelectProfile,
                                onUpdateProfile = onUpdateProfile,
                                onCreateProfile = {
                                    onCreateProfile(newProfileName, newGameName)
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
    onNewName: (String) -> Unit,
    onNewGame: (String) -> Unit,
    onSelectProfile: (String) -> Unit,
    onUpdateProfile: ((ControllerProfile) -> ControllerProfile) -> Unit,
    onCreateProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Left column: Sizing, Opacity, Handedness, Haptics, Input Mode
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SliderSetting(
                title = "Button Scale: ${(active.buttonScale * 100).toInt()}%",
                value = active.buttonScale,
                range = 0.70f..1.50f,
                onChange = { v -> onUpdateProfile { it.copy(buttonScale = v) } },
            )
            SliderSetting(
                title = "Joystick Scale: ${(active.joystickScale * 100).toInt()}%",
                value = active.joystickScale,
                range = 0.70f..1.50f,
                onChange = { v -> onUpdateProfile { it.copy(joystickScale = v) } },
            )
            SliderSetting(
                title = "Control Opacity: ${(active.controlOpacity * 100).toInt()}%",
                value = active.controlOpacity,
                range = 0.25f..1.00f,
                onChange = { v -> onUpdateProfile { it.copy(controlOpacity = v) } },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Controller Alignment", color = NexoraPalette.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = active.alignment == ControllerAlignment.SYMMETRICAL_PS,
                        onClick = { onUpdateProfile { it.copy(alignment = ControllerAlignment.SYMMETRICAL_PS) } },
                        label = { Text("Symmetrical (PS)") },
                    )
                    FilterChip(
                        selected = active.alignment == ControllerAlignment.ASYMMETRICAL_XBOX,
                        onClick = { onUpdateProfile { it.copy(alignment = ControllerAlignment.ASYMMETRICAL_XBOX) } },
                        label = { Text("Asymmetrical (Xbox)") },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Handedness Layout", color = NexoraPalette.TextPrimary)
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
                Text("Haptic Feedback & XInput Rumble", color = NexoraPalette.TextPrimary)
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
                Text("Prefer CrossOver Native XInput Gamepad", color = NexoraPalette.TextPrimary)
                Switch(
                    checked = active.preferXInput,
                    onCheckedChange = { c -> onUpdateProfile { it.copy(preferXInput = c) } },
                )
            }
        }

        // Right column: Saved Game Profiles & Create Custom Profile
        Column(
            modifier = Modifier.weight(0.95f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("GAME PROFILES", style = MaterialTheme.typography.labelMedium, color = NexoraPalette.VioletGlow)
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
                            Text("ACTIVE", style = MaterialTheme.typography.labelMedium, color = NexoraPalette.CyberCyan)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("SAVE NEW GAME PROFILE", style = MaterialTheme.typography.labelMedium, color = NexoraPalette.CyberCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = onNewName,
                    label = { Text("Profile Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = newGame,
                    onValueChange = onNewGame,
                    label = { Text("Game") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onCreateProfile, modifier = Modifier.weight(1f)) {
                    Text("SAVE AS NEW PROFILE")
                }
                if (active.id.startsWith("custom-")) {
                    OutlinedButton(onClick = onDeleteProfile) {
                        Text("DELETE", color = NexoraPalette.CrimsonAlert)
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
            title = "LEFT JOYSTICK (MOVEMENT)",
            config = active.leftStickConfig,
            onChange = { cfg -> onUpdateProfile { it.copy(leftStickConfig = cfg) } },
            modifier = Modifier.weight(1f),
        )
        StickColumnEditor(
            title = "RIGHT JOYSTICK (CAMERA / AIM)",
            config = active.rightStickConfig,
            onChange = { cfg -> onUpdateProfile { it.copy(rightStickConfig = cfg) } },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StickColumnEditor(
    title: String,
    config: JoystickConfig,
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
            Text(title, style = MaterialTheme.typography.labelMedium, color = NexoraPalette.CyberCyan)
            SliderSetting(
                title = "Dead-Zone: ${(config.deadZone * 100).toInt()}%",
                value = config.deadZone,
                range = 0.0f..0.40f,
                onChange = { onChange(config.copy(deadZone = it)) },
            )
            SliderSetting(
                title = "Sensitivity: ${"%.2f".format(config.sensitivity)}x",
                value = config.sensitivity,
                range = 0.35f..2.20f,
                onChange = { onChange(config.copy(sensitivity = it)) },
            )
            Text("Response Curve", color = NexoraPalette.TextSecondary, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (curve in ResponseCurve.entries) {
                    FilterChip(
                        selected = config.responseCurve == curve,
                        onClick = { onChange(config.copy(responseCurve = curve)) },
                        label = { Text(curve.name.replace('_', ' '), fontSize = 11.sp) },
                    )
                }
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
            "MOVE_UP" to "Left Stick Up",
            "MOVE_DOWN" to "Left Stick Down",
            "MOVE_LEFT" to "Left Stick Left",
            "MOVE_RIGHT" to "Left Stick Right",
            "A" to "A Button (South)",
            "B" to "B Button (East)",
            "X" to "X Button (West)",
            "Y" to "Y Button (North)",
            "L1" to "L1 / LB Shoulder",
            "R1" to "R1 / RB Shoulder",
            "L2" to "L2 / LT Trigger",
            "R2" to "R2 / RT Trigger",
            "L3" to "L3 Stick Click",
            "R3" to "R3 Stick Click",
            "DPAD_UP" to "D-Pad Up",
            "DPAD_DOWN" to "D-Pad Down",
            "DPAD_LEFT" to "D-Pad Left",
            "DPAD_RIGHT" to "D-Pad Right",
            "START" to "Start / Menu",
            "SELECT" to "Select / Inventory",
            "HOME" to "Home / Guide",
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Used automatically when Mac Companion is in Keyboard/Mouse fallback mode (Right Stick always controls smooth 360° Mouse Look):",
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
                Text(currentBinding, style = MaterialTheme.typography.labelMedium, color = NexoraPalette.CyberCyan)
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    for (keyOpt in AVAILABLE_MAC_KEYS) {
                        DropdownMenuItem(
                            text = { Text(keyOpt) },
                            onClick = {
                                onSelectBinding(keyOpt)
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
