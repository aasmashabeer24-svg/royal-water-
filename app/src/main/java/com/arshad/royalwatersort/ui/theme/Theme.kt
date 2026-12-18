package com.arshad.royalwatersort.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Royal palette: deep purple / navy night sky with gold accents. */
object Royal {
    val Night = Color(0xFF0A0620)
    val Deep = Color(0xFF120830)
    val Purple = Color(0xFF2A0E5C)
    val Violet = Color(0xFF4B1D99)
    val Navy = Color(0xFF101C52)
    val Card = Color(0xFF1E0D46)
    val CardLight = Color(0xFF34156E)

    val Gold = Color(0xFFF7C948)
    val GoldLight = Color(0xFFFFEAA8)
    val GoldDark = Color(0xFFB7801A)
    val Ivory = Color(0xFFFFF6E0)
    val Muted = Color(0xFFB9A8E0)
    val Ruby = Color(0xFFE8334A)
    val Amber = Color(0xFFFF8A1F)
    val Emerald = Color(0xFF1FBF5A)

    val goldBrush: Brush = Brush.verticalGradient(listOf(GoldLight, Gold, GoldDark))
    val goldHorizontal: Brush = Brush.horizontalGradient(listOf(GoldDark, Gold, GoldLight, Gold, GoldDark))
    val purpleBrush: Brush = Brush.verticalGradient(listOf(CardLight, Card))
}

/** Elegant serif for royal titles, clean sans for everything else. */
val TitleFont: FontFamily = FontFamily.Serif

private val RoyalTypography = Typography(
    displayLarge = TextStyle(fontFamily = TitleFont, fontWeight = FontWeight.Black, fontSize = 44.sp),
    headlineMedium = TextStyle(fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp),
)

@Composable
fun RoyalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Royal.Gold,
            onPrimary = Royal.Deep,
            secondary = Royal.Violet,
            background = Royal.Deep,
            surface = Royal.Card,
            onSurface = Royal.Ivory,
            onBackground = Royal.Ivory,
        ),
        typography = RoyalTypography,
        content = content,
    )
}
