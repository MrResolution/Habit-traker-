package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.AvatarCatalog
import com.example.data.AvatarConfig
import com.example.ui.avatar.AvatarArt
import com.example.ui.avatar.AvatarEditorContent
import com.example.ui.avatar.AvatarEditorScreen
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
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [37])
class AvatarScreenshotTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun catalogFindsInstalledArt() {
        val catalog = AvatarArt.catalog(ApplicationProvider.getApplicationContext())
        assertTrue(catalog.isInstalled)
        assertEquals(
            AvatarCatalog(
                heads = 3, eyes = 2, brows = 2, mouths = 4, hairs = 8,
                facialHairs = 2, outfits = 6, headwears = 3, accessories = 4
            ),
            catalog
        )
    }

    @Test
    fun avatarGallery() {
        val configs = listOf(
            // The nine classic avatars, rebuilt from parts.
            AvatarConfig(head = 2, hair = 1, accessory = 3),
            AvatarConfig(head = 1, hair = 2, mouth = 2, hairColor = 1),
            AvatarConfig(head = 3, hair = 3, brows = 2, accessory = 4, hairColor = 2),
            AvatarConfig(head = 1, hair = 7, facialHair = 2, headwear = 1, outfit = 3),
            AvatarConfig(head = 2, hair = 4, outfit = 2),
            AvatarConfig(head = 1, hair = 5, facialHair = 1),
            AvatarConfig(head = 3, hair = 6, brows = 2, accessory = 3, skinTone = 5),
            AvatarConfig(head = 1, hair = 7, headwear = 2, mouth = 2, outfit = 4),
            AvatarConfig(head = 3, hair = 1, headwear = 3, accessory = 3),
            // Other colours and combinations.
            AvatarConfig(head = 2, eyes = 2, mouth = 3, hair = 8, accessory = 1, outfit = 6, skinTone = 7, outfitColor = 5, background = 3),
            AvatarConfig(head = 1, mouth = 4, hair = 0, facialHair = 1, accessory = 2, outfit = 5, skinTone = 1, hairColor = 4, outfitColor = 7, background = 2),
            AvatarConfig(head = 3, eyes = 2, mouth = 3, hair = 6, headwear = 1, outfit = 1, skinTone = 3, hairColor = 10, outfitColor = 3, background = 1)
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
                        configs.take(7).forEach { LayeredAvatar(it, Modifier.size(40.dp), highRes = false, animated = false) }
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
                    initial = AvatarConfig(head = 2, eyes = 2, hair = 6, outfit = 6, accessory = 1, hairColor = 2, outfitColor = 1),
                    onSave = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/avatar_editor.png")
    }

    /** On a real phone the editor must keep its buttons clear of the status and navigation bars. */
    private fun checkEditorFitsBetweenBars(file: String) {
        val statusBar = 40.dp
        val navigationBar = 32.dp
        lateinit var view: android.view.View
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            view = LocalView.current
            MyApplicationTheme(darkTheme = true) {
                AvatarEditorScreen(initial = AvatarConfig(hair = 2), onSave = {}, onDismiss = {})
            }
        }
        with(composeTestRule.density) {
            val bars = Insets.of(0, statusBar.roundToPx(), 0, navigationBar.roundToPx())
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.systemBars(), bars).build()
            composeTestRule.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(view, insets) }
        }
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.onRoot().captureRoboImage(filePath = file)

        val screen = composeTestRule.onRoot().getBoundsInRoot()
        val save = composeTestRule.onNodeWithTag("avatar_save").getBoundsInRoot()
        val randomize = composeTestRule.onNodeWithTag("avatar_randomize").getBoundsInRoot()
        assertTrue("Save ends at ${save.bottom} of ${screen.bottom}", save.bottom <= screen.bottom - navigationBar)
        assertTrue("Save is full height", save.bottom - save.top >= 48.dp)
        assertTrue("Top row starts at ${randomize.top}", randomize.top >= statusBar)
    }

    @Test
    fun editorFitsBetweenSystemBars() = checkEditorFitsBetweenBars("src/test/screenshots/avatar_editor_phone.png")

    @Test
    @Config(qualifiers = "w360dp-h600dp-xhdpi", sdk = [37])
    fun editorFitsOnSmallPhone() = checkEditorFitsBetweenBars("src/test/screenshots/avatar_editor_small_phone.png")
}
