package uz.gita.sticker_app.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// "Sketchbook": warm paper, graphite ink, cobalt and coral like a pencil case.
val Desk = Color(0xFFEFEAE1)
val Sheet = Color(0xFFFAF7F2)
val Graphite = Color(0xFF1F2937)
val Pencil = Color(0xFF6B7280)
val Cobalt = Color(0xFF2563EB)
val Coral = Color(0xFFFF6B4A)
val Sun = Color(0xFFFBBF24)
val Rule = Color(0xFFE2DCD0)

val InkColors = listOf(
    0xFF1F2937, 0xFFFFFFFF, 0xFFEF4444, 0xFFFF6B4A, 0xFFF59E0B, 0xFFFDE047, 0xFF84CC16, 0xFF10B981,
    0xFF06B6D4, 0xFF2563EB, 0xFF6366F1, 0xFFA855F7, 0xFFEC4899, 0xFF92400E,
).map { it.toInt() }

private val scheme = lightColorScheme(
    primary = Cobalt, onPrimary = Color.White, secondary = Coral,
    background = Desk, onBackground = Graphite, surface = Sheet, onSurface = Graphite,
    surfaceVariant = Rule, onSurfaceVariant = Graphite, outline = Graphite,
)

private val type = Typography(
    displayMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, fontSize = 44.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 16.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
)

@Composable
fun SketchTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type) {
        CompositionLocalProvider(LocalContentColor provides Graphite, content = content)
    }
}
