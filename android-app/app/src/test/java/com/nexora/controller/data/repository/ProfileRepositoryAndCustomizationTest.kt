package com.nexora.controller.data.repository

import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import com.nexora.controller.domain.model.NormalizedOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfileRepositoryAndCustomizationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `persists custom controller layouts sizes opacity handedness and keyboard mappings across restarts`() {
        val file = tempFolder.newFile("profiles.json")
        file.delete()

        val storage1 = ProfileStorage(file)
        assertTrue("Built-in presets must include Outlast 2", storage1.profiles.value.any { it.id == "outlast-2" })

        val custom = ControllerProfile(
            id = "elden-custom",
            name = "Souls Custom",
            gameTitle = "Elden Ring",
            buttonScale = 1.25f,
            joystickScale = 1.15f,
            controlOpacity = 0.72f,
            handedness = HandednessLayout.LEFT_HANDED,
            zoneOffsets = mapOf(ControlZoneId.ABXY_CLUSTER to NormalizedOffset(-0.04f, 0.03f)),
            customKeyMappings = mapOf("A" to "E", "B" to "SPACE"),
        )
        storage1.saveOrUpdateProfile(custom)
        storage1.selectProfile("elden-custom")

        // Reload from disk in fresh instance
        val storage2 = ProfileStorage(file)
        assertEquals("elden-custom", storage2.activeProfile.value.id)
        assertEquals(1.25f, storage2.activeProfile.value.buttonScale, 0.001f)
        assertEquals(0.72f, storage2.activeProfile.value.controlOpacity, 0.001f)
        assertEquals(HandednessLayout.LEFT_HANDED, storage2.activeProfile.value.handedness)
        assertEquals("SPACE", storage2.activeProfile.value.customKeyMappings["B"])
    }
}
