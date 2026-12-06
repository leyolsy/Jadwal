package com.example.jadwal.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.jadwal.R

/** Display & headline font for period numbers, day numerals, and class subjects. */
val Alata = FontFamily(
    Font(R.font.alata_regular, FontWeight.Normal),
)

/** Primary UI sans font for titles, metadata, labels, and body copy. */
val InstrumentSans = FontFamily(
    Font(R.font.instrument_sans_regular, FontWeight.Normal),
    Font(R.font.instrument_sans_medium, FontWeight.Medium),
    Font(R.font.instrument_sans_semibold, FontWeight.SemiBold),
    Font(R.font.instrument_sans_bold, FontWeight.Bold),
)

/** Monospace font for tabular countdowns, remaining time, and numeric metrics. */
val SourceCodePro = FontFamily(
    Font(R.font.source_code_pro_medium, FontWeight.Medium),
    Font(R.font.source_code_pro_semibold, FontWeight.SemiBold),
)

/**
 * Typography tokens combining the enhanced daily-schedule scale (Alata,
 * Instrument Sans, Source Code Pro) with existing app text roles.
 */
object JadwalType {
    // --- Enhanced schedule design tokens ---
    val headlineSm = TextStyle(
        fontFamily = Alata,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
    )
    val headlineNumeral = TextStyle(
        fontFamily = Alata,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
    val titleLg = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    )
    val titleMd = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    )
    val titleSm = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
    )
    val bodyLg = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
    )
    val bodyMd = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
    )
    val bodySm = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    )
    val labelLg = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    )
    val labelMd = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    )
    val labelSm = TextStyle(
        fontFamily = InstrumentSans,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
    )
    val monoSm = TextStyle(
        fontFamily = SourceCodePro,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )

    // --- Existing app roles, updated to the new font families ---
    val microCapsBadge = TextStyle(
        fontFamily = InstrumentSans, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp,
    )
    val sectionHeader = TextStyle(
        fontFamily = InstrumentSans, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
    )
    val pill = TextStyle(
        fontFamily = InstrumentSans, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp, lineHeight = 1.3.em,
    )
    val meta = TextStyle(
        fontFamily = InstrumentSans, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp,
    )
    val monoMetric = monoSm
    val bodySmall = TextStyle(
        fontFamily = InstrumentSans, fontSize = 12.5.sp, fontWeight = FontWeight.Normal, lineHeight = 1.35.em,
    )
    val body = TextStyle(
        fontFamily = InstrumentSans, fontSize = 13.sp, fontWeight = FontWeight.Normal,
    )
    val tabularMeta = TextStyle(
        fontFamily = InstrumentSans, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )
    val fieldValue = TextStyle(
        fontFamily = InstrumentSans, fontSize = 15.sp, fontWeight = FontWeight.Normal,
    )
    val button = TextStyle(
        fontFamily = InstrumentSans, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
    )
    val cardTitle = TextStyle(
        fontFamily = InstrumentSans, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
    )
    val dialogTitle = TextStyle(
        fontFamily = InstrumentSans, fontSize = 18.sp, fontWeight = FontWeight.Bold,
    )
    /** The "Glance Rule" element: PeriodCard's subject. */
    val cardHeadline = headlineSm
    val editorialTitle = TextStyle(
        fontFamily = Alata, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal,
    )

    /** Intermediate sizes that recur across screens. */
    val micro = TextStyle(fontFamily = InstrumentSans, fontSize = 10.sp)
    val caption = TextStyle(fontFamily = InstrumentSans, fontSize = 10.5.sp)
    val metaLarge = TextStyle(fontFamily = InstrumentSans, fontSize = 11.5.sp)
    val body12 = TextStyle(fontFamily = InstrumentSans, fontSize = 12.sp)
    val body135 = TextStyle(fontFamily = InstrumentSans, fontSize = 13.5.sp)
    val label14 = TextStyle(fontFamily = InstrumentSans, fontSize = 14.sp)
    val action145 = TextStyle(fontFamily = InstrumentSans, fontSize = 14.5.sp)
    val title17 = TextStyle(fontFamily = InstrumentSans, fontSize = 17.sp)
    val display24 = TextStyle(
        fontFamily = Alata, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.2).sp,
    )

    /** Edit grid cells (sketch §3.5): period label, subject, classroom. */
    val gridPeriod = TextStyle(
        fontFamily = InstrumentSans, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp,
    )
    val gridSubject = TextStyle(
        fontFamily = InstrumentSans, fontSize = 12.sp, fontWeight = FontWeight.Bold,
    )
    val gridClassroom = TextStyle(
        fontFamily = InstrumentSans, fontSize = 10.5.sp, fontWeight = FontWeight.Medium,
    )

    /** Material's 15 default styles, re-based on Alata (display/headline) and Instrument Sans. */
    internal fun materialTypography(): Typography {
        val defaults = Typography()
        return Typography(
            displayLarge = defaults.displayLarge.copy(fontFamily = Alata),
            displayMedium = defaults.displayMedium.copy(fontFamily = Alata),
            displaySmall = defaults.displaySmall.copy(fontFamily = Alata),
            headlineLarge = defaults.headlineLarge.copy(fontFamily = Alata),
            headlineMedium = defaults.headlineMedium.copy(fontFamily = Alata),
            headlineSmall = defaults.headlineSmall.copy(fontFamily = Alata),
            titleLarge = defaults.titleLarge.copy(fontFamily = InstrumentSans),
            titleMedium = defaults.titleMedium.copy(fontFamily = InstrumentSans),
            titleSmall = defaults.titleSmall.copy(fontFamily = InstrumentSans),
            bodyLarge = defaults.bodyLarge.copy(fontFamily = InstrumentSans),
            bodyMedium = defaults.bodyMedium.copy(fontFamily = InstrumentSans),
            bodySmall = defaults.bodySmall.copy(fontFamily = InstrumentSans),
            labelLarge = defaults.labelLarge.copy(fontFamily = InstrumentSans),
            labelMedium = defaults.labelMedium.copy(fontFamily = InstrumentSans),
            labelSmall = defaults.labelSmall.copy(fontFamily = InstrumentSans),
        )
    }
}
