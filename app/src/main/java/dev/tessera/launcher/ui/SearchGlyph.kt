package dev.tessera.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import dev.tessera.launcher.ui.motion.lively

@Composable
fun SearchGlyph(
    size: Dp,
    modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    accent: Color = MaterialTheme.colorScheme.primary,
    active: Boolean = false,
) {
    val turn by animateFloatAsState(if (active) 90f else 0f, lively(), label = "search")
    Canvas(modifier.size(size)) {
        val unit = this.size.minDimension / 24
        val line = 2.6f * unit
        val centre = Offset(10.4f * unit, 10.4f * unit)
        val radius = 7f * unit
        rotate(turn) {
            drawArc(ink, 75f, 300f, false, centre - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(line, cap = StrokeCap.Round))
            drawLine(accent, Offset(16.6f * unit, 16.6f * unit), Offset(20.6f * unit, 20.6f * unit), line * 1.35f, StrokeCap.Round)
            drawCircle(accent, 1.9f * unit, centre)
        }
    }
}
