package com.example.jadwal.ui.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.Period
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
class EditGridOverflowTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun gridAt320x640Font14HasNoHorizontalOverflow() {
        render(320, 640, 1.4f, fifteenPeriods(), showDiscard = false)

        for (period in 1..15) {
            assertTrue(
                "Missing header P$period",
                rule.onAllNodesWithText("P$period", useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty(),
            )
        }
        rule.onNodeWithText("Save").assertIsDisplayed()
        assertNoHorizontalOverflow()
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun discardDialogAt320x800Font12HasNoHorizontalOverflow() {
        render(
            320,
            800,
            1.2f,
            fifteenPeriods().copy(hasChanges = true),
            showDiscard = true,
        )

        rule.onNodeWithText("Unsaved Changes").assertIsDisplayed()
        assertNoHorizontalOverflow()
    }

    @Test
    fun periodSheetSavesTheImportedClassroom() {
        val period = Period(
            periodNumber = 1,
            subject = "HAD",
            classroom = "Lab A",
            start = requireNotNull(MinuteOfDay.parse("08:00")),
            end = requireNotNull(MinuteOfDay.parse("09:00")),
        )
        var savedClassroom: String? = null
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                PeriodEditSheet(
                    day = DayKey.MONDAY,
                    periodNumber = 1,
                    existing = period,
                    onSave = { _, classroom, _, _ -> savedClassroom = classroom },
                    onDismiss = {},
                )
            }
        }
        rule.onNodeWithText("Lab A").assertIsDisplayed()
        rule.onNodeWithText("Save").performScrollTo().performClick()
        rule.runOnIdle { assertEquals("Lab A", savedClassroom) }
    }

    private fun render(
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
        state: EditTimetableUiState,
        showDiscard: Boolean,
    ) {
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f, fontScale),
                ) {
                    Box(modifier = Modifier.width(widthDp.dp).height(heightDp.dp)) {
                        EditTimetableScreen(
                            state = state,
                            actions = EditActions(),
                            showDiscardDialog = showDiscard,
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun assertNoHorizontalOverflow() {
        val roots = rule.onAllNodes(isRoot(), useUnmergedTree = true)
            .fetchSemanticsNodes()
        val offenders = mutableListOf<String>()

        roots.forEach { root ->
            val bounds = root.boundsInRoot

            fun walk(node: SemanticsNode) {
                val nodeBounds = node.boundsInRoot
                if (nodeBounds.left < bounds.left - 1f || nodeBounds.right > bounds.right + 1f) {
                    offenders += "${node.config} -> $nodeBounds (root $bounds)"
                }
                // The grid is horizontally scrollable by design; only the frame is checked.
                val scrollable = node.config
                    .getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null
                if (!scrollable) node.children.forEach(::walk)
            }

            walk(root)
        }

        assertTrue(
            "Horizontal overflow:\n" + offenders.joinToString("\n"),
            offenders.isEmpty(),
        )
    }

    private fun fifteenPeriods(): EditTimetableUiState {
        val filled = Period(
            periodNumber = 2,
            subject = "MATHEMATICS",
            classroom = "CL 4",
            start = requireNotNull(MinuteOfDay.parse("8:05 AM")),
            end = requireNotNull(MinuteOfDay.parse("8:50 AM")),
        )
        return EditTimetableUiState(
            teacher = "A. Teacher",
            periodCount = 15,
            days = DayKey.entries.associateWith { day ->
                if (day == DayKey.SATURDAY) listOf(filled) else emptyList()
            },
        )
    }
}
