package com.nexora.controller

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexora.controller.ui.ActiveScreen
import com.nexora.controller.ui.NexoraViewModel
import com.nexora.controller.ui.connection.ConnectionScreen
import com.nexora.controller.ui.controller.ControllerScreen
import com.nexora.controller.ui.customization.CustomizationDialog
import com.nexora.controller.ui.theme.NexoraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        // Keep phone display awake continuously during wireless gaming sessions
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            NexoraTheme {
                NexoraRootApp(
                    onUpdateImmersiveBars = { hideBars ->
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        if (hideBars) {
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                        } else {
                            controller.show(WindowInsetsCompat.Type.systemBars())
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun NexoraRootApp(
    vm: NexoraViewModel = viewModel(),
    onUpdateImmersiveBars: (Boolean) -> Unit = {},
) {
    val uiState by vm.uiState.collectAsState()
    val visualSnapshot by vm.visualSnapshot.collectAsState()

    LaunchedEffect(uiState.activeScreen) {
        onUpdateImmersiveBars(uiState.activeScreen == ActiveScreen.CONTROLLER_PAD)
    }

    when (uiState.activeScreen) {
        ActiveScreen.CONNECTION_HUB -> {
            ConnectionScreen(
                uiState = uiState,
                hasSavedPairing = vm::hasSavedPairing,
                onManualHostChange = vm::onManualHostChange,
                onManualPortChange = vm::onManualPortChange,
                onPinChange = vm::onPinChange,
                onConnectDiscovered = vm::connectToDiscovered,
                onConnectManual = vm::connectManual,
                onSelectProfile = vm::selectProfile,
                onOpenPracticePad = vm::openPracticeControllerMode,
                onOpenCustomize = { vm.setCustomizationSheetOpen(true) },
            )
        }
        ActiveScreen.CONTROLLER_PAD -> {
            ControllerScreen(
                profile = uiState.activeProfile,
                connectionPhase = uiState.connectionPhase,
                isLayoutEditMode = uiState.isLayoutEditMode,
                visualSnapshotProvider = { visualSnapshot },
                onSnapshotChanged = vm::onControllerSnapshot,
                onToggleLayoutEdit = vm::toggleLayoutEditMode,
                onResetLayoutOffsets = vm::resetZoneOffsets,
                onNudgeZone = vm::nudgeZoneOffset,
                onScaleZone = vm::updateZoneScale,
                onScaleAllControls = vm::updateAllControlsScale,
                onChangeJoystickSensitivity = vm::updateJoystickSensitivity,
                onChangeCameraSensitivity = vm::updateCameraSensitivity,
                onCommitZoneDrag = vm::commitZoneDrag,
                onOpenCustomize = { vm.setCustomizationSheetOpen(true) },
                onDisconnectOrHub = {
                    if (uiState.connectionPhase is com.nexora.controller.domain.model.ConnectionPhase.Connected) {
                        vm.disconnectSession()
                    } else {
                        vm.returnToHub()
                    }
                },
            )
        }
    }

    if (uiState.isCustomizationSheetOpen) {
        CustomizationDialog(
            profiles = uiState.profiles,
            activeProfile = uiState.activeProfile,
            onSelectProfile = vm::selectProfile,
            onUpdateProfile = vm::updateActiveProfile,
            onCreateProfile = vm::createNewProfile,
            onDeleteProfile = vm::deleteActiveCustomProfile,
            onDismiss = { vm.setCustomizationSheetOpen(false) },
        )
    }
}
