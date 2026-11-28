package com.martin.detox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Bg = Color(0xFF0B0F1A)
val CardBg = Color(0xFF151B2B)
val CardBorder = Color(0xFF232B40)
val Muted = Color(0xFF94A3B8)
val Good = Color(0xFF34D399)
val Bad = Color(0xFFF87171)

fun Kind.start() = Color(colors.first)
fun Kind.end() = Color(colors.second)
fun Kind.brush() = Brush.linearGradient(listOf(start(), end()))

fun Tier.color() = when (this) {
    Tier.BRONZE -> Color(0xFFD08C5B)
    Tier.SILVER -> Color(0xFFCBD5E1)
    Tier.GOLD -> Color(0xFFFACC15)
    Tier.DIAMOND -> Color(0xFF67E8F9)
}

/** Always dark: the gradients and glowing badges are designed for it. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF34D399), onPrimary = Color(0xFF052E1F),
            secondary = Color(0xFF22D3EE),
            background = Bg, surface = Bg, surfaceContainer = CardBg, surfaceContainerHigh = Color(0xFF1C2336),
            surfaceVariant = CardBg, onSurfaceVariant = Muted, outline = CardBorder,
        ),
        shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp)),
        content = content,
    )
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.clip(MaterialTheme.shapes.medium).background(CardBg), content = content)
}
