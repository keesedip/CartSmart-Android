package com.keesedip.cartsmart.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Soft studio mesh-gradient backdrop with ambient emerald, mist-blue, and warm amber orbs
 * so frosted Liquid Bento Glass surfaces visibly show layered depth in both Light and Dark mode.
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current

    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseColors = if (isDark) {
                    listOf(Color(0xFF0A1014), Color(0xFF0E171D), Color(0xFF0B1115))
                } else {
                    listOf(Color(0xFFE6F1EC), Color(0xFFF0F5F6), Color(0xFFECEEE8))
                }
                drawRect(
                    brush = Brush.linearGradient(
                        colors = baseColors,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height),
                    )
                )

                // Top-right soft emerald glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isDark) Color(0xFF28B574).copy(alpha = 0.22f) else Color(0xFF63D0A0).copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.08f),
                        radius = size.width * 0.78f,
                    ),
                    radius = size.width * 0.78f,
                    center = Offset(size.width * 0.88f, size.height * 0.08f),
                )

                // Mid-right subtle warm amber refractive sheen
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isDark) Color(0xFFF5BA42).copy(alpha = 0.10f) else Color(0xFFF7D488).copy(alpha = 0.26f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.56f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.56f),
                )

                // Bottom-left cool mint/teal ambient orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isDark) Color(0xFF2FA3A8).copy(alpha = 0.16f) else Color(0xFF7FD1BE).copy(alpha = 0.25f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.86f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.12f, size.height * 0.86f),
                )
            }
            content()
        }
    }
}

@Composable
fun glassBorderBrush(isDark: Boolean, accentTint: Color? = null): Brush {
    return if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                (accentTint ?: Color.White).copy(alpha = if (accentTint != null) 0.34f else 0.22f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.04f),
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                (accentTint ?: Color.White).copy(alpha = if (accentTint != null) 0.28f else 0.52f),
                Color(0xFFBAC8C2).copy(alpha = 0.32f),
            )
        )
    }
}

@Composable
fun glassFillBrush(isDark: Boolean, tint: Color? = null, elevated: Boolean = false): Brush {
    val base = if (isDark) {
        Color(0xFF172229).copy(alpha = if (elevated) 0.88f else 0.72f)
    } else {
        Color.White.copy(alpha = if (elevated) 0.90f else 0.68f)
    }
    val topSheen = if (isDark) {
        (tint ?: Color.White).copy(alpha = if (tint != null) 0.11f else 0.08f)
    } else {
        Color.White.copy(alpha = if (elevated) 0.96f else 0.84f)
    }
    val bottomTint = if (tint != null) {
        tint.copy(alpha = if (isDark) 0.08f else 0.06f)
    } else {
        base
    }
    return Brush.verticalGradient(
        colors = listOf(
            topSheen.compositeOverSafe(base),
            base,
            bottomTint.compositeOverSafe(base),
        )
    )
}

private fun Color.compositeOverSafe(background: Color): Color {
    val a = alpha
    val inv = 1f - a
    val outA = a + background.alpha * inv
    if (outA <= 0f) return Color.Transparent
    return Color(
        red = (red * a + background.red * background.alpha * inv) / outA,
        green = (green * a + background.green * background.alpha * inv) / outA,
        blue = (blue * a + background.blue * background.alpha * inv) / outA,
        alpha = outA.coerceIn(0f, 1f),
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    accentTint: Color? = null,
    elevated: Boolean = false,
    shadowElevation: Dp = if (elevated) 14.dp else 4.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val ambientShadow = if (isDark) Color.Black.copy(alpha = 0.5f) else Color(0xFF1A3A2C).copy(alpha = 0.10f)

    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
    ) {
        Box(
            modifier = modifier
                .shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    ambientColor = ambientShadow,
                    spotColor = ambientShadow,
                )
                .clip(shape)
                .background(glassFillBrush(isDark = isDark, tint = accentTint, elevated = elevated))
                .border(
                    width = 1.dp,
                    brush = glassBorderBrush(isDark = isDark, accentTint = accentTint),
                    shape = shape,
                ),
            content = content,
        )
    }
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentTint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(99.dp)
    val bgColor = when {
        accentTint != null && isDark -> accentTint.copy(alpha = 0.24f)
        accentTint != null -> accentTint.copy(alpha = 0.15f)
        isDark -> Color(0xFF1D2A33).copy(alpha = 0.80f)
        else -> Color.White.copy(alpha = 0.76f)
    }
    val borderColor = if (isDark) {
        (accentTint ?: Color.White).copy(alpha = if (accentTint != null) 0.35f else 0.16f)
    } else {
        Color.White.copy(alpha = 0.9f)
    }
    val textColor = MaterialTheme.colorScheme.onSurface

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = bgColor,
            contentColor = textColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = if (isDark) 0.dp else 2.dp,
        ) {
            Box(contentAlignment = Alignment.Center, content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = bgColor,
            contentColor = textColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = if (isDark) 0.dp else 2.dp,
        ) {
            Box(contentAlignment = Alignment.Center, content = content)
        }
    }
}

/**
 * Tactile rounded-square frosted glass tile displaying the individual product's symbol icon.
 */
@Composable
fun ProductIconTile(
    icon: String,
    accentColor: Color,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(12.dp)
    val tileFill = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.22f),
                Color(0xFF1E2B34).copy(alpha = 0.85f),
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                accentColor.copy(alpha = 0.13f),
            )
        )
    }
    val tileBorder = if (isDark) {
        accentColor.copy(alpha = 0.32f)
    } else {
        Color.White.copy(alpha = 0.95f)
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (isDark) 2.dp else 3.dp,
                shape = shape,
                ambientColor = accentColor.copy(alpha = 0.2f),
                spotColor = accentColor.copy(alpha = 0.2f),
            )
            .clip(shape)
            .background(tileFill)
            .border(1.dp, tileBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            fontSize = if (size < 38.dp) 18.sp else 21.sp,
        )
    }
}
