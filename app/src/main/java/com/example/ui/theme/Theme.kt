package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ThemeMode

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

@Immutable
data class ClinicalPalette(
    val bg: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val borderLight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val cyan: Color,
    val cyanBg: Color,
    val cyanBorder: Color,
    val red: Color,
    val redBg: Color,
    val redBorder: Color,
    val emerald: Color,
    val emeraldBg: Color,
    val emeraldBorder: Color,
    val amber: Color,
    val amberBg: Color,
    val amberBorder: Color,
    val violet: Color,
    val violetBg: Color,
    val isDark: Boolean,
)

val DarkClinicalPalette = ClinicalPalette(
    bg = Color(0xFF0A131B),
    card = Color(0xFF121E29),
    cardElevated = Color(0xFF182836),
    border = Color(0xFF233341),
    borderLight = Color(0xFF2F4658),
    textPrimary = Color(0xFFE8EFF5),
    textSecondary = Color(0xFFB3C4D1),
    textMuted = Color(0xFF93A7B6),
    cyan = Color(0xFF22D3EE),
    cyanBg = Color(0xFF083344),
    cyanBorder = Color(0xFF0E7490),
    red = Color(0xFFF87171),
    redBg = Color(0xFF450A0A),
    redBorder = Color(0xFF991B1B),
    emerald = Color(0xFF34D399),
    emeraldBg = Color(0xFF064E3B),
    emeraldBorder = Color(0xFF047857),
    amber = Color(0xFFFBBF24),
    amberBg = Color(0xFF451A03),
    amberBorder = Color(0xFF92400E),
    violet = Color(0xFFC084FC),
    violetBg = Color(0xFF2E1065),
    isDark = true,
)

val LightClinicalPalette = ClinicalPalette(
    bg = Color(0xFFEEF3F8),
    card = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFF8FAFC),
    border = Color(0xFFDAE3EB),
    borderLight = Color(0xFFC3D1DC),
    textPrimary = Color(0xFF121E29),
    textSecondary = Color(0xFF2F4658),
    textMuted = Color(0xFF4A6275),
    cyan = Color(0xFF0E7490),
    cyanBg = Color(0xFFECFEFF),
    cyanBorder = Color(0xFF67E8F9),
    red = Color(0xFFB91C1C),
    redBg = Color(0xFFFEF2F2),
    redBorder = Color(0xFFFCA5A5),
    emerald = Color(0xFF047857),
    emeraldBg = Color(0xFFECFDF5),
    emeraldBorder = Color(0xFF6EE7B7),
    amber = Color(0xFF92400E),
    amberBg = Color(0xFFFFFBEB),
    amberBorder = Color(0xFFFCD34D),
    violet = Color(0xFF7E22CE),
    violetBg = Color(0xFFFAF5FF),
    isDark = false,
)

val LocalClinicalPalette = staticCompositionLocalOf { DarkClinicalPalette }

private val DarkColors = darkColorScheme(
    primary = Color(0xFF06B6D4),
    onPrimary = Color(0xFF04141C),
    primaryContainer = Color(0xFF083344),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF182836),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFF10B981),
    onTertiary = Color(0xFF022C22),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
    background = Color(0xFF0A131B),
    onBackground = Color(0xFFE8EFF5),
    surface = Color(0xFF121E29),
    onSurface = Color(0xFFE8EFF5),
    surfaceVariant = Color(0xFF182836),
    onSurfaceVariant = Color(0xFF93A7B6),
    outline = Color(0xFF233341),
    outlineVariant = Color(0xFF2F4658),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E7490),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFECFEFF),
    onPrimaryContainer = Color(0xFF164E63),
    secondary = Color(0xFF0284C7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF047857),
    onTertiary = Color(0xFFFFFFFF),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFEEF3F8),
    onBackground = Color(0xFF121E29),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121E29),
    surfaceVariant = Color(0xFFE2EAF1),
    onSurfaceVariant = Color(0xFF4A6275),
    outline = Color(0xFFDAE3EB),
    outlineVariant = Color(0xFFC3D1DC),
)

val ClinicalTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

val ClinicalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

val MonoNumberStyle = TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum",
)

@Composable
fun AnesthAssistTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = forceDark || when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (isDark) DarkClinicalPalette else LightClinicalPalette
    val colorScheme = if (isDark) DarkColors else LightColors

    CompositionLocalProvider(LocalClinicalPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClinicalTypography,
            shapes = ClinicalShapes,
            content = content,
        )
    }
}
