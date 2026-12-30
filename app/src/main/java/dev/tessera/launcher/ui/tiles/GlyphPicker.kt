package dev.tessera.launcher.ui.tiles

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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

@Composable
fun accentColour(index: Int?): Color? {
    val accent = index?.let(Accents::getOrNull) ?: return null
    return if (MaterialTheme.colorScheme.background.luminance() < 0.4f) accent.onDark else accent.onLight
}

@Composable
fun Drawer.tint(): Color = accentColour(accent) ?: MaterialTheme.colorScheme.primary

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
    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        FilterChip(chosen == null, { onPick(null) }, { Text("Theme") }, Modifier.padding(horizontal = 6.dp))
        Accents.forEachIndexed { index, accent ->
            val on = chosen == index
            Box(
                Modifier.size(42.dp).clip(CircleShape).selectable(on, role = Role.RadioButton) { onPick(index) }.semantics { contentDescription = "${accent.name} colour" },
                Alignment.Center,
            ) {
                Box(
                    Modifier.size(30.dp).then(if (on) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                        .padding(5.dp).background(accentColour(index) ?: Color.Transparent, CircleShape),
                )
            }
        }
    }
}
