package com.example.fitnesstracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Zentrale Farben der App ("Forge").
 * Ersetzt die privaten Farben aus MainActivity.kt.
 */
object ForgeColors {
    val Background = Color(0xFF0E0F11)
    val Card = Color(0xFF16181B)
    val CardElevated = Color(0xFF1D2024)
    /** Text und Hauptaktion (helle Buttons mit dunkler Schrift). */
    val Accent = Color(0xFFEDEFF2)
    val SecondaryText = Color(0xFF8E949E)
    /** Feine Kartenränder und Trennlinien. */
    val Outline = Color(0xFF26292E)
    /** Kräftigere Linie, z. B. für leere Kreise und gestrichelte Ränder. */
    val OutlineStrong = Color(0xFF3A3F47)
    /** Einzige Akzentfarbe (Diagramm, Fortschritt, „als nächstes“). */
    val Blue = Color(0xFF5B8CFF)
    val ChartLine = Blue
    val Success = Color(0xFF6FCF8E)
    val Danger = Color(0xFFE5645F)
}

private val ForgeDarkColorScheme = darkColorScheme(
    primary = ForgeColors.Accent,
    onPrimary = ForgeColors.Background,
    primaryContainer = ForgeColors.CardElevated,
    onPrimaryContainer = ForgeColors.Accent,
    secondary = ForgeColors.SecondaryText,
    onSecondary = ForgeColors.Background,
    background = ForgeColors.Background,
    onBackground = ForgeColors.Accent,
    surface = ForgeColors.Card,
    onSurface = ForgeColors.Accent,
    surfaceVariant = ForgeColors.CardElevated,
    onSurfaceVariant = ForgeColors.SecondaryText,
    surfaceContainer = ForgeColors.Card,
    surfaceContainerHigh = ForgeColors.CardElevated,
    surfaceTint = Color.Transparent,
    outline = ForgeColors.Outline,
    outlineVariant = ForgeColors.Outline,
    error = ForgeColors.Danger,
    onError = ForgeColors.Background
)

private val ForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Immer dunkel, keine Dynamic Colors (die erzeugen die lila Buttons).
 * Falls dein Projekt schon eine Typography in Type.kt hat, bleibt sie erhalten.
 */
@Composable
fun FitnessTrackerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ForgeDarkColorScheme,
        shapes = ForgeShapes,
        typography = Typography,
        content = content
    )
}
