package com.nexora.controller.data.repository

import com.nexora.controller.domain.model.ControllerProfile
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class ProfileStorage(private val storageFile: File) {
    val profiles: StateFlow<List<ControllerProfile>>
        get() = TODO("RED: implement ProfileStorage.profiles")

    val activeProfile: StateFlow<ControllerProfile>
        get() = TODO("RED: implement ProfileStorage.activeProfile")

    fun selectProfile(profileId: String) {
        TODO("RED: implement ProfileStorage.selectProfile")
    }

    fun saveOrUpdateProfile(profile: ControllerProfile) {
        TODO("RED: implement ProfileStorage.saveOrUpdateProfile")
    }

    fun deleteProfile(profileId: String) {
        TODO("RED: implement ProfileStorage.deleteProfile")
    }
}
