package com.nexora.controller.ui.connection

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.controller.domain.model.ConnectionPhase
import com.nexora.controller.domain.model.DiscoveredHost
import com.nexora.controller.ui.NexoraUiState
import com.nexora.controller.ui.theme.NexoraPalette

@Composable
fun ConnectionScreen(
    uiState: NexoraUiState,
    hasSavedPairing: (DiscoveredHost) -> Boolean,
    onManualHostChange: (String) -> Unit,
    onManualPortChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onConnectDiscovered: (DiscoveredHost) -> Unit,
    onConnectManual: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onOpenPracticePad: () -> Unit,
    onOpenCustomize: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "radar")
    val radarPhase by pulseTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "radarPulse",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF171336), NexoraPalette.ObsidianBg),
                    radius = 1400f,
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("connection_screen"),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // LEFT PANE: Brand Header + Auto-Discovery Radar + Discovered Macs + Profiles
            Column(
                modifier = Modifier
                    .weight(1.08f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .drawBehind {
                                    drawCircle(
                                        color = NexoraPalette.ElectricViolet.copy(alpha = (1f - radarPhase) * 0.45f),
                                        radius = size.minDimension * 0.52f * (0.7f + radarPhase * 0.55f),
                                        style = Stroke(width = 2.dp.toPx()),
                                    )
                                    drawCircle(
                                        color = NexoraPalette.ElectricViolet.copy(alpha = 0.22f),
                                        radius = size.minDimension * 0.46f,
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.SportsEsports,
                                contentDescription = "NEXORA Controller",
                                tint = NexoraPalette.CyberCyan,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "NEXORA",
                                style = MaterialTheme.typography.headlineMedium,
                                color = NexoraPalette.TextPrimary,
                            )
                            Text(
                                text = "WIRELESS GAMEPAD FOR MACOS & CROSSOVER",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexoraPalette.CyberCyan,
                            )
                        }
                    }

                    StatusPill(phase = uiState.connectionPhase)
                }

                // Discovered Mac Companions Card
                Surface(
                    color = NexoraPalette.CardSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.WifiTethering,
                                    contentDescription = "Auto Discovery",
                                    tint = NexoraPalette.VioletGlow,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "NEARBY MAC COMPANIONS",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NexoraPalette.TextPrimary,
                                )
                            }
                            Text(
                                text = "LAN ONLY",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexoraPalette.EmeraldReady,
                            )
                        }

                        if (uiState.discoveredHosts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NexoraPalette.ObsidianBg.copy(alpha = 0.55f))
                                    .padding(14.dp),
                            ) {
                                Text(
                                    text = "Scanning local Wi-Fi via mDNS & UDP broadcast (port 47990)... Launch NEXORA Companion on your MacBook or use Manual IP on the right.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NexoraPalette.TextSecondary,
                                )
                            }
                        } else {
                            for (host in uiState.discoveredHosts) {
                                val paired = hasSavedPairing(host)
                                DiscoveredHostRow(
                                    host = host,
                                    isPaired = paired,
                                    onClick = { onConnectDiscovered(host) },
                                )
                            }
                        }
                    }
                }

                // Active Game Profile Quick Selector
                Surface(
                    color = NexoraPalette.CardSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "ACTIVE CONTROLLER PROFILE",
                                style = MaterialTheme.typography.titleMedium,
                                color = NexoraPalette.TextPrimary,
                            )
                            OutlinedButton(
                                onClick = onOpenCustomize,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                border = BorderStroke(1.dp, NexoraPalette.VioletGlow.copy(alpha = 0.6f)),
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CUSTOMIZE", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            for (profile in uiState.profiles.take(4)) {
                                val selected = profile.id == uiState.activeProfile.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectProfile(profile.id) },
                                    label = {
                                        Text(
                                            text = profile.name,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NexoraPalette.ElectricViolet.copy(alpha = 0.32f),
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // RIGHT PANE: Pairing PIN + Manual IP/Port Fallback + Instant Test Pad
            Surface(
                color = NexoraPalette.CardSurface.copy(alpha = 0.95f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NexoraPalette.BorderSubtle),
                modifier = Modifier
                    .weight(0.92f)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Pairing & Direct Link",
                                tint = NexoraPalette.CyberCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "PAIRING & DIRECT IP LINK",
                                style = MaterialTheme.typography.titleMedium,
                                color = NexoraPalette.TextPrimary,
                            )
                        }

                        OutlinedTextField(
                            value = uiState.pinInput,
                            onValueChange = onPinChange,
                            label = { Text("6-Digit Mac Pairing PIN (first connect)") },
                            placeholder = { Text("e.g. 482910") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = textFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pin_input"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = uiState.manualHost,
                                onValueChange = onManualHostChange,
                                label = { Text("Mac Local IP") },
                                placeholder = { Text("192.168.1.20") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                colors = textFieldColors(),
                                modifier = Modifier
                                    .weight(0.68f)
                                    .testTag("manual_ip_input"),
                            )
                            OutlinedTextField(
                                value = uiState.manualPort,
                                onValueChange = onManualPortChange,
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = textFieldColors(),
                                modifier = Modifier
                                    .weight(0.32f)
                                    .testTag("manual_port_input"),
                            )
                        }

                        if (uiState.connectionPhase is ConnectionPhase.AuthFailed) {
                            Text(
                                text = uiState.connectionPhase.message,
                                color = NexoraPalette.CrimsonAlert,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        } else if (uiState.connectionPhase is ConnectionPhase.Reconnecting) {
                            Text(
                                text = "Reconnecting to ${uiState.connectionPhase.host} (attempt ${uiState.connectionPhase.attempt})...",
                                color = NexoraPalette.SolarAmber,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onConnectManual,
                            enabled = uiState.manualHost.isNotBlank() && uiState.connectionPhase !is ConnectionPhase.Connecting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexoraPalette.ElectricViolet,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("connect_manual_button"),
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (uiState.connectionPhase is ConnectionPhase.Connecting) "CONNECTING..." else "CONNECT WIRELESSLY",
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenPracticePad,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NexoraPalette.CyberCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("open_controller_preview_button"),
                        ) {
                            Icon(Icons.Default.SportsEsports, contentDescription = null, tint = NexoraPalette.CyberCyan, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "OPEN CONTROLLER SURFACE",
                                color = NexoraPalette.CyberCyan,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveredHostRow(
    host: DiscoveredHost,
    isPaired: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NexoraPalette.CardElevated)
            .border(1.dp, NexoraPalette.VioletGlow.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Computer,
                contentDescription = null,
                tint = NexoraPalette.CyberCyan,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(text = host.hostName, color = NexoraPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    text = "${host.address}:${host.controlPort} • UDP ${host.udpPort}",
                    color = NexoraPalette.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isPaired) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Paired", tint = NexoraPalette.EmeraldReady, modifier = Modifier.size(16.dp))
                Text("PAIRED", style = MaterialTheme.typography.labelMedium, color = NexoraPalette.EmeraldReady)
            } else {
                Text("PAIR", style = MaterialTheme.typography.labelMedium, color = NexoraPalette.VioletGlow)
            }
        }
    }
}

@Composable
private fun StatusPill(phase: ConnectionPhase) {
    val (dotColor, label) = when (phase) {
        is ConnectionPhase.Connected -> NexoraPalette.EmeraldReady to "LIVE • ${"%.1f".format(phase.rttMs)} ms"
        is ConnectionPhase.Connecting -> NexoraPalette.CyberCyan to "HANDSHAKING"
        is ConnectionPhase.Reconnecting -> NexoraPalette.SolarAmber to "RECONNECTING"
        is ConnectionPhase.AuthFailed -> NexoraPalette.CrimsonAlert to "PAIRING REQUIRED"
        ConnectionPhase.Disconnected -> NexoraPalette.TextMuted to "STANDBY"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(NexoraPalette.CardElevated)
            .border(1.dp, dotColor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = NexoraPalette.TextPrimary)
    }
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NexoraPalette.CyberCyan,
    unfocusedBorderColor = NexoraPalette.BorderSubtle,
    focusedLabelColor = NexoraPalette.CyberCyan,
    unfocusedLabelColor = NexoraPalette.TextSecondary,
    cursorColor = NexoraPalette.CyberCyan,
)
