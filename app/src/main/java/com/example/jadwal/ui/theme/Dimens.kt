package com.example.jadwal.ui.theme

import androidx.compose.ui.unit.dp

/** Spacing, corner radii and stroke widths from plan §2.3. */
object Dimens {
    object Space {
        val xxs = 2.dp
        val xs = 4.dp
        val xsPlus = 6.dp
        val sm = 8.dp
        val smPlus = 10.dp
        val md = 12.dp
        val mdPlus = 14.dp
        val base = 16.dp
        val lg = 20.dp
        val xl = 24.dp
        val xxl = 32.dp
        val xxxl = 48.dp
    }

    object Radius {
        val handle = 2.dp
        val progressClip = 4.dp
        val chip = 8.dp
        val badge = 8.dp
        val input = 10.dp
        val card = 12.dp
        val scheduleCard = 16.dp
        val weekStrip = 16.dp
        val sheet = 16.dp
        val dialog = 18.dp
        val pill = 20.dp
        val updateDialog = 24.dp
    }

    object Stroke {
        val hairline = 0.5.dp
        val subtle = 0.8.dp
        val thin = 1.dp
        val regular = 1.2.dp
        val medium = 1.5.dp
        val thick = 2.dp
        val heavy = 2.2.dp
        val extraHeavy = 2.5.dp
    }

    /** Fixed element sizes used by the Home and Setup screens (sketch §3). */
    object Size {
        val hairline = 1.dp
        val statusDot = 8.dp
        val indicatorDot = 6.dp
        val breathDot = 6.dp
        val breathBlurMin = 2.dp
        val breathBlurMax = 6.dp
        val cardNumeral = 36.dp
        val cardPaddingH = 16.dp
        val cardPaddingV = 16.dp
        val cardGap = 12.dp
        val sheenHeight = 2.dp
        val dayChipMinHeight = 56.dp
        val toolbar = 56.dp
        val emptyIconWell = 64.dp
        val sheetHandleWidth = 36.dp
        val sheetHandleHeight = 4.dp
        val progressHeight = 6.dp
        val wavyProgressHeight = 16.dp
        val stepChip = 26.dp
        val progressCircle = 22.dp
        val iconWell32 = 32.dp
        val iconWell36 = 36.dp
        val iconWell38 = 38.dp
        val iconWell40 = 40.dp
        val iconWell42 = 42.dp
        val touchTarget = 44.dp
        val button = 48.dp
        val buttonPrimary = 50.dp
        val brandTile = 48.dp
        val shareTileMinHeight = 64.dp
        val viewfinderMin = 180.dp
        val viewfinderMax = 270.dp
        val slotPreviewMaxHeight = 180.dp
        val gridTick = 22.dp
        val swatchRing = 34.dp
        val badgeMaxWidth = 120.dp

        // UpdateDialog (sketch §3.7): 44 dp icon well, 480 dp cap, 200 dp changelog.
        val updateDialogMaxWidth = 480.dp
        val updateIconWell = 44.dp
        val updateChangelogMaxHeight = 200.dp

        // PeriodCard / Home app bar
        val tinyDot = 6.dp
        val classroomChipPadH = 8.dp
        val classroomChipPadV = 2.dp
        val badgePadVSmall = 4.dp
        val toggleRing = 36.dp
        val waveAmplitude = 3.2.dp
        val waveWavelength = 22.dp
        val waveStroke = 2.8.dp
        val waveTrackStroke = 2.2.dp
        val wavePlayheadRadius = 4.dp
        val viewfinderPad = 16.dp
        val viewfinderTick = 22.dp
        val terminalSize = 18.dp
        val shareIcon = 20.dp
        val dotMedium = 10.dp
        val dotLarge = 18.dp
        val appBarDot = 8.dp

        // Setup
        val brandHeader = 44.dp
        val brandWelcome = 48.dp
        val brandGlyph = 24.dp
        val brandGlyphLarge = 26.dp
        val sheetTileIcon = 44.dp
        val dialogIcon = 40.dp
        val collapsedIcon = 30.dp
        val collapseBadgePadH = 5.dp
        val collapseBadgePadV = 2.dp
    }

    /** Edit grid metrics (sketch §3.5). */
    object Grid {
        val dayGutter = 44.dp
        val periodColumn = 70.dp
        val cellHeight = 52.dp
        val cellInset = 2.dp
        val headerHeight = 48.dp
        val addTileWidth = 32.dp
        val addTileHeight = 28.dp
        val addTileGap = 4.dp
        val reorderTarget = 48.dp
        val dashLength = 4.dp
        val dashGap = 3.dp
    }

    /** Icon sizes as they appear in the source (11–30 dp). */
    object Icon {
        val xs = 11.dp
        val sm = 12.dp
        val smPlus = 13.dp
        val md = 14.dp
        val mdPlus = 15.dp
        val base = 16.dp
        val basePlus = 17.dp
        val lg = 18.dp
        val lgPlus = 19.dp
        val xl = 20.dp
        val xxl = 22.dp
        val xxxl = 24.dp
        val huge = 26.dp
        val hugePlus = 30.dp
    }

    /** The four elevations allowed by the No-Shadow Rule (sketch §2.3). */
    object Elevation {
        val snackbar = 4.dp
        val menu = 3.dp
    }
}
