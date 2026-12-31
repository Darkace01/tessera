package dev.tessera.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Settings
import kotlinx.coroutines.CompletableDeferred

class Opening(val entry: AppEntry, val from: Rect) {
    val covered = CompletableDeferred<Unit>()
}

const val OPENING_LIMIT = 1500L
private const val COVERED = 0.9f
private val Opens = tween<Float>(300, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))

fun growing(from: Rect, size: Size, progress: Float): Rect = lerp(from, Rect(Offset.Zero, size), progress)

@Composable
fun OpeningApp(opening: () -> Opening?, settings: Settings) {
    val current = opening() ?: return
    key(current) {
        val grown = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            grown.animateTo(1f, Opens) { if (value >= COVERED) current.covered.complete(Unit) }
            current.covered.complete(Unit)
        }
        val colour = MaterialTheme.colorScheme.surfaceContainerHigh
        val side = with(LocalDensity.current) { minOf(current.from.width, current.from.height).toDp() }
        Box(
            Modifier.fillMaxSize().drawWithContent {
                if (opening() == null) return@drawWithContent
                val area = growing(current.from, size, grown.value)
                val corner = 28.dp.toPx().coerceAtMost(area.minDimension / 2) * (1 - grown.value)
                drawRoundRect(colour, area.topLeft, area.size, CornerRadius(corner), alpha = (grown.value * 6).coerceAtMost(1f))
                drawContent()
            },
        ) {
            AppIcon(
                current.entry, side, settings.iconPack, settings.iconStyle,
                Modifier.layout { measurable, constraints ->
                    val icon = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        icon.placeWithLayer(0, 0) {
                            val centre = growing(current.from, room, grown.value).center
                            translationX = centre.x - icon.width / 2
                            translationY = centre.y - icon.height / 2
                            scaleX = 1 + grown.value * 0.5f
                            scaleY = scaleX
                        }
                    }
                },
            )
        }
    }
}
