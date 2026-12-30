package dev.tessera.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Glyph
import dev.tessera.launcher.data.IconStyle
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.motion.LocalMotion
import java.util.Locale

private val Greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

val LocalAppGlyphs = compositionLocalOf { emptyMap<String, Glyph>() }

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
fun AppIcon(entry: AppEntry, size: Dp, iconPack: String?, style: IconStyle, modifier: Modifier = Modifier) {
    LocalAppGlyphs.current[entry.key]?.let { glyph ->
        val colors = MaterialTheme.colorScheme
        val framed = style == IconStyle.Mono || style == IconStyle.Colour
        Box(modifier.size(size).then(if (framed) Modifier.background(colors.surfaceContainerHighest, RoundedCornerShape(28)) else Modifier), Alignment.Center) {
            GlyphIcon(glyph, size * (if (framed) 0.62f else 0.76f), colors.onBackground, onAppear = false)
        }
        return
    }
    val icons = LocalContext.current.graph.icons
    val version by icons.version.collectAsStateWithLifecycle()
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val mask = style == IconStyle.Lines || style == IconStyle.Mono
    val loaded by produceState(icons.cached(entry, iconPack, pixels, mask), entry.key, iconPack, pixels, mask, version) {
        value = icons.cached(entry, iconPack, pixels, mask) ?: icons.load(entry, iconPack, pixels, mask) ?: value
    }
    val icon = loaded
    val instant = remember { icon != null }
    val shown by animateFloatAsState(if (icon != null || instant || LocalMotion.current == Motion.Off) 1f else 0.4f, label = "icon")
    val colors = MaterialTheme.colorScheme
    when {
        icon == null -> Box(modifier.size(size).padding(size / 6).clip(CircleShape).background(colors.surfaceVariant))
        icon.isMask -> Box(
            modifier.size(size).alpha(shown).then(if (style == IconStyle.Mono) Modifier.background(colors.surfaceContainerHighest, RoundedCornerShape(28)) else Modifier),
            Alignment.Center,
        ) {
            Image(icon.bitmap, null, Modifier.size(size * (if (style == IconStyle.Mono) 0.56f else 0.7f)), colorFilter = ColorFilter.tint(colors.onBackground))
            if (entry.isWork) Icon(
                Icons.Rounded.Work,
                null,
                Modifier.align(Alignment.BottomStart).size(size * 0.32f).background(colors.background, CircleShape).padding(size * 0.05f),
                tint = colors.primary,
            )
        }
        else -> Image(icon.bitmap, null, modifier.size(size).alpha(shown), colorFilter = if (style == IconStyle.Colour) null else Greyscale)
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
