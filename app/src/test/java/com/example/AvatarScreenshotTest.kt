package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AvatarConfig
import com.example.ui.avatar.AvatarArt
import com.example.ui.avatar.AvatarEditorContent
import com.example.ui.avatar.LayeredAvatar
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class AvatarScreenshotTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun catalogFindsInstalledArt() {
        val catalog = AvatarArt.catalog(ApplicationProvider.getApplicationContext())
        assertTrue(catalog.isInstalled)
        assertEquals(4, catalog.heads)
        assertEquals(6, catalog.eyes)
        assertEquals(6, catalog.mouths)
        assertEquals(10, catalog.hairs)
        assertEquals(4, catalog.facialHairs)
        assertEquals(8, catalog.outfits)
        assertEquals(6, catalog.accessories)
    }

    @Test
    fun avatarGallery() {
        val configs = listOf(
            AvatarConfig(head = 1, eyes = 1, hair = 1, outfit = 1, skinTone = 2, hairColor = 1),
            AvatarConfig(head = 2, eyes = 3, brows = 2, mouth = 2, hair = 6, outfit = 4, accessory = 1, skinTone = 0, hairColor = 4, outfitColor = 1, background = 1),
            AvatarConfig(head = 3, eyes = 2, brows = 3, mouth = 5, hair = 3, outfit = 3, accessory = 3, skinTone = 5, hairColor = 0, outfitColor = 2, background = 2),
            AvatarConfig(head = 4, eyes = 4, brows = 4, mouth = 6, hair = 7, outfit = 5, skinTone = 1, hairColor = 5, outfitColor = 6, background = 4),
            AvatarConfig(head = 1, eyes = 5, mouth = 3, hair = 2, facialHair = 2, outfit = 6, accessory = 2, skinTone = 3, hairColor = 0, outfitColor = 7, background = 3),
            AvatarConfig(head = 3, eyes = 6, mouth = 6, hair = 0, facialHair = 4, outfit = 4, accessory = 5, skinTone = 5, outfitColor = 8, background = 2)
        )
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MyApplicationTheme {
                Column(
                    Modifier.background(Color.White).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    configs.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { LayeredAvatar(it, Modifier.size(110.dp), animated = false) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Header and leaderboard sizes use the low-res layers.
                        configs.forEach { LayeredAvatar(it, Modifier.size(40.dp), highRes = false, animated = false) }
                    }
                }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/avatar_gallery.png")
    }

    @Test
    fun avatarEditor() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MyApplicationTheme {
                AvatarEditorContent(
                    initial = AvatarConfig(head = 2, eyes = 3, hair = 9, outfit = 8, accessory = 1, skinTone = 3, hairColor = 3, outfitColor = 3),
                    onSave = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/avatar_editor.png")
    }
}
