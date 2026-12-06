package com.example.jadwal.ui.setup

import android.content.ClipboardManager
import android.content.Context
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.jadwal.ui.theme.JadwalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhotoAlignmentSheetTest {

    @get:Rule
    val rule = createComposeRule()

    // 1x1 transparent PNG.
    private val png = Base64.decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAACklEQVR4nGMAAQAABQAB" +
            "DQottAAAAABJRU5ErkJggg==",
        Base64.DEFAULT,
    )

    private fun render(
        installed: Set<String> = setOf("Gemini", "Claude"),
        onShared: (String) -> Unit = {},
        onShare: (String, String?, ByteArray) -> Boolean = { _, _, _ -> true },
    ) {
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                PhotoAlignmentSheet(
                    imageBytes = png,
                    installedAssistants = installed,
                    onDismiss = {},
                    onShared = onShared,
                    onShare = onShare,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `renders sheet chrome and assistant targets`() {
        render()

        rule.onNodeWithText("Align Timetable Photo").assertIsDisplayed()
        rule.onNodeWithText("Ensure columns are upright and readable").assertIsDisplayed()
        rule.onNodeWithText("0°").assertIsDisplayed()
        rule.onNodeWithText("Grid").assertIsDisplayed()
        rule.onNodeWithText("Reset").assertIsDisplayed()
        rule.onNodeWithText("Level & straight").assertIsDisplayed()
        rule.onNodeWithText("All days visible").assertIsDisplayed()
        rule.onNodeWithText("Clear lighting").assertIsDisplayed()
        rule.onNodeWithText("Gemini").assertExists()
        rule.onNodeWithText("ChatGPT").assertExists()
        rule.onNodeWithText("Claude").assertExists()
        rule.onNodeWithText("More").assertExists()
    }

    @Test
    fun `rotates image label and resets`() {
        render()

        rule.onNodeWithText("0°").performClick()
        rule.onNodeWithText("90°").assertIsDisplayed()

        rule.onNodeWithText("90°").performClick()
        rule.onNodeWithText("180°").assertIsDisplayed()

        rule.onNodeWithText("Reset").performClick()
        rule.onNodeWithText("0°").assertIsDisplayed()
    }

    @Test
    fun `grid toggle flips its description`() {
        render()

        rule.onNodeWithContentDescription("Hide grid").assertIsDisplayed()
        rule.onNodeWithText("Grid").performClick()
        rule.onNodeWithContentDescription("Show alignment grid").assertIsDisplayed()
    }

    @Test
    fun `sharing copies the prompt and reports the target`() {
        var sharedWith: String? = null
        var sharedBytes = 0
        render(onShared = { sharedWith = it }, onShare = { _, _, bytes ->
            sharedBytes = bytes.size
            true
        })

        rule.onNodeWithText("ChatGPT").performScrollTo().performClick()
        rule.waitUntil(5_000) { sharedWith != null }

        assertEquals("ChatGPT", sharedWith)
        assertTrue("expected JPEG bytes", sharedBytes > 0)

        val clipboard = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(ClipboardManager::class.java)
        assertEquals(
            TIMETABLE_PROMPT,
            clipboard.primaryClip?.getItemAt(0)?.text?.toString(),
        )
    }
}
