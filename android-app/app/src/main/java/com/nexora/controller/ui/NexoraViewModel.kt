package com.nexora.controller.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.controller.data.network.NexoraNetworkClient
import com.nexora.controller.data.repository.PairingTrustStore
import com.nexora.controller.data.repository.ProfileStorage
import com.nexora.controller.domain.model.ConnectionPhase
import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.DiscoveredHost
import com.nexora.controller.domain.model.NormalizedOffset
import com.nexora.controller.ui.controller.ControllerVisualSnapshot
import com.nexora.controller.ui.controller.HapticEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class ActiveScreen {
    CONNECTION_HUB,
    CONTROLLER_PAD,
}

data class NexoraUiState(
    val activeScreen: ActiveScreen = ActiveScreen.CONNECTION_HUB,
    val discoveredHosts: List<DiscoveredHost> = emptyList(),
    val connectionPhase: ConnectionPhase = ConnectionPhase.Disconnected,
    val profiles: List<ControllerProfile> = ControllerProfile.builtInPresets(),
    val activeProfile: ControllerProfile = ControllerProfile.builtInPresets().first(),
    val manualHost: String = "",
    val manualPort: String = "47991",
    val pinInput: String = "",
    val isLayoutEditMode: Boolean = false,
    val isCustomizationSheetOpen: Boolean = false,
)

class NexoraViewModel(application: Application) : AndroidViewModel(application) {
    private val profileStorage = ProfileStorage(File(application.filesDir, "nexora_profiles.json"))
    private val trustStore = PairingTrustStore(
        file = File(application.filesDir, "nexora_trust.json"),
        defaultDeviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim(),
    )
    private val networkClient = NexoraNetworkClient(application.applicationContext, trustStore)
    private val hapticEngine = HapticEngine(application.applicationContext)

    private val _activeScreen = MutableStateFlow(ActiveScreen.CONNECTION_HUB)
    private val _manualHost = MutableStateFlow(trustStore.lastManualEndpoint().first)
    private val _manualPort = MutableStateFlow(trustStore.lastManualEndpoint().second.toString())
    private val _pinInput = MutableStateFlow("")
    private val _isLayoutEditMode = MutableStateFlow(false)
    private val _isCustomizationSheetOpen = MutableStateFlow(false)

    // Phase-deferred visual snapshot read directly during Canvas Draw phase without recomposing UI tree
    private val _visualSnapshot = MutableStateFlow(ControllerVisualSnapshot())
    val visualSnapshot: StateFlow<ControllerVisualSnapshot> = _visualSnapshot.asStateFlow()

    val uiState: StateFlow<NexoraUiState> = combine(
        _activeScreen,
        networkClient.discoveredHosts,
        networkClient.connectionPhase,
        profileStorage.profiles,
        profileStorage.activeProfile,
    ) { screen, hosts, phase, profiles, activeProfile ->
        NexoraUiState(
            activeScreen = screen,
            discoveredHosts = hosts,
            connectionPhase = phase,
            profiles = profiles,
            activeProfile = activeProfile,
            manualHost = _manualHost.value,
            manualPort = _manualPort.value,
            pinInput = _pinInput.value,
            isLayoutEditMode = _isLayoutEditMode.value,
            isCustomizationSheetOpen = _isCustomizationSheetOpen.value,
        )
    }.combine(
        combine(_manualHost, _manualPort, _pinInput, _isLayoutEditMode, _isCustomizationSheetOpen) { h, p, pin, edit, sheet ->
            Quint(h, p, pin, edit, sheet)
        }
    ) { base, extras ->
        base.copy(
            manualHost = extras.a,
            manualPort = extras.b,
            pinInput = extras.c,
            isLayoutEditMode = extras.d,
            isCustomizationSheetOpen = extras.e,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NexoraUiState())

    private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

    init {
        networkClient.startDiscovery()

        viewModelScope.launch {
            networkClient.connectionPhase.collect { phase ->
                if (phase is ConnectionPhase.Connected) {
                    _activeScreen.value = ActiveScreen.CONTROLLER_PAD
                }
            }
        }

        viewModelScope.launch {
            networkClient.rumbleEvents.collect { (left8, right8) ->
                hapticEngine.onGameRumble(left8, right8, profileStorage.activeProfile.value.hapticsEnabled)
            }
        }
    }

    fun onManualHostChange(value: String) {
        _manualHost.value = value
    }

    fun onManualPortChange(value: String) {
        _manualPort.value = value.filter { it.isDigit() }.take(5)
    }

    fun onPinChange(value: String) {
        _pinInput.value = value.filter { it.isDigit() }.take(6)
    }

    fun hasSavedPairing(host: DiscoveredHost): Boolean =
        trustStore.getPairTokenHex(host.serverId, host.address) != null

    fun connectToDiscovered(host: DiscoveredHost) {
        _manualHost.value = host.address
        _manualPort.value = host.controlPort.toString()
        networkClient.connect(
            hostAddress = host.address,
            controlPort = host.controlPort,
            serverId = host.serverId,
            pinCode = _pinInput.value.takeIf { it.length == 6 },
            initialProfile = profileStorage.activeProfile.value,
        )
    }

    fun connectManual() {
        val port = _manualPort.value.toIntOrNull() ?: NexoraNetworkClient.DEFAULT_CONTROL_PORT
        networkClient.connect(
            hostAddress = _manualHost.value,
            controlPort = port,
            serverId = null,
            pinCode = _pinInput.value.takeIf { it.length == 6 },
            initialProfile = profileStorage.activeProfile.value,
        )
    }

    fun openPracticeControllerMode() {
        _activeScreen.value = ActiveScreen.CONTROLLER_PAD
    }

    fun returnToHub() {
        if (_isLayoutEditMode.value) {
            profileStorage.persistCurrentState()
        }
        onControllerSnapshot(ControllerVisualSnapshot())
        _isLayoutEditMode.value = false
        _activeScreen.value = ActiveScreen.CONNECTION_HUB
    }

    fun disconnectSession() {
        if (_isLayoutEditMode.value) {
            profileStorage.persistCurrentState()
            _isLayoutEditMode.value = false
        }
        onControllerSnapshot(ControllerVisualSnapshot())
        networkClient.disconnect()
        _activeScreen.value = ActiveScreen.CONNECTION_HUB
    }

    fun onControllerSnapshot(snapshot: ControllerVisualSnapshot) {
        _visualSnapshot.value = snapshot
        val profile = profileStorage.activeProfile.value
        hapticEngine.onStateTransition(
            newMask = snapshot.state.buttonsMask,
            leftTrigger = snapshot.state.leftTrigger,
            rightTrigger = snapshot.state.rightTrigger,
            enabled = profile.hapticsEnabled,
        )
        networkClient.updateControllerState(snapshot.state)
    }

    fun selectProfile(profileId: String) {
        profileStorage.selectProfile(profileId)
        networkClient.syncProfile(profileStorage.activeProfile.value)
    }

    fun updateActiveProfile(transform: (ControllerProfile) -> ControllerProfile) {
        val updated = transform(profileStorage.activeProfile.value)
        profileStorage.saveOrUpdateProfile(updated, persistImmediately = true)
        networkClient.syncProfile(updated)
    }

    fun createNewProfile(name: String, gameTitle: String, copyFromProfileId: String? = null) {
        val base = profileStorage.profiles.value.firstOrNull { it.id == copyFromProfileId }
            ?: profileStorage.activeProfile.value
        val nextNum = profileStorage.profiles.value.size + 1
        val newId = "custom-${UUID.randomUUID().toString().take(8)}"
        val created = base.copy(
            id = newId,
            name = name.ifBlank { "Layout $nextNum" },
            gameTitle = gameTitle.ifBlank { "Copied from ${base.name}" },
        )
        profileStorage.saveOrUpdateProfile(created, persistImmediately = true)
        profileStorage.selectProfile(newId)
        networkClient.syncProfile(created)
    }

    fun deleteActiveCustomProfile() {
        profileStorage.deleteProfile(profileStorage.activeProfile.value.id)
        networkClient.syncProfile(profileStorage.activeProfile.value)
    }

    /**
     * Updates button position in memory at full touch frame rate without blocking on disk/TCP I/O.
     */
    fun nudgeZoneOffset(zone: ControlZoneId, deltaNormalizedX: Float, deltaNormalizedY: Float) {
        val current = profileStorage.activeProfile.value
        val prev = current.zoneOffsets[zone] ?: NormalizedOffset()
        val next = NormalizedOffset(
            dx = (prev.dx + deltaNormalizedX).coerceIn(-0.65f, 0.65f),
            dy = (prev.dy + deltaNormalizedY).coerceIn(-0.65f, 0.65f),
        )
        val updated = current.copy(zoneOffsets = current.zoneOffsets + (zone to next))
        profileStorage.saveOrUpdateProfile(updated, persistImmediately = false)
    }

    /**
     * Updates individual control scale (50%..200%) in memory at full frame rate.
     */
    fun updateZoneScale(zone: ControlZoneId, scale: Float) {
        val current = profileStorage.activeProfile.value
        val clamped = scale.coerceIn(0.50f, 2.00f)
        val updated = current.copy(zoneScales = current.zoneScales + (zone to clamped))
        profileStorage.saveOrUpdateProfile(updated, persistImmediately = false)
    }

    /**
     * Updates global button & thumbstick scale together in memory at full frame rate.
     */
    fun updateAllControlsScale(scale: Float) {
        val current = profileStorage.activeProfile.value
        val clamped = scale.coerceIn(0.50f, 1.80f)
        val updated = current.copy(buttonScale = clamped, joystickScale = clamped)
        profileStorage.saveOrUpdateProfile(updated, persistImmediately = false)
    }

    /**
     * Updates joystick movement sensitivity (10%..300%) live in memory.
     */
    fun updateJoystickSensitivity(sensitivity: Float) {
        val current = profileStorage.activeProfile.value
        val clamped = sensitivity.coerceIn(0.10f, 3.00f)
        val updated = current.copy(leftStickConfig = current.leftStickConfig.copy(sensitivity = clamped))
        profileStorage.saveOrUpdateProfile(updated, persistImmediately = false)
    }

    /**
     * Updates camera rotation sensitivity (10%..400%) live in memory.
     */
    fun updateCameraSensitivity(sensitivity: Float) {
        val current = profileStorage.activeProfile.value
        val clamped = sensitivity.coerceIn(0.10f, 4.00f)
        val updated = current.copy(rightStickConfig = current.rightStickConfig.copy(sensitivity = clamped))
        profileStorage.saveOrUpdateProfile(updated, persistImmediately = false)
    }

    /**
     * Persists dragged/resized button changes once when the user finishes adjusting.
     */
    fun commitZoneDrag() {
        profileStorage.persistCurrentState()
        networkClient.syncProfile(profileStorage.activeProfile.value)
    }

    fun resetZoneOffsets() {
        updateActiveProfile { current ->
            val preset = ControllerProfile.builtInPresets().firstOrNull { it.id == current.id }
            current.copy(
                zoneOffsets = preset?.zoneOffsets ?: emptyMap(),
                zoneScales = preset?.zoneScales ?: emptyMap(),
                buttonScale = preset?.buttonScale ?: 1.0f,
                joystickScale = preset?.joystickScale ?: 1.0f,
            )
        }
    }

    fun toggleLayoutEditMode() {
        val nextMode = !_isLayoutEditMode.value
        _isLayoutEditMode.value = nextMode
        if (nextMode) {
            onControllerSnapshot(ControllerVisualSnapshot())
        } else {
            profileStorage.persistCurrentState()
            networkClient.syncProfile(profileStorage.activeProfile.value)
        }
    }

    fun setCustomizationSheetOpen(open: Boolean) {
        if (open) onControllerSnapshot(ControllerVisualSnapshot())
        _isCustomizationSheetOpen.value = open
    }

    override fun onCleared() {
        profileStorage.persistCurrentState()
        networkClient.stopDiscovery()
        networkClient.disconnect()
        super.onCleared()
    }
}
