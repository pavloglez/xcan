package com.pavloglez.xcan.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pavloglez.xcan.core.ui.R

val SpaceMonoFamily = FontFamily(
    Font(R.font.space_mono_regular, FontWeight.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold)
)

object TelemetryType {
    private const val TABULAR_FEATURES = "tnum"

    val DisplayHero = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val HeadlineXl = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val HeadlineXlMobile = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.03).em,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val HeadlineLg = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val HeadlineMd = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.01).em,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val BodyLg = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val BodyMd = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val BodySm = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val LabelLg = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.04.em,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val LabelMd = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.04.em,
        fontFeatureSettings = TABULAR_FEATURES
    )

    val LabelSm = TextStyle(
        fontFamily = SpaceMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.04.em,
        fontFeatureSettings = TABULAR_FEATURES
    )
}

val Typography = Typography(
    displayLarge = TelemetryType.DisplayHero,
    displayMedium = TelemetryType.HeadlineXl,
    displaySmall = TelemetryType.HeadlineXlMobile,
    headlineLarge = TelemetryType.HeadlineXlMobile,
    headlineMedium = TelemetryType.HeadlineLg,
    headlineSmall = TelemetryType.HeadlineMd,
    titleLarge = TelemetryType.HeadlineMd,
    titleMedium = TelemetryType.LabelLg,
    titleSmall = TelemetryType.LabelMd,
    bodyLarge = TelemetryType.BodyLg,
    bodyMedium = TelemetryType.BodyMd,
    bodySmall = TelemetryType.BodySm,
    labelLarge = TelemetryType.LabelLg,
    labelMedium = TelemetryType.LabelMd,
    labelSmall = TelemetryType.LabelSm
)
