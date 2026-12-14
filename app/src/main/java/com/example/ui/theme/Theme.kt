package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AppLanguage
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.ThemePalette

private val SvideoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SvideoTheme(
    palette: ThemePalette = ThemePalette.ATLAS,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    contrastLevel: Int = 1,
    styleTone: String = "Tonal",
    language: AppLanguage = AppLanguage.AR_DARIJA,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val baseScheme = when {
        palette == ThemePalette.MONET && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        palette == ThemePalette.MONET -> {
            if (useDark) MidnightCinemaDarkScheme else MidnightCinemaLightScheme
        }
        palette == ThemePalette.ATLAS -> if (useDark) AtlasDarkScheme else AtlasLightScheme
        palette == ThemePalette.MEDITERRANEAN -> if (useDark) MediterraneanDarkScheme else MediterraneanLightScheme
        palette == ThemePalette.SAHARA -> if (useDark) SaharaDarkScheme else SaharaLightScheme
        palette == ThemePalette.OASIS -> if (useDark) OasisDarkScheme else OasisLightScheme
        palette == ThemePalette.MIDNIGHT -> if (useDark) MidnightCinemaDarkScheme else MidnightCinemaLightScheme
        else -> if (useDark) AtlasDarkScheme else AtlasLightScheme
    }

    val tonedScheme = applyStyleTone(baseScheme, styleTone, useDark)

    val adjustedScheme = if (contrastLevel == 2) {
        if (useDark) {
            tonedScheme.copy(
                background = Color(0xFF000000),
                surface = Color(0xFF050507),
                onBackground = Color(0xFFFFFFFF),
                onSurface = Color(0xFFFFFFFF)
            )
        } else {
            tonedScheme.copy(
                background = Color(0xFFFFFFFF),
                surface = Color(0xFFFFFFFF),
                onBackground = Color(0xFF000000),
                onSurface = Color(0xFF000000)
            )
        }
    } else {
        tonedScheme
    }

    val layoutDir = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val isArabic = language == AppLanguage.AR_DARIJA || language == AppLanguage.AR_STANDARD

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        MaterialTheme(
            colorScheme = adjustedScheme,
            typography = svideoTypography(isArabic),
            shapes = SvideoShapes,
            content = content
        )
    }
}

private fun applyStyleTone(scheme: ColorScheme, tone: String, isDark: Boolean): ColorScheme {
    return when (tone) {
        "Vibrant" -> scheme.copy(
            primary = boostSaturation(scheme.primary, 1.28f),
            secondary = boostSaturation(scheme.secondary, 1.25f),
            tertiary = boostSaturation(scheme.tertiary, 1.3f),
            primaryContainer = boostSaturation(scheme.primaryContainer, 1.22f)
        )
        "Expressive" -> scheme.copy(
            primary = lerp(scheme.primary, scheme.tertiary, 0.22f),
            secondary = lerp(scheme.secondary, scheme.primary, 0.2f),
            primaryContainer = lerp(scheme.primaryContainer, scheme.tertiaryContainer, 0.28f),
            surfaceContainerLow = lerp(scheme.surfaceContainerLow, scheme.primaryContainer, if (isDark) 0.08f else 0.12f)
        )
        "Spritz" -> scheme.copy(
            primary = lerp(scheme.primary, scheme.surface, 0.20f),
            primaryContainer = lerp(scheme.primaryContainer, scheme.surface, 0.24f),
            secondaryContainer = lerp(scheme.secondaryContainer, scheme.surface, 0.24f)
        )
        else -> scheme // Tonal (default balanced M3)
    }
}

private fun boostSaturation(color: Color, factor: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(
            (color.alpha * 255).toInt(),
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        ),
        hsv
    )
    hsv[1] = (hsv[1] * factor).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor((color.alpha * 255).toInt(), hsv))
}
