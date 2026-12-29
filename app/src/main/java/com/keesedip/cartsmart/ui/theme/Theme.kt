package com.keesedip.cartsmart.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.keesedip.cartsmart.domain.model.ThemeMode

val BrandEmerald = Color(0xFF1FA368)
val BrandEmeraldDeep = Color(0xFF198754)
val BrandEmeraldDark = Color(0xFF3FD08F)
val BrandAmber = Color(0xFFF5BA42)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = BrandEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2F3E4),
    onPrimaryContainer = Color(0xFF073B23),
    secondary = Color(0xFF476356),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9EDE2),
    onSecondaryContainer = Color(0xFF0E2219),
    tertiary = BrandAmber,
    background = Color(0xFFEAF1EE),
    onBackground = Color(0xFF131B17),
    surface = Color(0xFFF7FAF8),
    onSurface = Color(0xFF131B17),
    surfaceVariant = Color(0xFFE5EEEA),
    onSurfaceVariant = Color(0xFF53635C),
    outline = Color(0xFFCCD8D2),
    error = Color(0xFFDB4437),
)

private val DarkColors = darkColorScheme(
    primary = BrandEmeraldDark,
    onPrimary = Color(0xFF003820),
    primaryContainer = Color(0xFF155338),
    onPrimaryContainer = Color(0xFFD2F3E4),
    secondary = Color(0xFFB3CCC0),
    onSecondary = Color(0xFF1D352B),
    secondaryContainer = Color(0xFF23322D),
    onSecondaryContainer = Color(0xFFD9EDE2),
    tertiary = BrandAmber,
    background = Color(0xFF0A0F13),
    onBackground = Color(0xFFEDF4F1),
    surface = Color(0xFF131B21),
    onSurface = Color(0xFFEDF4F1),
    surfaceVariant = Color(0xFF1E2931),
    onSurfaceVariant = Color(0xFFA9BAC3),
    outline = Color(0xFF2E3C46),
    error = Color(0xFFEF6C5B),
    onError = Color.White,
)

fun parseHexColor(hex: String, fallback: Color = BrandEmerald): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

@Composable
fun CartSmartTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
