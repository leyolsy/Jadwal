package com.example.jadwal.ui.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.jadwal.ui.theme.JadwalTheme
import com.example.jadwal.update.AppRelease
import com.example.jadwal.update.DeviceArch
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdateDialogTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun idleModeShowsChangelogTrustLineAndActions() {
        render(idleState())

        rule.onNodeWithText("UPDATE AVAILABLE").assertExists()
        rule.onNodeWithText("Jadwal v2.10.9").assertExists()
        rule.onNodeWithText("Automatic notification clear").assertExists()
        rule.onNodeWithText("Fast widget loading").assertExists()
        rule.onNodeWithText(
            "Safe update: All saved timetables, widgets, and settings will remain untouched.",
        ).assertExists()
        rule.onNodeWithText("Download Update (64-bit APK)").assertExists()
        rule.onNodeWithText("Download alternate (32-bit APK)").assertExists()
        rule.onNodeWithText("Later").assertExists()
    }

    @Test
    fun releaseWithoutCompatibleAssetOffersReleasePage() {
        render(idleState(), appRelease = release.copy(arm64Url = null, arm32Url = null))
        rule.onNodeWithText("No compatible APK in this release.").assertExists()
        rule.onNodeWithText("Release page").assertExists()
        rule.onNodeWithText("Download Update (64-bit APK)").assertDoesNotExist()
    }

    @Test
    fun downloadingModeShowsPercentageBytesAndControls() {
        render(downloadingState())

        rule.onNodeWithText("Downloading update (64-BIT)...").assertExists()
        rule.onNodeWithText("42%").assertExists()
        rule.onNodeWithText("10.0 MB / 20.0 MB").assertExists()
        rule.onNodeWithText("Background").assertExists()
        rule.onNodeWithText("Cancel").assertExists()
    }

    @Test
    fun downloadedModeShowsInstallAndFollowUpActions() {
        render(downloadedState())

        rule.onNodeWithText("Update downloaded and ready").assertExists()
        rule.onNodeWithText("Install Update Now").assertExists()
        rule.onNodeWithText("Re-download").assertExists()
        rule.onNodeWithText("Done").assertExists()
    }

    @Test
    fun permissionModeShowsInstallGate() {
        render(idleState(canInstall = false))

        rule.onNodeWithText("Permission Required for Install").assertExists()
        rule.onNodeWithText("Enable in Settings").assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun idleAt320FontScale2HasNoHorizontalOverflow() {
        render(idleState(), widthDp = 320, heightDp = 640, fontScale = 2f)
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun downloadingAt320FontScale2HasNoHorizontalOverflow() {
        render(downloadingState(), widthDp = 320, heightDp = 640, fontScale = 2f)
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun downloadedAt320FontScale2HasNoHorizontalOverflow() {
        render(downloadedState(), widthDp = 320, heightDp = 640, fontScale = 2f)
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun permissionAt320FontScale2HasNoHorizontalOverflow() {
        render(idleState(canInstall = false), widthDp = 320, heightDp = 640, fontScale = 2f)
        assertNoHorizontalOverflow()
    }

    @Test
    fun bytesFormattingMatchesSource() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("0 B", formatBytes(-1))
        assertEquals("0.5 KB", formatBytes(512))
        assertEquals("10.0 MB", formatBytes(10L * 1024 * 1024))
    }

    @Test
    fun titleRendersInLightTheme() {
        render(idleState(), dark = false)
        rule.onNodeWithText("Jadwal v2.10.9").assertIsDisplayed()
    }

    @Test
    fun titleRendersInDarkTheme() {
        render(idleState(), dark = true)
        rule.onNodeWithText("Jadwal v2.10.9").assertIsDisplayed()
    }

    private fun render(
        state: UpdateDialogState,
        dark: Boolean = false,
        widthDp: Int? = null,
        heightDp: Int? = null,
        fontScale: Float = 1f,
        appRelease: AppRelease = release,
    ) {
        rule.setContent {
            JadwalTheme(darkTheme = dark) {
                val content: @Composable () -> Unit = {
                    UpdateDialogContent(
                        release = appRelease,
                        state = state,
                        onDownload = {},
                        onCancel = {},
                        onBackground = {},
                        onInstall = {},
                        onEnableSettings = {},
                        onOpenRelease = {},
                        onDismiss = {},
                    )
                }
                if (widthDp != null && heightDp != null) {
                    CompositionLocalProvider(
                        LocalDensity provides Density(1f, fontScale),
                    ) {
                        Box(modifier = Modifier.width(widthDp.dp).height(heightDp.dp)) {
                            content()
                        }
                    }
                } else {
                    content()
                }
            }
        }
        rule.waitForIdle()
    }

    private fun assertNoHorizontalOverflow() {
        val root = rule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        val bounds = root.boundsInRoot
        val offenders = mutableListOf<String>()

        fun walk(node: SemanticsNode) {
            val nodeBounds = node.boundsInRoot
            if (nodeBounds.left < bounds.left - 1f || nodeBounds.right > bounds.right + 1f) {
                offenders += "${node.config} -> $nodeBounds (root $bounds)"
            }
            node.children.forEach(::walk)
        }
        walk(root)

        assertTrue(
            "Horizontal overflow at ${bounds.width.toInt()}dp:\n" +
                offenders.joinToString("\n"),
            offenders.isEmpty(),
        )
    }

    private fun idleState(canInstall: Boolean = true) = UpdateDialogState(
        arch = DeviceArch.Arm64,
        canInstall = canInstall,
        isDownloading = false,
        isInstalling = false,
        progress = 0f,
        receivedBytes = 0,
        totalBytes = 0,
        error = null,
        downloadedFile = null,
        activeArch = DeviceArch.Arm64,
    )

    private fun downloadingState() = idleState().copy(
        isDownloading = true,
        progress = 0.425f,
        receivedBytes = 10L * 1024 * 1024,
        totalBytes = 20L * 1024 * 1024,
    )

    private fun downloadedState() = idleState().copy(
        downloadedFile = File("/tmp/jadwal-v2.10.9-64-bit.apk"),
    )

    private companion object {
        val release = AppRelease(
            tagName = "v2.10.9",
            releaseName = "v2.10.9 Release",
            changelogBullets = listOf(
                "Automatic notification clear",
                "Fast widget loading",
            ),
            htmlUrl = "https://github.com/leyolsy/Jadwal/releases",
            arm64Url = "https://github.com/test/arm64.apk",
            arm32Url = "https://github.com/test/arm32.apk",
            fallbackApkUrl = null,
            isNewer = true,
            currentVersion = "2.10.8",
        )
    }
}
