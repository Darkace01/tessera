package dev.tessera.launcher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.TourMove
import dev.tessera.launcher.data.TourStep
import dev.tessera.launcher.data.outcome
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.motion.Swap
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.TextButton

@Composable
fun TourCard(steps: List<TourStep>, at: Int, settings: Settings, onNext: () -> Unit, onFinish: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.widthIn(max = 420.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surfaceContainerHighest,
        contentColor = colors.onSurface,
        shadowElevation = 10.dp,
    ) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp), Arrangement.spacedBy(10.dp)) {
            Swap(steps.getOrNull(at)) { step ->
                Row(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                    if (step != null) MovePicture(step.move)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                        Text(step?.title ?: "You're ready", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (step == null) "Everything can be changed in Settings, and you can take this tour again from there." else listOfNotNull(step.text, step.outcome(settings)).joinToString(" "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            LinearProgressIndicator({ at.toFloat() / steps.size }, Modifier.fillMaxWidth(), drawStopIndicator = {})
            if (at < steps.size) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    TextButton(onFinish) { Text("Skip tour") }
                    TextButton(onNext) { Text("Next") }
                }
            } else {
                Button(onFinish, Modifier.fillMaxWidth()) { Text("Start using Tessera") }
            }
        }
    }
}

@Composable
private fun MovePicture(move: TourMove) {
    val colors = MaterialTheme.colorScheme
    val time by if (LocalMotion.current == Motion.Off) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "tour").animateFloat(0f, 1f, infiniteRepeatable(tween(1_700, easing = LinearEasing), RepeatMode.Restart), "tour")
    }
    val (from, to) = when (move) {
        TourMove.Tap, TourMove.Hold -> Offset(0.5f, 0.6f) to Offset(0.5f, 0.6f)
        TourMove.HoldCorner -> Offset(0.8f, 0.88f) to Offset(0.8f, 0.88f)
        TourMove.Up -> Offset(0.5f, 0.88f) to Offset(0.5f, 0.3f)
        TourMove.DownLeft -> Offset(0.26f, 0.25f) to Offset(0.26f, 0.72f)
        TourMove.DownRight -> Offset(0.74f, 0.25f) to Offset(0.74f, 0.72f)
        TourMove.Right -> Offset(0.2f, 0.5f) to Offset(0.8f, 0.5f)
        TourMove.Left -> Offset(0.8f, 0.5f) to Offset(0.2f, 0.5f)
    }
    Canvas(Modifier.size(56.dp, 100.dp)) {
        val line = 2.dp.toPx()
        drawRoundRect(colors.outline, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(12.dp.toPx()), style = Stroke(line))
        drawRoundRect(colors.outlineVariant, Offset(size.width * 0.12f, size.height * 0.82f), Size(size.width * 0.76f, size.height * 0.12f), CornerRadius(5.dp.toPx()))
        val travel = ((time - 0.2f) / 0.5f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val shown = minOf(time / 0.15f, (1 - time) / 0.15f, 1f).coerceAtLeast(0f)
        val finger = lerp(from, to, travel).let { Offset(it.x * size.width, it.y * size.height) }
        val radius = 7.dp.toPx()
        if (from != to) drawLine(colors.primary.copy(alpha = shown * 0.35f), Offset(from.x * size.width, from.y * size.height), finger, radius)
        drawCircle(colors.primary.copy(alpha = shown), radius, finger)
        when (move) {
            TourMove.Tap -> drawCircle(colors.primary.copy(alpha = shown * (1 - travel)), radius * (1 + travel), finger, style = Stroke(line))
            TourMove.Hold, TourMove.HoldCorner -> drawArc(
                colors.primary.copy(alpha = shown), -90f, 360 * travel, false, finger - Offset(radius * 1.6f, radius * 1.6f), Size(radius * 3.2f, radius * 3.2f), style = Stroke(line),
            )
            else -> Unit
        }
    }
}
