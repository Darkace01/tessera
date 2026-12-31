package dev.tessera.launcher.ui.tiles

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.Drawer
import dev.tessera.launcher.data.Glyph
import dev.tessera.launcher.ui.motion.GlyphIcon
import dev.tessera.launcher.ui.theme.Accents
import androidx.compose.runtime.compositionLocalOf

@Composable
fun accentColour(index: Int?): Color? {
    val accent = index?.let(Accents::getOrNull) ?: return null
    return if (MaterialTheme.colorScheme.background.luminance() < 0.4f) accent.onDark else accent.onLight
}

val LocalDrawerHue = compositionLocalOf<Int?> { null }

@Composable
fun Drawer.tint(): Color = accentColour(accent ?: LocalDrawerHue.current?.let { HUES[it % HUES.size] }) ?: MaterialTheme.colorScheme.primary

private val HUES = listOf(6, 8, 0, 7, 9, 3, 4, 1, 2)

@Composable
fun GlyphPicker(chosen: Glyph?, automatic: String, tint: Color, onPick: (Glyph?) -> Unit, modifier: Modifier = Modifier) {
    var taps by remember { mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme
    FlowRow(modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(4.dp), Arrangement.spacedBy(4.dp)) {
        FilterChip(chosen == null, { onPick(null) }, { Text(automatic) }, Modifier.fillMaxWidth())
        Glyph.entries.forEachIndexed { index, glyph ->
            val on = glyph == chosen
            val back by animateColorAsState(if (on) tint.copy(alpha = 0.22f) else Color.Transparent, label = "pick")
            Box(
                Modifier.size(48.dp).clip(MaterialTheme.shapes.medium).background(back)
                    .selectable(on, role = Role.RadioButton) {
                        taps++
                        onPick(glyph)
                    }
                    .semantics { contentDescription = glyph.title },
                Alignment.Center,
            ) { GlyphIcon(glyph, 28.dp, if (on) tint else colors.onSurface, trigger = if (on) taps else 0, wait = index * 30) }
        }
    }
}

@Composable
fun ColourPicker(chosen: Int?, onPick: (Int?) -> Unit) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        FilterChip(chosen == null, { onPick(null) }, { Text("Same as primary colour") })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Accents.forEachIndexed { index, accent -> Swatch(accentColour(index) ?: Color.Transparent, chosen == index, "${accent.name} colour") { onPick(index) } }
        }
    }
}

@Composable
fun Swatch(colour: Color, chosen: Boolean, label: String, onPick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).selectable(chosen, role = Role.RadioButton, onClick = onPick).semantics { contentDescription = label },
        Alignment.Center,
    ) {
        Box(
            Modifier.size(36.dp).then(if (chosen) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                .padding(5.dp).background(colour, CircleShape),
        )
    }
}
