package dev.tessera.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.apps.IconKind
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.AppPair
import dev.tessera.launcher.data.Glyph
import dev.tessera.launcher.data.IconShape
import dev.tessera.launcher.data.IconStyle
import dev.tessera.launcher.data.Mark
import dev.tessera.launcher.data.MarkStyle
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.isPair
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.theme.inkOn
import dev.tessera.launcher.ui.tiles.accentColour
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable
import java.util.Locale

private val Greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

val LocalAppGlyphs = compositionLocalOf { emptyMap<String, Glyph>() }

val LocalPairs = compositionLocalOf { emptyList<AppPair>() }

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

data class IconLook(val background: Boolean = false, val shape: IconShape = IconShape.Rounded, val marks: Map<String, Mark> = emptyMap())

val LocalIconLook = compositionLocalOf { IconLook() }

@Composable
fun AppIcon(entry: AppEntry, size: Dp, iconPack: String?, style: IconStyle, modifier: Modifier = Modifier, tint: Color? = null) {
    val pair = if (isPair(entry.key)) LocalPairs.current.firstOrNull { it.key == entry.key } else null
    if (pair != null) return PairIcon(pair, size, iconPack, style, modifier, tint)
    val colors = MaterialTheme.colorScheme
    val look = LocalIconLook.current
    val glyph = LocalAppGlyphs.current[entry.key]
    val mark = if (tint != null) null else look.marks[entry.key]
    val markColour = mark?.let { accentColour(it.colour) ?: colors.primary }
    val filled = mark?.style == MarkStyle.Filled
    val flat = filled || glyph != null || style == IconStyle.Lines || style == IconStyle.Accent
    val plate = filled || (tint == null && look.background && flat)
    val ink = when {
        filled && markColour != null -> inkOn(markColour)
        tint != null -> tint
        style == IconStyle.Accent -> colors.primary
        else -> colors.onBackground
    }
    val shape = RoundedCornerShape(look.shape.corner)
    val inner = if (plate || mark != null) 0.6f else 0.78f
    var frame = modifier.size(size)
    if (plate) frame = frame.background(if (filled && markColour != null) markColour else colors.surfaceContainerHighest, shape)
    if (mark?.style == MarkStyle.Border && markColour != null) frame = frame.border((size / 24).coerceIn(1.dp, 2.5.dp), markColour, shape)
    if (glyph != null) {
        Box(frame, Alignment.Center) { GlyphIcon(glyph, size * inner, ink, onAppear = false) }
        return
    }
    val icons = LocalContext.current.graph.icons
    val version by icons.version.collectAsStateWithLifecycle()
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val kind = when {
        flat -> IconKind.Mask
        look.background -> IconKind.Full
        colors.background.luminance() < 0.2f -> IconKind.BareOnDark
        else -> IconKind.BareOnLight
    }
    val loaded by produceState(icons.cached(entry, iconPack, pixels, kind), entry.key, iconPack, pixels, kind, version) {
        value = icons.cached(entry, iconPack, pixels, kind) ?: icons.load(entry, iconPack, pixels, kind) ?: value
    }
    val icon = loaded
    val instant = remember { icon != null }
    val shown by animateFloatAsState(if (icon != null || instant || LocalMotion.current == Motion.Off) 1f else 0.4f, label = "icon")
    if (icon == null) {
        Box(modifier.size(size).padding(size / 6).clip(CircleShape).background(colors.surfaceVariant))
        return
    }
    Box(frame.alpha(shown), Alignment.Center) {
        val filter = when {
            icon.isMask -> ColorFilter.tint(ink)
            style == IconStyle.Colour -> null
            else -> Greyscale
        }
        Image(icon.bitmap, null, Modifier.size(size * (if (kind == IconKind.Full && mark == null) 0.94f else inner)).then(if (icon.square) Modifier.clip(shape) else Modifier), colorFilter = filter)
        if (entry.isWork && !icon.badged) Icon(
            Icons.Rounded.Work,
            null,
            Modifier.align(Alignment.BottomStart).size(size * 0.32f).background(colors.background, CircleShape).padding(size * 0.05f),
            tint = colors.primary,
        )
    }
}

@Composable
private fun PairIcon(pair: AppPair, size: Dp, iconPack: String?, style: IconStyle, modifier: Modifier, tint: Color?) {
    val apps = LocalContext.current.graph.apps
    val installed by apps.installed.collectAsStateWithLifecycle()
    val members = remember(pair, installed) { pair.members.mapNotNull(apps::find) }
    Box(modifier.size(size)) {
        members.forEachIndexed { index, app -> AppIcon(app, size * 0.56f, iconPack, style, Modifier.align(if (index == 0) Alignment.TopStart else Alignment.BottomEnd), tint) }
    }
}

@Composable
fun ActionRow(
    title: String,
    icon: ImageVector? = null,
    detail: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), tint = if (tint == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.onSurfaceVariant else tint)
        Column(Modifier.weight(1f)) {
            Text(title, color = tint, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        trailing()
    }
}

@Composable
fun TextPrompt(title: String, initial: String, confirm: String, allowEmpty: Boolean = false, limit: Int = 40, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val field = rememberTextFieldState(initial)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(field, Modifier.fillMaxWidth(), lineLimits = if (limit > 40) TextFieldLineLimits.Default else TextFieldLineLimits.SingleLine, inputTransformation = InputTransformation.maxLength(limit)) },
        confirmButton = {
            TextButton({ onConfirm(field.text.toString().trim()); onDismiss() }, enabled = allowEmpty || field.text.isNotBlank()) { Text(confirm) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
