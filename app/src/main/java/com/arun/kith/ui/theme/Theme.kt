package com.arun.kith.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class PaletteStyle(val label: String) {
    PASTEL_PURPLE("Lavender"),
    DYNAMIC("Dynamic")
}

val KithPastelLavender = Color(0xFFC8B6FF)
val KithViolet = Color(0xFF7357B8)
val KithPastelRose = Color(0xFFE8B4D8)
val KithCoral = Color(0xFFE57373)

private val KithPastelDarkColors = darkColorScheme(
    primary = KithPastelLavender,
    onPrimary = Color(0xFF241748),
    primaryContainer = Color(0xFF3A2D59),
    onPrimaryContainer = Color(0xFFEAE2FF),
    inversePrimary = KithViolet,
    secondary = KithPastelRose,
    onSecondary = Color(0xFF381830),
    secondaryContainer = Color(0xFF4B3045),
    onSecondaryContainer = Color(0xFFFADDF1),
    tertiary = Color(0xFFB8C4F0),
    onTertiary = Color(0xFF233252),
    tertiaryContainer = Color(0xFF394666),
    onTertiaryContainer = Color(0xFFDDE4FF),
    background = Color(0xFF121017),
    onBackground = Color(0xFFF3F0F8),
    surface = Color(0xFF17141F),
    onSurface = Color(0xFFF3F0F8),
    surfaceVariant = Color(0xFF252130),
    onSurfaceVariant = Color(0xFFB7AFC9),
    surfaceTint = KithPastelLavender,
    inverseSurface = Color(0xFFF3F0F8),
    inverseOnSurface = Color(0xFF302D38),
    error = KithCoral,
    onError = Color(0xFF2B0909),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8D8599),
    outlineVariant = Color(0xFF4A4358),
    scrim = Color.Black,
    surfaceBright = Color(0xFF3B3445),
    surfaceContainer = Color(0xFF1F1B29),
    surfaceContainerHigh = Color(0xFF292433),
    surfaceContainerHighest = Color(0xFF332D3E),
    surfaceContainerLow = Color(0xFF17131F),
    surfaceContainerLowest = Color(0xFF0E0C14),
    surfaceDim = Color(0xFF121017)
)

private val KithPastelLightColors = lightColorScheme(
    primary = KithViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE6FF),
    onPrimaryContainer = Color(0xFF291752),
    inversePrimary = KithPastelLavender,
    secondary = Color(0xFF9B5B8A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF9E4F3),
    onSecondaryContainer = Color(0xFF3D1833),
    tertiary = Color(0xFF56638A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDE4FF),
    onTertiaryContainer = Color(0xFF182B51),
    background = Color(0xFFFAF8FD),
    onBackground = Color(0xFF1B1824),
    surface = Color(0xFFFDFBFF),
    onSurface = Color(0xFF1B1824),
    surfaceVariant = Color(0xFFEFEAF7),
    onSurfaceVariant = Color(0xFF5C556E),
    surfaceTint = KithViolet,
    inverseSurface = Color(0xFF302D38),
    inverseOnSurface = Color(0xFFF5EFF7),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF797386),
    outlineVariant = Color(0xFFDFD8EC),
    scrim = Color.Black,
    surfaceBright = Color(0xFFFDFBFF),
    surfaceContainer = Color(0xFFF2ECF4),
    surfaceContainerHigh = Color(0xFFECE6EE),
    surfaceContainerHighest = Color(0xFFE6E0E9),
    surfaceContainerLow = Color(0xFFF7F2FA),
    surfaceContainerLowest = Color.White,
    surfaceDim = Color(0xFFDED8E5)
)

private val KithShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val KithTypography = Typography().copy(
    headlineLarge = TextStyle(
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.SemiBold
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

class ThemePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAppearanceMode(): AppearanceMode {
        val raw = prefs.getString(KEY_APPEARANCE, AppearanceMode.SYSTEM.name)
        return runCatching { AppearanceMode.valueOf(raw.orEmpty()) }
            .getOrDefault(AppearanceMode.SYSTEM)
    }

    fun saveAppearanceMode(mode: AppearanceMode) {
        prefs.edit().putString(KEY_APPEARANCE, mode.name).apply()
    }

    fun loadPaletteStyle(): PaletteStyle {
        val raw = prefs.getString(KEY_PALETTE, PaletteStyle.PASTEL_PURPLE.name)
        return runCatching { PaletteStyle.valueOf(raw.orEmpty()) }
            .getOrDefault(PaletteStyle.PASTEL_PURPLE)
    }

    fun savePaletteStyle(style: PaletteStyle) {
        prefs.edit().putString(KEY_PALETTE, style.name).apply()
    }

    fun loadHapticsEnabled(): Boolean {
        return prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
    }

    fun saveHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "kith_theme_prefs"
        private const val KEY_APPEARANCE = "appearance_mode"
        private const val KEY_PALETTE = "palette_style"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
    }
}

@Composable
fun KithTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    paletteStyle: PaletteStyle = PaletteStyle.PASTEL_PURPLE,
    content: @Composable () -> Unit
) {
    val useDark = when (appearanceMode) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = if (
        paletteStyle == PaletteStyle.DYNAMIC &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (useDark) KithPastelDarkColors else KithPastelLightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !useDark
                isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = KithShapes,
        typography = KithTypography,
        content = content
    )
}
