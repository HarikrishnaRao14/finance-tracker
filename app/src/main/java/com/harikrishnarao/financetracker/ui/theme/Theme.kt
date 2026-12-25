package com.harikrishnarao.financetracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.harikrishnarao.financetracker.R
import com.harikrishnarao.financetracker.data.AppTheme
import com.harikrishnarao.financetracker.data.ThemeMode

/** Bundled font, so the phone's font style (e.g. Samsung handwriting fonts) never changes the app's look. */
val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

private fun Typography.withFont(f: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = f), displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f), headlineLarge = headlineLarge.copy(fontFamily = f, fontWeight = FontWeight.Bold),
    headlineMedium = headlineMedium.copy(fontFamily = f, fontWeight = FontWeight.Bold),
    headlineSmall = headlineSmall.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
    titleLarge = titleLarge.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
    titleMedium = titleMedium.copy(fontFamily = f, fontWeight = FontWeight.SemiBold),
    titleSmall = titleSmall.copy(fontFamily = f, fontWeight = FontWeight.Medium),
    bodyLarge = bodyLarge.copy(fontFamily = f), bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f), labelLarge = labelLarge.copy(fontFamily = f, fontWeight = FontWeight.Medium),
    labelMedium = labelMedium.copy(fontFamily = f), labelSmall = labelSmall.copy(fontFamily = f),
)

/** Big amount style used on the cash flow card. */
val AmountStyle = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp)

/** Extra colours Material has no slot for. */
@Immutable
data class FinanceColors(
    val spending: Color,
    val income: Color,
    val warnBg: Color,
    val warnText: Color,
    val okBg: Color,
    val okText: Color,
    val track: Color,
    val glowA: Color,
    val glowB: Color,
    val cardBorder: Color,
    val inset: Color,
    val isDark: Boolean = true,
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceColors(Color.Red, Color.Cyan, Color.DarkGray, Color.Yellow, Color.DarkGray, Color.Cyan, Color.Gray, Color.Blue, Color.Magenta, Color.Gray, Color.Black)
}

/** Neutral base for one mode: quiet greys, so the accent is the only colour that stands out. */
private class Base(
    val bg: Color, val surface: Color, val surface2: Color, val surface3: Color, val inset: Color,
    val ink: Color, val muted: Color, val line: Color, val outline: Color,
)

// Soft black (not pure black) is easier on the eyes and still saves battery on AMOLED screens.
private val DarkBase = Base(
    bg = Color(0xFF0F1012), surface = Color(0xFF17181B), surface2 = Color(0xFF1E1F23), surface3 = Color(0xFF26272C),
    inset = Color(0xFF121316), ink = Color(0xFFECECEF), muted = Color(0xFF9A9CA5), line = Color(0xFF26272C),
    outline = Color(0xFF3A3B42),
)
private val LightBase = Base(
    bg = Color(0xFFF6F6F4), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFEFEFEC), surface3 = Color(0xFFE6E6E2),
    inset = Color(0xFFF1F1EE), ink = Color(0xFF1C1C1F), muted = Color(0xFF686A73), line = Color(0xFFE4E4E0),
    outline = Color(0xFFC9CAC6),
)

/** One preset's accent: a toned-down colour for dark mode and a deeper one for light mode. */
private data class Accent(val dark: Color, val light: Color, val softDark: Color, val softLight: Color)

private fun AppTheme.accent() = when (this) {
    AppTheme.SLATE -> Accent(Color(0xFF8FA8CC), Color(0xFF3F5A80), Color(0xFF222C3A), Color(0xFFE3E9F2))
    AppTheme.SAGE -> Accent(Color(0xFF8DB59A), Color(0xFF3F6B4D), Color(0xFF1F2C24), Color(0xFFE2EDE5))
    AppTheme.SAND -> Accent(Color(0xFFCBA57E), Color(0xFF85603A), Color(0xFF30271D), Color(0xFFF2E9DF))
    AppTheme.PLUM -> Accent(Color(0xFFAE9BC9), Color(0xFF5F4D80), Color(0xFF2A2433), Color(0xFFEBE5F2))
    AppTheme.MONO -> Accent(Color(0xFFD6D6DA), Color(0xFF2E2F33), Color(0xFF26272C), Color(0xFFE6E6E2))
}

private fun scheme(dark: Boolean, a: Accent): ColorScheme {
    val b = if (dark) DarkBase else LightBase
    val accent = if (dark) a.dark else a.light
    val soft = if (dark) a.softDark else a.softLight
    val onAccent = if (dark) Color(0xFF111214) else Color.White
    val onSoft = if (dark) a.dark else a.light
    return if (dark) darkColorScheme(
        primary = accent, onPrimary = onAccent, primaryContainer = soft, onPrimaryContainer = onSoft,
        secondary = accent, onSecondary = onAccent, secondaryContainer = soft, onSecondaryContainer = onSoft,
        background = b.bg, onBackground = b.ink, surface = b.surface, onSurface = b.ink,
        surfaceVariant = b.surface2, onSurfaceVariant = b.muted,
        surfaceContainerLowest = b.bg, surfaceContainerLow = b.surface, surfaceContainer = b.surface,
        surfaceContainerHigh = b.surface2, surfaceContainerHighest = b.surface3,
        inverseSurface = b.ink, inverseOnSurface = b.bg, outline = b.outline, outlineVariant = b.line,
        error = Color(0xFFE38C98), onError = Color(0xFF111214),
    ) else lightColorScheme(
        primary = accent, onPrimary = onAccent, primaryContainer = soft, onPrimaryContainer = onSoft,
        secondary = accent, onSecondary = onAccent, secondaryContainer = soft, onSecondaryContainer = onSoft,
        background = b.bg, onBackground = b.ink, surface = b.surface, onSurface = b.ink,
        surfaceVariant = b.surface2, onSurfaceVariant = b.muted,
        surfaceContainerLowest = b.surface, surfaceContainerLow = b.bg, surfaceContainer = b.surface,
        surfaceContainerHigh = b.surface2, surfaceContainerHighest = b.surface3,
        inverseSurface = b.ink, inverseOnSurface = b.bg, outline = b.outline, outlineVariant = b.line,
        error = Color(0xFFB4475A), onError = Color.White,
    )
}

private fun extras(dark: Boolean, a: Accent): FinanceColors {
    val b = if (dark) DarkBase else LightBase
    val accent = if (dark) a.dark else a.light
    return if (dark) FinanceColors(
        spending = Color(0xFFE08A97), income = Color(0xFF86C5B6),
        warnBg = Color(0xFF2A241A), warnText = Color(0xFFD9B66F),
        okBg = Color(0xFF1A2624), okText = Color(0xFF9CCFC3),
        track = b.line, glowA = accent, glowB = accent, cardBorder = b.line, inset = b.inset, isDark = true,
    ) else FinanceColors(
        spending = Color(0xFFB04A5B), income = Color(0xFF2F7A69),
        warnBg = Color(0xFFF6EEDD), warnText = Color(0xFF8A6418),
        okBg = Color(0xFFE5F0ED), okText = Color(0xFF2F6E61),
        track = b.surface3, glowA = accent, glowB = accent, cardBorder = b.line, inset = b.inset, isDark = false,
    )
}

/** Dark or light for this mode ("Follow phone" asks Android). */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

@Composable
fun FinanceTheme(theme: AppTheme, mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = mode.isDark()
    val a = theme.accent()
    CompositionLocalProvider(LocalFinanceColors provides extras(dark, a)) {
        MaterialTheme(colorScheme = scheme(dark, a), typography = Typography().withFont(Poppins), content = content)
    }
}

/** Swatches for the theme picker: background, card, accent. */
fun AppTheme.previewColors(dark: Boolean): Triple<Color, Color, Color> {
    val b = if (dark) DarkBase else LightBase
    val a = accent()
    return Triple(b.bg, b.surface2, if (dark) a.dark else a.light)
}
