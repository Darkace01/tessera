package dev.tessera.launcher.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.AppFont
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.ThemeMode
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.touch.Haptics
import dev.tessera.launcher.ui.touch.LocalTouch

data class Accent(val name: String, val onDark: Color, val onLight: Color)

val Accents = listOf(
    Accent("Ember", Color(0xFFFF7A45), Color(0xFFB83E0C)),
    Accent("Moss", Color(0xFF8FC46B), Color(0xFF3F6B22)),
    Accent("Lagoon", Color(0xFF5CC4CF), Color(0xFF086873)),
    Accent("Iris", Color(0xFFA9A4FF), Color(0xFF4B44B8)),
    Accent("Rose", Color(0xFFFF8FA8), Color(0xFFAE2A4B)),
    Accent("Mono", Color(0xFFF3F1EC), Color(0xFF17181A)),
    Accent("Sun", Color(0xFFF5C542), Color(0xFF7A5B00)),
    Accent("Sky", Color(0xFF6FB6FF), Color(0xFF1A5FA8)),
    Accent("Mint", Color(0xFF5FE0A8), Color(0xFF0B6B45)),
    Accent("Violet", Color(0xFFD58CFF), Color(0xFF7D2FA8)),
)
const val WALLPAPER_ACCENT = -1
const val CUSTOM_ACCENT = -2

fun inkOn(color: Color): Color = if (color.luminance() > 0.35f) Color(0xFF121314) else Color.White

fun contrast(a: Color, b: Color): Float {
    val first = a.luminance() + 0.05f
    val second = b.luminance() + 0.05f
    return maxOf(first, second) / minOf(first, second)
}

fun legible(color: Color, base: Color): Color {
    val towards = if (base.luminance() < DARK_LIMIT) Color.White else Color.Black
    return (0..20).firstNotNullOfOrNull { step -> lerp(color, towards, step / 20f).takeIf { contrast(it, base) >= 4f } } ?: towards
}

private const val DARK_LIMIT = 0.2f

@Composable
fun isDark(mode: ThemeMode, backdrop: Int? = null) = when {
    backdrop != null -> Color(backdrop).luminance() < DARK_LIMIT
    mode == ThemeMode.System -> isSystemInDarkTheme()
    else -> mode != ThemeMode.Light && mode != ThemeMode.Sun
}

@Composable
fun TesseraTheme(mode: ThemeMode, accent: Int, font: AppFont, textScale: Float = 1f, motion: Motion = Motion.Gentle, customAccent: Int? = null, backdrop: Int? = null, touch: Float = 0f, corners: Int = 20, content: @Composable () -> Unit) {
    val dark = isDark(mode, backdrop)
    val ground = backdrop?.let { Color(it) }
    val context = LocalContext.current
    val haptics = remember(context) { Haptics(context) }
    SideEffect { haptics.strength = touch }
    val dynamic = accent == WALLPAPER_ACCENT && Build.VERSION.SDK_INT >= 31
    val chosen = when {
        accent == CUSTOM_ACCENT && customAccent != null -> Color(customAccent)
        dynamic && dark -> dynamicDarkColorScheme(context).primary
        dynamic -> dynamicLightColorScheme(context).primary
        else -> Accents.getOrElse(accent) { Accents[0] }.let { if (dark) it.onDark else it.onLight }
    }
    val base = when {
        ground != null -> ground
        dark -> when (mode) {
            ThemeMode.Black -> Color.Black
            ThemeMode.Calm -> Color(0xFF1C1E21)
            else -> Color(0xFF0E0F11)
        }
        else -> if (mode == ThemeMode.Sun) Color(0xFFF6E7C1) else Color(0xFFF3F4F5)
    }
    val primary = if (accent == CUSTOM_ACCENT || ground != null) legible(chosen, base) else chosen
    val onPrimary = inkOn(primary)
    val colors = if (dark) {
        val calm = mode == ThemeMode.Calm && ground == null
        val ink = Color(if (calm) 0xFFC2C4C7 else 0xFFF3F1EC)
        fun lift(value: Long, share: Float) = if (ground != null) lerp(ground, Color.White, share) else lerp(Color(value), Color.White, if (calm) 0.06f else 0f)
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(base, primary, 0.28f),
            onPrimaryContainer = ink,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = lerp(base, primary, 0.32f),
            onSecondaryContainer = ink,
            tertiaryContainer = lerp(base, primary, 0.22f),
            onTertiaryContainer = ink,
            background = base,
            onBackground = ink,
            surface = base,
            onSurface = ink,
            surfaceVariant = lift(0xFF24262A, 0.1f),
            onSurfaceVariant = if (ground != null) lerp(ground, ink, 0.7f) else Color(if (calm) 0xFF9A9DA2 else 0xFFA9ABB0),
            surfaceContainerLowest = base,
            surfaceContainerLow = lift(0xFF16181B, 0.035f),
            surfaceContainer = lift(0xFF1A1C1F, 0.055f),
            surfaceContainerHigh = lift(0xFF222428, 0.09f),
            surfaceContainerHighest = lift(0xFF2B2E32, 0.13f),
            outline = lift(0xFF6C6F75, 0.42f),
            outlineVariant = lift(0xFF33363B, 0.17f),
        )
    } else {
        val sun = mode == ThemeMode.Sun
        fun tone(cool: Long, warm: Long, share: Float) = when {
            ground == null -> Color(if (sun) warm else cool)
            share < 0 -> lerp(ground, Color.White, -share)
            else -> lerp(ground, Color.Black, share)
        }
        val ink = Color(0xFF17181A)
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(base, primary, 0.2f),
            onPrimaryContainer = ink,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = lerp(base, primary, 0.16f),
            onSecondaryContainer = ink,
            tertiaryContainer = lerp(base, primary, 0.16f),
            onTertiaryContainer = ink,
            background = base,
            onBackground = ink,
            surface = base,
            onSurface = ink,
            surfaceVariant = tone(0xFFE2E4E7, 0xFFEBD9AC, 0.07f),
            onSurfaceVariant = tone(0xFF55585E, 0xFF5A4E33, 0.68f),
            surfaceContainerLowest = tone(0xFFFFFFFF, 0xFFFFF8E6, -0.6f),
            surfaceContainerLow = tone(0xFFFFFFFF, 0xFFFFF8E6, -0.6f),
            surfaceContainer = tone(0xFFFFFFFF, 0xFFFFF5DC, -0.5f),
            surfaceContainerHigh = tone(0xFFE9EBED, 0xFFEEDDB2, 0.05f),
            surfaceContainerHighest = tone(0xFFDFE1E4, 0xFFE6D3A3, 0.1f),
            outline = Color(0xFF7B7E84),
            outlineVariant = Color(0xFFD3D6DA),
        )
    }
    MaterialTheme(
        colorScheme = colors.eased(motion != Motion.Off),
        shapes = Shapes(
            small = RoundedCornerShape((corners * 0.4f).dp),
            medium = RoundedCornerShape((corners * 0.7f).dp),
            large = RoundedCornerShape(corners.dp),
            extraLarge = RoundedCornerShape((corners * 1.4f).dp),
        ),
        typography = Typography(
            displayLarge = TextStyle(fontWeight = FontWeight.Light, fontSize = 64.sp, lineHeight = 68.sp, letterSpacing = (-2).sp, fontFeatureSettings = "tnum"),
            titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
            labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 15.sp),
        ).withFont(font.family).scaledBy(textScale),
        content = { CompositionLocalProvider(LocalContentColor provides colors.onBackground, LocalMotion provides motion, LocalTouch provides haptics, LocalHapticFeedback provides haptics, content = content) },
    )
}

@Composable
private fun ColorScheme.eased(on: Boolean): ColorScheme {
    if (!on) return this
    @Composable
    fun ease(color: Color) = animateColorAsState(color, tween(350), label = "theme").value
    return copy(
        primary = ease(primary),
        onPrimary = ease(onPrimary),
        primaryContainer = ease(primaryContainer),
        secondaryContainer = ease(secondaryContainer),
        background = ease(background),
        onBackground = ease(onBackground),
        surface = ease(surface),
        onSurface = ease(onSurface),
        onSurfaceVariant = ease(onSurfaceVariant),
        surfaceContainerLow = ease(surfaceContainerLow),
        surfaceContainer = ease(surfaceContainer),
        surfaceContainerHigh = ease(surfaceContainerHigh),
        surfaceContainerHighest = ease(surfaceContainerHighest),
    )
}
