package app.singasong.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.singasong.R

/** Black desk, white controls, greys for everything that should stay in the background. */
object Desk {
    val Black = Color.Black
    val White = Color.White
    val Handle = Color(0xFFCFCFCF)
    val Quiet = Color(0xFF9A9A9A)
    val Tick = Color(0xFF5A5A5A)
    val Zero = Color(0xFF3C3C3C)
    val Track = Color(0xFF2C2C2C)
    val Grid = Color(0xFF1C1C1C)
    val Raised = Color(0xFF161616)
}

private val Colors = darkColorScheme(
    primary = Desk.White, onPrimary = Desk.Black,
    background = Desk.Black, onBackground = Desk.White,
    surface = Desk.Black, onSurface = Desk.White, onSurfaceVariant = Desk.Quiet,
    outline = Desk.Tick, outlineVariant = Desk.Track,
    surfaceContainer = Desk.Raised, surfaceContainerHigh = Desk.Raised,
)

private val Familjen = FontFamily(
    Font(R.font.familjen_regular, FontWeight.Normal),
    Font(R.font.familjen_semibold, FontWeight.SemiBold),
)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Familjen, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val Type = Typography(
    headlineLarge = style(30, 36, FontWeight.SemiBold),
    headlineSmall = style(24, 30, FontWeight.SemiBold),
    titleMedium = style(18, 24, FontWeight.SemiBold),
    bodyLarge = style(16, 22),
    bodyMedium = style(15, 21),
    bodySmall = style(13, 18),
    labelLarge = style(16, 22, FontWeight.SemiBold),
    labelSmall = style(12, 16),
)

/** Always black, whatever the phone's light or dark setting. */
@Composable
fun SingTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
