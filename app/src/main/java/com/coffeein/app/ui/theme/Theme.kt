package com.coffeein.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.coffeein.app.domain.model.ThemePreference

// 暖咖 / 深焙咖啡色系
val EspressoDark = Color(0xFF3E2215)
val RoastPrimaryLight = Color(0xFF6B3E26)
val CremaSecondaryLight = Color(0xFFB56A2F)
val OatBackgroundLight = Color(0xFFFAF6F1)
val CreamSurfaceLight = Color(0xFFFFFFFF)
val LatteSurfaceVariantLight = Color(0xFFF2EAE0)
val WarmOutlineLight = Color(0xFFDCCFC2)

val RoastBackgroundDark = Color(0xFF14100E)
val EspressoSurfaceDark = Color(0xFF1F1916)
val MochaSurfaceVariantDark = Color(0xFF2C221D)
val CremaPrimaryDark = Color(0xFFE4A972)
val CaramelSecondaryDark = Color(0xFFD68D54)
val WarmOutlineDark = Color(0xFF4C3C33)

// 语义状态色
val SafeGreenLight = Color(0xFF227953)
val SafeGreenContainerLight = Color(0xFFDDF5E9)
val CautionAmberLight = Color(0xFFB86B00)
val CautionAmberContainerLight = Color(0xFFFFF1D6)
val DangerRedLight = Color(0xFFC43B2B)
val DangerRedContainerLight = Color(0xFFFCE2DF)
val SleepIndigoLight = Color(0xFF4F5D95)

val SafeGreenDark = Color(0xFF5BD197)
val SafeGreenContainerDark = Color(0xFF133827)
val CautionAmberDark = Color(0xFFF6B94E)
val CautionAmberContainerDark = Color(0xFF3C290B)
val DangerRedDark = Color(0xFFF87A6D)
val DangerRedContainerDark = Color(0xFF421916)
val SleepIndigoDark = Color(0xFF93A5EB)

private val LightColors = lightColorScheme(
    primary = RoastPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6DEC8),
    onPrimaryContainer = EspressoDark,
    secondary = CremaSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFAE5D1),
    onSecondaryContainer = Color(0xFF45230A),
    tertiary = SafeGreenLight,
    onTertiary = Color.White,
    tertiaryContainer = SafeGreenContainerLight,
    onTertiaryContainer = Color(0xFF0A3823),
    error = DangerRedLight,
    onError = Color.White,
    errorContainer = DangerRedContainerLight,
    onErrorContainer = Color(0xFF5B120A),
    background = OatBackgroundLight,
    onBackground = Color(0xFF241A15),
    surface = CreamSurfaceLight,
    onSurface = Color(0xFF241A15),
    surfaceVariant = LatteSurfaceVariantLight,
    onSurfaceVariant = Color(0xFF63534A),
    outline = WarmOutlineLight,
    outlineVariant = Color(0xFFEAE0D6)
)

private val DarkColors = darkColorScheme(
    primary = CremaPrimaryDark,
    onPrimary = Color(0xFF3B1F0E),
    primaryContainer = Color(0xFF53301D),
    onPrimaryContainer = Color(0xFFFBE2CB),
    secondary = CaramelSecondaryDark,
    onSecondary = Color(0xFF381C08),
    secondaryContainer = Color(0xFF4A2B16),
    onSecondaryContainer = Color(0xFFFFE2C9),
    tertiary = SafeGreenDark,
    onTertiary = Color(0xFF07341E),
    tertiaryContainer = SafeGreenContainerDark,
    onTertiaryContainer = Color(0xFFA7F3CB),
    error = DangerRedDark,
    onError = Color(0xFF520E09),
    errorContainer = DangerRedContainerDark,
    onErrorContainer = Color(0xFFFFDAD5),
    background = RoastBackgroundDark,
    onBackground = Color(0xFFF3EAE3),
    surface = EspressoSurfaceDark,
    onSurface = Color(0xFFF3EAE3),
    surfaceVariant = MochaSurfaceVariantDark,
    onSurfaceVariant = Color(0xFFC2B1A5),
    outline = WarmOutlineDark,
    outlineVariant = Color(0xFF362B25)
)

private val CoffeeTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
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
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun CoffeeInTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = CoffeeTypography,
        content = content
    )
}
