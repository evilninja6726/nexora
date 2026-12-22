package com.nexora.controller.data.repository

import com.nexora.controller.domain.model.ControlZoneId
import com.nexora.controller.domain.model.ControllerProfile
import com.nexora.controller.domain.model.HandednessLayout
import com.nexora.controller.domain.model.NormalizedOffset
import com.nexora.controller.domain.model.RightLookMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfileRepositoryAndCustomizationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `built in presets contain exactly Layout 1 through Layout 4 and support copying from any layout`() {
        val file = tempFolder.newFile("profiles.json")
        file.delete()

        val storage1 = ProfileStorage(file)
        val presetNames = storage1.profiles.value.map { it.name }
        assertEquals(listOf("Recommended", "Layout 1", "Layout 2", "Layout 3", "Layout 4"), presetNames)
        assertEquals("recommended", storage1.activeProfile.value.id)
        assertFalse(presetNames.any { it == "Layout 5" || it == "Layout 6" })

        // Customize Layout 2 (Touch-Screen Camera) and then copy from Layout 2 into a new Layout 5
        val layout2Customized = storage1.profiles.value.first { it.id == "layout-2" }.copy(
            zoneOffsets = mapOf(ControlZoneId.BUTTON_A to NormalizedOffset(-0.10f, -0.12f)),
            zoneScales = mapOf(ControlZoneId.BUTTON_A to 1.45f),
            handedness = HandednessLayout.LEFT_HANDED,
        )
        storage1.saveOrUpdateProfile(layout2Customized)

        val copiedLayout = layout2Customized.copy(
            id = "custom-5",
            name = "Layout 5",
            gameTitle = "Copied from Layout 2",
        )
        storage1.saveOrUpdateProfile(copiedLayout)
        storage1.selectProfile("custom-5")

        val storage2 = ProfileStorage(file)
        assertEquals("custom-5", storage2.activeProfile.value.id)
        assertEquals(RightLookMode.TOUCH_SWIPE, storage2.activeProfile.value.rightLookMode)
        assertEquals(1.45f, storage2.activeProfile.value.zoneScales[ControlZoneId.BUTTON_A] ?: 0f, 0.001f)
        assertEquals(-0.10f, storage2.activeProfile.value.zoneOffsets[ControlZoneId.BUTTON_A]?.dx ?: 0f, 0.001f)
        assertEquals(HandednessLayout.LEFT_HANDED, storage2.activeProfile.value.handedness)
    }
}
