package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemeMode
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.PersianStrings

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaDarkPrimary,
    onPrimary = NovaDarkOnPrimary,
    primaryContainer = NovaDarkPrimaryContainer,
    onPrimaryContainer = NovaDarkOnPrimaryContainer,
    secondary = NovaDarkSecondary,
    onSecondary = NovaDarkOnSecondary,
    secondaryContainer = NovaDarkSecondaryContainer,
    onSecondaryContainer = NovaDarkOnSecondaryContainer,
    tertiary = NovaDarkTertiary,
    onTertiary = NovaDarkOnTertiary,
    tertiaryContainer = NovaDarkTertiaryContainer,
    onTertiaryContainer = NovaDarkOnTertiaryContainer,
    error = NovaDarkError,
    onError = NovaDarkOnError,
    errorContainer = NovaDarkErrorContainer,
    onErrorContainer = NovaDarkOnErrorContainer,
    background = NovaDarkBackground,
    onBackground = NovaDarkOnBackground,
    surface = NovaDarkSurface,
    onSurface = NovaDarkOnSurface,
    surfaceVariant = NovaDarkSurfaceVariant,
    onSurfaceVariant = NovaDarkOnSurfaceVariant,
    surfaceContainerHigh = NovaDarkSurfaceContainerHigh,
    outline = NovaDarkOutline,
    outlineVariant = NovaDarkOutlineVariant
)

private val NovaLightColorScheme = lightColorScheme(
    primary = NovaLightPrimary,
    onPrimary = NovaLightOnPrimary,
    primaryContainer = NovaLightPrimaryContainer,
    onPrimaryContainer = NovaLightOnPrimaryContainer,
    secondary = NovaLightSecondary,
    onSecondary = NovaLightOnSecondary,
    secondaryContainer = NovaLightSecondaryContainer,
    onSecondaryContainer = NovaLightOnSecondaryContainer,
    tertiary = NovaLightTertiary,
    onTertiary = NovaLightOnTertiary,
    tertiaryContainer = NovaLightTertiaryContainer,
    onTertiaryContainer = NovaLightOnTertiaryContainer,
    error = NovaLightError,
    onError = NovaLightOnError,
    errorContainer = NovaLightErrorContainer,
    onErrorContainer = NovaLightOnErrorContainer,
    background = NovaLightBackground,
    onBackground = NovaLightOnBackground,
    surface = NovaLightSurface,
    onSurface = NovaLightOnSurface,
    surfaceVariant = NovaLightSurfaceVariant,
    onSurfaceVariant = NovaLightOnSurfaceVariant,
    surfaceContainerHigh = NovaLightSurfaceContainerHigh,
    outline = NovaLightOutline,
    outlineVariant = NovaLightOutlineVariant
)

val NovaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NovaAiStudioTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    language: AppLanguage = AppLanguage.FA,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) NovaDarkColorScheme else NovaLightColorScheme
    val layoutDirection = if (language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = if (language == AppLanguage.FA) PersianStrings else EnglishStrings

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NovaTypography,
            shapes = NovaShapes,
            content = content
        )
    }
}
