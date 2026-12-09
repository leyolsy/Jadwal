package com.example.jadwal.ui.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import com.example.jadwal.domain.TimetableJson
import com.example.jadwal.ui.theme.JadwalTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SetupOverflowTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun welcomeAt320x640Font14HasNoHorizontalOverflow() {
        render(320, 640, 1.4f, SetupUiState())
        assertNoHorizontalOverflow()
        rule.onNodeWithText("Plan. Track. Stay on Time.").assertIsDisplayed()
        rule.onNodeWithText("Start with Schedule Photo").assertIsDisplayed()
        rule.onNodeWithText("Try Demo Schedule").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun welcomeAt320x800Font12HasNoHorizontalOverflow() {
        render(320, 800, 1.2f, SetupUiState(), darkTheme = true)
        assertNoHorizontalOverflow()
        rule.onNodeWithText("Plan. Track. Stay on Time.").assertIsDisplayed()
        rule.onNodeWithText("Start with Schedule Photo").assertIsDisplayed()
        rule.onNodeWithText("Try Demo Schedule").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun stepOneAt320x640Font14HasNoHorizontalOverflow() {
        render(320, 640, 1.4f, stepOne())
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun stepOneAt320x800Font12HasNoHorizontalOverflow() {
        render(320, 800, 1.2f, stepOne())
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun stepTwoAt320x640Font14HasNoHorizontalOverflow() {
        render(320, 640, 1.4f, stepTwo())
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun stepTwoAt320x800Font12HasNoHorizontalOverflow() {
        render(320, 800, 1.2f, stepTwo())
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun stepThreeAt320x640Font14HasNoHorizontalOverflow() {
        render(320, 640, 1.4f, stepThree())
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun stepThreeAt320x800Font12HasNoHorizontalOverflow() {
        render(320, 800, 1.2f, stepThree())
        assertNoHorizontalOverflow()
    }

    private fun render(
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
        state: SetupUiState,
        darkTheme: Boolean = false,
    ) {
        rule.setContent {
            JadwalTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f, fontScale),
                ) {
                    Box(modifier = Modifier.width(widthDp.dp).height(heightDp.dp)) {
                        SetupContent(state = state, actions = SetupActions())
                    }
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

    private fun stepOne() = SetupUiState(
        step = SetupStep.One,
        stepOneExpanded = true,
    )

    private fun stepTwo() = SetupUiState(
        step = SetupStep.Two,
        stepOneComplete = true,
        stepOneExpanded = false,
        parsed = sampleTimetable,
        rawText = TimetableJson.write(sampleTimetable),
        showManualEditor = true,
    )

    private fun stepThree() = SetupUiState(
        step = SetupStep.Three,
        stepOneComplete = true,
        stepOneExpanded = false,
        parsed = sampleTimetable,
    )
}
