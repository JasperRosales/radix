package com.reqtree.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

object Fonts {
    /** Source Serif 4: the sober serif of official letterheads, for titles and names. */
    val Serif = FontFamily(
        Font("fonts/SourceSerif4-600.ttf", FontWeight.SemiBold),
        Font("fonts/SourceSerif4-700.ttf", FontWeight.Bold),
    )

    /** Schibsted Grotesk: a sturdy grotesk for everything you read and click. */
    val Sans = FontFamily(
        Font("fonts/SchibstedGrotesk-400.ttf", FontWeight.Normal),
        Font("fonts/SchibstedGrotesk-500.ttf", FontWeight.Medium),
        Font("fonts/SchibstedGrotesk-600.ttf", FontWeight.SemiBold),
        Font("fonts/SchibstedGrotesk-700.ttf", FontWeight.Bold),
        Font("fonts/SchibstedGrotesk-800.ttf", FontWeight.ExtraBold),
    )
}

/** A classic scale: 12 · 13 · 14 · 16 · 18 · 22 · 28 · 36 · 48. */
object Type {
    val Display = TextStyle(fontFamily = Fonts.Serif, fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 52.sp, letterSpacing = (-0.01).em)
    val H1 = TextStyle(fontFamily = Fonts.Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.005).em)
    val H2 = TextStyle(fontFamily = Fonts.Serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp)
    val H3 = TextStyle(fontFamily = Fonts.Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp)
    val Title = TextStyle(fontFamily = Fonts.Sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
    val Body = TextStyle(fontFamily = Fonts.Sans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp)
    val BodyStrong = Body.copy(fontWeight = FontWeight.SemiBold)
    val Small = TextStyle(fontFamily = Fonts.Sans, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp)
    val SmallStrong = Small.copy(fontWeight = FontWeight.SemiBold)
    val Label = TextStyle(fontFamily = Fonts.Sans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp)
    val Tiny = TextStyle(fontFamily = Fonts.Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
    val Figure = TextStyle(fontFamily = Fonts.Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 38.sp)

    val material = Typography(
        bodyLarge = Body, bodyMedium = Body, bodySmall = Small,
        titleLarge = H3, titleMedium = Title, titleSmall = Label,
        labelLarge = Label, labelMedium = Small, labelSmall = Tiny,
        headlineLarge = H1, headlineMedium = H2, headlineSmall = H3,
        displayLarge = Display, displayMedium = H1, displaySmall = H2,
    )
}
