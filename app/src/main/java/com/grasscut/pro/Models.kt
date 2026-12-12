package com.grasscut.pro

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

data class AppPalette(
    val id: String,
    val isGlass: Boolean,
    val bg: Color,
    val bgTopGlow: Color,
    val bgBottomGlow: Color,
    val card: Color,
    val card2: Color,
    val border: Color,
    val borderHi: Color,
    val accent: Color,
    val accentHi: Color,
    val accentBg: Color,
    val onAccent: Color,
    val text: Color,
    val muted: Color,
    val amber: Color,
    val amberBg: Color,
    val red: Color,
    val redBg: Color,
    val flipTop: Color,
    val flipBot: Color,
    val navBg: Color,
    val sheetBg: Color,
    val qrInkHex: Int
)

val LiquidGlassPalette = AppPalette(
    id = "glass",
    isGlass = true,
    bg = Color(0xFF030712),
    bgTopGlow = Color(0x4438BDF8),
    bgBottomGlow = Color(0x336366F1),
    card = Color(0x16FFFFFF),
    card2 = Color(0x22FFFFFF),
    border = Color(0x2EFFFFFF),
    borderHi = Color(0x58FFFFFF),
    accent = Color(0xFFBAE6FD),
    accentHi = Color(0xFFE0F2FE),
    accentBg = Color(0x3338BDF8),
    onAccent = Color(0xFF03111F),
    text = Color(0xFFF8FAFC),
    muted = Color(0xFFA0AEC0),
    amber = Color(0xFFFDE68A),
    amberBg = Color(0x2AFDE68A),
    red = Color(0xFFFDA4AF),
    redBg = Color(0x28FDA4AF),
    flipTop = Color(0x28FFFFFF),
    flipBot = Color(0x660F172A),
    navBg = Color(0xC40F172A),
    sheetBg = Color(0xEA0A1120),
    qrInkHex = 0xFF0F172A.toInt()
)

val BlackRedPalette = AppPalette(
    id = "red",
    isGlass = false,
    bg = Color(0xFF000000),
    bgTopGlow = Color(0x28EF4444),
    bgBottomGlow = Color(0x00000000),
    card = Color(0xFF120809),
    card2 = Color(0xFF1C0D0F),
    border = Color(0x33EF4444),
    borderHi = Color(0x70F87171),
    accent = Color(0xFFEF4444),
    accentHi = Color(0xFFF87171),
    accentBg = Color(0x29EF4444),
    onAccent = Color(0xFFFFFFFF),
    text = Color(0xFFFEF2F2),
    muted = Color(0xFF9E8082),
    amber = Color(0xFFFBBF24),
    amberBg = Color(0x24FBBF24),
    red = Color(0xFFFB7185),
    redBg = Color(0x26FB7185),
    flipTop = Color(0xFF241012),
    flipBot = Color(0xFF100607),
    navBg = Color(0xF0120809),
    sheetBg = Color(0xFF100708),
    qrInkHex = 0xFF450A0A.toInt()
)

val BlackWhitePalette = AppPalette(
    id = "bw",
    isGlass = false,
    bg = Color(0xFF000000),
    bgTopGlow = Color(0x18FFFFFF),
    bgBottomGlow = Color(0x00000000),
    card = Color(0xFF0D0D0D),
    card2 = Color(0xFF181818),
    border = Color(0x24FFFFFF),
    borderHi = Color(0x5CFFFFFF),
    accent = Color(0xFFFFFFFF),
    accentHi = Color(0xFFFFFFFF),
    accentBg = Color(0x22FFFFFF),
    onAccent = Color(0xFF000000),
    text = Color(0xFFFFFFFF),
    muted = Color(0xFF8E8E93),
    amber = Color(0xFFD4D4D8),
    amberBg = Color(0x18FFFFFF),
    red = Color(0xFFE4E4E7),
    redBg = Color(0x18FFFFFF),
    flipTop = Color(0xFF202020),
    flipBot = Color(0xFF0E0E0E),
    navBg = Color(0xF00E0E0E),
    sheetBg = Color(0xFF0D0D0D),
    qrInkHex = 0xFF000000.toInt()
)

val EmeraldGreenPalette = AppPalette(
    id = "green",
    isGlass = false,
    bg = Color(0xFF000000),
    bgTopGlow = Color(0x2822C55E),
    bgBottomGlow = Color(0x00000000),
    card = Color(0xFF0B140E),
    card2 = Color(0xFF111F16),
    border = Color(0x264ADE80),
    borderHi = Color(0x584ADE80),
    accent = Color(0xFF22C55E),
    accentHi = Color(0xFF4ADE80),
    accentBg = Color(0x2422C55E),
    onAccent = Color(0xFF031509),
    text = Color(0xFFF2FBF5),
    muted = Color(0xFF7C9484),
    amber = Color(0xFFFBBF24),
    amberBg = Color(0x24FBBF24),
    red = Color(0xFFF87171),
    redBg = Color(0x22F87171),
    flipTop = Color(0xFF16281D),
    flipBot = Color(0xFF09120C),
    navBg = Color(0xF00B140E),
    sheetBg = Color(0xFF0A140E),
    qrInkHex = 0xFF052E16.toInt()
)

fun paletteFor(themeId: String): AppPalette = when (themeId) {
    "red" -> BlackRedPalette
    "bw" -> BlackWhitePalette
    "green" -> EmeraldGreenPalette
    else -> LiquidGlassPalette
}

val LocalAppPalette = staticCompositionLocalOf { LiquidGlassPalette }

@Composable
fun GrassCutTheme(themeId: String, content: @Composable () -> Unit) {
    val palette = paletteFor(themeId)
    val scheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        secondary = palette.accentHi,
        onSecondary = palette.onAccent,
        background = palette.bg,
        onBackground = palette.text,
        surface = palette.card,
        onSurface = palette.text,
        surfaceVariant = palette.card2,
        onSurfaceVariant = palette.muted,
        outline = palette.border,
        error = palette.red
    )
    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

fun AppPalette.backgroundBrush(): Brush = Brush.verticalGradient(
    colors = listOf(bgTopGlow.copy(alpha = if (isGlass) 0.28f else 0.14f), bg, bgBottomGlow.copy(alpha = if (isGlass) 0.22f else 0f))
)
