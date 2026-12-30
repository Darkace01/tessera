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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tessera.launcher.data.AppFont
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.ThemeMode
import dev.tessera.launcher.ui.motion.LocalMotion

data class Accent(val name: String, val onDark: Color, val onLight: Color)

val Accents = listOf(
    Accent("Ember", Color(0xFFFF7A45), Color(0xFFB83E0C)),
    Accent("Moss", Color(0xFF8FC46B), Color(0xFF3F6B22)),
    Accent("Lagoon", Color(0xFF5CC4CF), Color(0xFF086873)),
    Accent("Iris", Color(0xFFA9A4FF), Color(0xFF4B44B8)),
    Accent("Rose", Color(0xFFFF8FA8), Color(0xFFAE2A4B)),
    Accent("Mono", Color(0xFFF3F1EC), Color(0xFF17181A)),
)
const val WALLPAPER_ACCENT = -1

@Composable
fun isDark(mode: ThemeMode) = when (mode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light, ThemeMode.Sun -> false
    else -> true
}

@Composable
fun TesseraTheme(mode: ThemeMode, accent: Int, font: AppFont, textScale: Float = 1f, motion: Motion = Motion.Gentle, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    val context = LocalContext.current
    val dynamic = accent == WALLPAPER_ACCENT && Build.VERSION.SDK_INT >= 31
    val primary = when {
        dynamic && dark -> dynamicDarkColorScheme(context).primary
        dynamic -> dynamicLightColorScheme(context).primary
        else -> Accents.getOrElse(accent) { Accents[0] }.let { if (dark) it.onDark else it.onLight }
    }
    val onPrimary = if (primary.luminance() > 0.35f) Color(0xFF121314) else Color.White
    val colors = if (dark) {
        val base = when (mode) {
            ThemeMode.Black -> Color.Black
            ThemeMode.Calm -> Color(0xFF1C1E21)
            else -> Color(0xFF0E0F11)
        }
        val calm = mode == ThemeMode.Calm
        val ink = Color(if (calm) 0xFFC2C4C7 else 0xFFF3F1EC)
        fun lift(value: Long) = lerp(Color(value), Color.White, if (calm) 0.06f else 0f)
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(base, primary, 0.28f),
            onPrimaryContainer = ink,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = lerp(base, primary, 0.22f),
            onSecondaryContainer = ink,
            tertiaryContainer = lerp(base, primary, 0.22f),
            onTertiaryContainer = ink,
            background = base,
            onBackground = ink,
            surface = base,
            onSurface = ink,
            surfaceVariant = lift(0xFF24262A),
            onSurfaceVariant = Color(if (calm) 0xFF9A9DA2 else 0xFFA9ABB0),
            surfaceContainerLowest = base,
            surfaceContainerLow = lift(0xFF16181B),
            surfaceContainer = lift(0xFF1A1C1F),
            surfaceContainerHigh = lift(0xFF222428),
            surfaceContainerHighest = lift(0xFF2B2E32),
            outline = Color(0xFF6C6F75),
            outlineVariant = Color(0xFF33363B),
        )
    } else {
        val sun = mode == ThemeMode.Sun
        fun tone(plain: Long, warm: Long) = Color(if (sun) warm else plain)
        val base = tone(0xFFF3F4F5, 0xFFF6E7C1)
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
            surfaceVariant = tone(0xFFE2E4E7, 0xFFEBD9AC),
            onSurfaceVariant = tone(0xFF55585E, 0xFF5A4E33),
            surfaceContainerLowest = tone(0xFFFFFFFF, 0xFFFFF8E6),
            surfaceContainerLow = tone(0xFFFFFFFF, 0xFFFFF8E6),
            surfaceContainer = tone(0xFFFFFFFF, 0xFFFFF5DC),
            surfaceContainerHigh = tone(0xFFE9EBED, 0xFFEEDDB2),
            surfaceContainerHighest = tone(0xFFDFE1E4, 0xFFE6D3A3),
            outline = Color(0xFF7B7E84),
            outlineVariant = Color(0xFFD3D6DA),
        )
    }
    MaterialTheme(
        colorScheme = colors.eased(motion != Motion.Off),
        shapes = Shapes(
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        typography = Typography(
            displayLarge = TextStyle(fontWeight = FontWeight.Light, fontSize = 64.sp, lineHeight = 68.sp, letterSpacing = (-2).sp, fontFeatureSettings = "tnum"),
            titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
            labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 15.sp),
        ).withFont(font.family).scaledBy(textScale),
        content = { CompositionLocalProvider(LocalContentColor provides colors.onBackground, LocalMotion provides motion, content = content) },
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
