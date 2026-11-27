package com.javn.carwash.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JavnColors = darkColorScheme(
    primary = Mint,
    onPrimary = Black,
    secondary = Neon,
    onSecondary = Black,
    tertiary = Purple,
    onTertiary = Black,
    background = Black,
    onBackground = TextMain,
    surface = CardBg,
    onSurface = TextMain,
    surfaceVariant = CardBgHigh,
    onSurfaceVariant = TextMuted,
    outline = Border,
    outlineVariant = Border,
    error = Bad,
    onError = Black,
)

private val JavnShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

/** La app es siempre oscura, igual que la web (tema glassmorphism con acento menta). */
@Composable
fun JavnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JavnColors,
        typography = Typography(),
        shapes = JavnShapes,
        content = content,
    )
}
