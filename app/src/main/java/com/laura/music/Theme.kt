package com.laura.music

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF090A0D)
val Surf = Color(0xFF12141A)
val Raised = Color(0xFF1A1D25)
val Lime = Color(0xFFB7F36B)
val Violet = Color(0xFFA78BFA)
val Ink = Color(0xFFF7F7F5)
val Muted = Color(0xFF9295A0)

@Composable
fun LauraTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lime, onPrimary = Bg, secondary = Violet, background = Bg, onBackground = Ink,
            surface = Surf, onSurface = Ink, onSurfaceVariant = Muted,
            surfaceContainer = Surf, surfaceContainerLow = Raised, surfaceContainerHigh = Raised,
            secondaryContainer = Raised, onSecondaryContainer = Lime
        ),
        typography = base.copy(
            headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
            headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
        ),
        content = content
    )
}
