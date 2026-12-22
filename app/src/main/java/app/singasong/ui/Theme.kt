package app.singasong.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.singasong.R

/** The equalizer panel looks the same in light and dark: speaker cloth, with yellow thread for sound. */
object Cloth {
    val Petrol = Color(0xFF0D4A63)
    val Slack = Color(0xFF2F6F89)
    val Thread = Color(0xFFF2C14B)
    val Label = Color(0xFFD5E6EC)
}

private val Mist = Color(0xFFE4ECEF)
private val Ink = Color(0xFF0B2733)
private val Slate = Color(0xFF44626F)
private val Night = Color(0xFF0A1F29)
private val Haze = Color(0xFF9DB7C2)

private val Light = lightColorScheme(
    primary = Cloth.Petrol, onPrimary = Color.White,
    background = Mist, onBackground = Ink, surface = Mist, onSurface = Ink,
    onSurfaceVariant = Slate, outline = Slate, outlineVariant = Color(0xFFB4C6CE),
    secondaryContainer = Cloth.Petrol, onSecondaryContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF3F7F8), surfaceContainerHighest = Color(0xFFC6D5DB),
)

private val Dark = darkColorScheme(
    primary = Cloth.Thread, onPrimary = Ink,
    background = Night, onBackground = Mist, surface = Night, onSurface = Mist,
    onSurfaceVariant = Haze, outline = Haze, outlineVariant = Color(0xFF34515E),
    secondaryContainer = Cloth.Thread, onSecondaryContainer = Ink,
    surfaceContainerHigh = Color(0xFF14303D), surfaceContainerHighest = Color(0xFF264451),
)

private val Familjen = FontFamily(
    Font(R.font.familjen_regular, FontWeight.Normal),
    Font(R.font.familjen_semibold, FontWeight.SemiBold),
)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Familjen, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val Type = Typography(
    headlineLarge = style(34, 38, FontWeight.SemiBold),
    headlineSmall = style(22, 28, FontWeight.SemiBold),
    titleMedium = style(18, 24, FontWeight.SemiBold),
    bodyLarge = style(17, 24),
    bodyMedium = style(15, 21),
    bodySmall = style(13, 18),
    labelLarge = style(16, 22, FontWeight.SemiBold),
    labelSmall = style(12, 16),
)

@Composable
fun SingTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, content = content)
