package com.nexora.controller.data.repository

import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import com.nexora.controller.domain.model.NormalizedOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfileRepositoryAndCustomizationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `built in presets are named Layout 1 through Layout 6 and persist custom layouts cleanly`() {
        val file = tempFolder.newFile("profiles.json")
        file.delete()

        val storage1 = ProfileStorage(file)
        val presetNames = storage1.profiles.value.map { it.name }
        assertEquals(listOf("Layout 1", "Layout 2", "Layout 3", "Layout 4", "Layout 5", "Layout 6"), presetNames)
        assertFalse(presetNames.any { it.contains("Outlast", ignoreCase = true) || it.contains("GTA", ignoreCase = true) || it.contains("Racing", ignoreCase = true) })

        val custom = ControllerProfile(
            id = "custom-7",
            name = "Layout 7",
            gameTitle = "Custom layout",
            buttonScale = 1.25f,
            joystickScale = 1.15f,
            controlOpacity = 0.72f,
            handedness = HandednessLayout.LEFT_HANDED,
            zoneOffsets = mapOf(ControlZoneId.BUTTON_A to NormalizedOffset(-0.08f, 0.05f)),
            customKeyMappings = mapOf("A" to "E", "B" to "SPACE"),
        )
        storage1.saveOrUpdateProfile(custom)
        storage1.selectProfile("custom-7")

        val storage2 = ProfileStorage(file)
        assertEquals("custom-7", storage2.activeProfile.value.id)
        assertEquals(1.25f, storage2.activeProfile.value.buttonScale, 0.001f)
        assertEquals(0.72f, storage2.activeProfile.value.controlOpacity, 0.001f)
        assertEquals(HandednessLayout.LEFT_HANDED, storage2.activeProfile.value.handedness)
        assertEquals("SPACE", storage2.activeProfile.value.customKeyMappings["B"])
    }
}
