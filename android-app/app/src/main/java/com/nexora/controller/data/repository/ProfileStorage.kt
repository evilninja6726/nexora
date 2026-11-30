package com.nexora.controller.data.repository

import com.nexora.controller.domain.model.ControllerProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class StoredProfileBundle(
    val activeProfileId: String,
    val profiles: List<ControllerProfile>,
)

class ProfileStorage(private val storageFile: File) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _profiles: MutableStateFlow<List<ControllerProfile>>
    val profiles: StateFlow<List<ControllerProfile>>

    private val _activeProfile: MutableStateFlow<ControllerProfile>
    val activeProfile: StateFlow<ControllerProfile>

    init {
        val loaded = loadFromDisk()
        _profiles = MutableStateFlow(loaded.profiles)
        profiles = _profiles.asStateFlow()

        val initialActive = loaded.profiles.firstOrNull { it.id == loaded.activeProfileId }
            ?: loaded.profiles.first()
        _activeProfile = MutableStateFlow(initialActive)
        activeProfile = _activeProfile.asStateFlow()
    }

    @Synchronized
    fun selectProfile(profileId: String) {
        val match = _profiles.value.firstOrNull { it.id == profileId } ?: return
        _activeProfile.value = match
        persist()
    }

    @Synchronized
    fun saveOrUpdateProfile(profile: ControllerProfile) {
        val current = _profiles.value.toMutableList()
        val idx = current.indexOfFirst { it.id == profile.id }
        if (idx >= 0) {
            current[idx] = profile
        } else {
            current.add(profile)
        }
        _profiles.value = current
        if (_activeProfile.value.id == profile.id) {
            _activeProfile.value = profile
        }
        persist()
    }

    @Synchronized
    fun deleteProfile(profileId: String) {
        // Protect built-in presets from accidental deletion
        if (ControllerProfile.builtInPresets().any { it.id == profileId }) return
        val updated = _profiles.value.filterNot { it.id == profileId }
        if (updated.isEmpty()) return
        _profiles.value = updated
        if (_activeProfile.value.id == profileId) {
            _activeProfile.value = updated.first()
        }
        persist()
    }

    private fun loadFromDisk(): StoredProfileBundle {
        val defaults = ControllerProfile.builtInPresets()
        if (!storageFile.exists()) {
            return StoredProfileBundle(activeProfileId = "outlast-2", profiles = defaults)
        }
        return runCatching {
            val parsed = json.decodeFromString<StoredProfileBundle>(storageFile.readText())
            val merged = LinkedHashMap<String, ControllerProfile>()
            for (preset in defaults) merged[preset.id] = preset
            for (saved in parsed.profiles) merged[saved.id] = saved
            StoredProfileBundle(
                activeProfileId = parsed.activeProfileId,
                profiles = merged.values.toList(),
            )
        }.getOrElse {
            StoredProfileBundle(activeProfileId = "outlast-2", profiles = defaults)
        }
    }

    private fun persist() {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tmp.writeText(
                json.encodeToString(
                    StoredProfileBundle(
                        activeProfileId = _activeProfile.value.id,
                        profiles = _profiles.value,
                    )
                )
            )
            tmp.renameTo(storageFile)
        }
    }
}
