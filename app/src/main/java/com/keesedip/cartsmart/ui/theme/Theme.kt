package com.keesedip.cartsmart.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.keesedip.cartsmart.domain.model.ThemeMode

val BrandEmerald = Color(0xFF2D8659)
val BrandEmeraldDark = Color(0xFF52B788)
val BrandAmber = Color(0xFFF5BA42)

private val LightColors = lightColorScheme(
    primary = BrandEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2EFE0),
    onPrimaryContainer = Color(0xFF0A3822),
    secondary = Color(0xFF4F6357),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2E8D8),
    onSecondaryContainer = Color(0xFF0D1F16),
    tertiary = BrandAmber,
    background = Color(0xFFF4F6F8),
    onBackground = Color(0xFF1A1D1F),
    surface = Color.White,
    onSurface = Color(0xFF1A1D1F),
    surfaceVariant = Color(0xFFECF0F3),
    onSurfaceVariant = Color(0xFF5A636A),
    outline = Color(0xFFD5DCE2),
    error = Color(0xFFDB4437),
)

private val DarkColors = darkColorScheme(
    primary = BrandEmeraldDark,
    onPrimary = Color(0xFF003820),
    primaryContainer = Color(0xFF1B573A),
    onPrimaryContainer = Color(0xFFD2EFE0),
    secondary = Color(0xFFB6CCB9),
    onSecondary = Color(0xFF22352A),
    secondaryContainer = Color(0xFF2A3630),
    onSecondaryContainer = Color(0xFFD2E8D8),
    tertiary = BrandAmber,
    background = Color(0xFF111418),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF1B1F25),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF262B34),
    onSurfaceVariant = Color(0xFF9BA3B0),
    outline = Color(0xFF343B46),
    error = Color(0xFFEF6C5B),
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

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
