package com.example.jadwal.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.jadwal.ui.theme.JadwalTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DayChipSemanticsTest {

    @get:Rule
    val rule = createComposeRule()

    private val days = listOf(
        homeDay("saturday", "Saturday", "Sa", LocalDate.of(2026, 11, 21)),
        homeDay("sunday", "Sunday", "Su", LocalDate.of(2026, 11, 22)),
        homeDay("monday", "Monday", "Mo", LocalDate.of(2026, 11, 23)),
        homeDay("tuesday", "Tuesday", "Tu", LocalDate.of(2026, 11, 24)),
        homeDay("wednesday", "Wednesday", "We", LocalDate.of(2026, 11, 25)),
        homeDay("thursday", "Thursday", "Th", LocalDate.of(2026, 11, 26)),
        homeDay("friday", "Friday", "Fr", LocalDate.of(2026, 11, 27), rest = true),
    )

    @Test
    fun allSevenChipsFitInSingleRow() {
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                Box(modifier = Modifier.width(360.dp)) {
                    WeekStrip(
                        days = days,
                        weekRangeLabel = "21–27 November 2026",
                        selectedIndex = 0,
                        onDaySelected = {},
                    )
                }
            }
        }

        val nodes = rule.onAllNodes(hasContentDescription("2026", substring = true))
            .fetchSemanticsNodes()
        assertEquals(7, nodes.size)
        val firstTop = nodes[0].boundsInRoot.top
        for (node in nodes) {
            assertEquals(firstTop, node.boundsInRoot.top)
        }
    }

    @Test
    fun sevenChipsAt280DpAndDoubleFontScale() {
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
                ) {
                    Box(modifier = Modifier.width(280.dp)) {
                        WeekStrip(
                            days = days,
                            weekRangeLabel = "21–27 November 2026",
                            selectedIndex = 0,
                            onDaySelected = {},
                        )
                    }
                }
            }
        }

        val chips = rule.onAllNodes(hasContentDescription("2026", substring = true))
            .fetchSemanticsNodes()
        assertEquals(7, chips.size)
        rule.onNodeWithText("Th", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("24", useUnmergedTree = true).assertExists()
    }

    @Test
    fun fridayIsRestDayAndDisabled() {
        var tapped = false
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                Box(modifier = Modifier.width(320.dp)) {
                    WeekStrip(
                        days = days,
                        weekRangeLabel = "21–27 November 2026",
                        selectedIndex = 0,
                        onDaySelected = { tapped = true },
                    )
                }
            }
        }

        rule.onNodeWithText("Fr", useUnmergedTree = true).assertExists()
        val friday = rule.onNodeWithContentDescription("rest day", substring = true)
        friday.assertIsNotEnabled()
        friday.performClick()
        assertEquals(false, tapped)
    }

    @Test
    fun todayAndSelectedAreAnnounced() {
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                Box(modifier = Modifier.width(320.dp)) {
                    WeekStrip(days, "21–27 November 2026", 0, {})
                }
            }
        }

        rule.onNodeWithContentDescription("today, selected", substring = true)
            .assertIsSelected()
    }

    @Test
    fun todayShortcutSelectsTodayWhenAnotherDayIsSelected() {
        var selected = 2
        rule.setContent {
            JadwalTheme(darkTheme = false) {
                Box(modifier = Modifier.width(360.dp)) {
                    WeekStrip(
                        days = days,
                        weekRangeLabel = "21–27 November 2026",
                        selectedIndex = selected,
                        onDaySelected = { selected = it },
                    )
                }
            }
        }

        rule.onNodeWithText("Today").performClick()
        assertEquals(0, selected)
    }

    private fun homeDay(
        key: String,
        label: String,
        abbreviation: String,
        date: LocalDate,
        rest: Boolean = false,
    ) = HomeDay(
        key = key,
        label = label,
        abbreviation = abbreviation,
        date = date,
        isToday = key == "saturday",
        isRestDay = rest,
    )
}
