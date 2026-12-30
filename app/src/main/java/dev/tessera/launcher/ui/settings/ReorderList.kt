package dev.tessera.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.tessera.launcher.ui.motion.glide

fun <T> List<T>.moved(from: Int, to: Int): List<T> = if (from !in indices || to !in indices) this else toMutableList().apply { add(to, removeAt(from)) }

@Composable
fun ReorderList(
    rows: List<Pair<String, String>>,
    onOrder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable (String) -> Unit = {},
    trailing: @Composable (String) -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val step = with(LocalDensity.current) { ROW.toPx() }
    var order by remember(rows) { mutableStateOf(rows) }
    var held by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val save by rememberUpdatedState(onOrder)
    fun move(id: String, by: Int): Boolean {
        val from = order.indexOfFirst { it.first == id }
        val next = order.moved(from, from + by)
        if (next === order) return false
        order = next
        return true
    }
    fun lift(id: String) {
        held = id
        offset = 0f
        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }
    fun drop() {
        held = null
        offset = 0f
        save(order.map { it.first })
    }
    fun drag(id: String, amount: Float) {
        offset += amount
        while (offset > step / 2 && move(id, 1)) {
            offset -= step
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
        while (offset < -step / 2 && move(id, -1)) {
            offset += step
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
    Column(modifier) {
        order.forEach { (id, name) ->
            key(id) {
                val dragged = held == id
                Row(
                    Modifier
                        .zIndex(if (dragged) 1f else 0f)
                        .glide(!dragged)
                        .fillMaxWidth()
                        .height(ROW)
                        .graphicsLayer { translationY = if (dragged) offset else 0f }
                        .padding(vertical = 3.dp)
                        .background(if (dragged) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                        .pointerInput(id) {
                            detectDragGesturesAfterLongPress({ lift(id) }, ::drop, ::drop) { change, amount ->
                                change.consume()
                                drag(id, amount.y)
                            }
                        }
                        .semantics {
                            customActions = listOf(-1 to "Move up", 1 to "Move down").map { (by, label) ->
                                CustomAccessibilityAction(label) { move(id, by).also { if (it) save(order.map { row -> row.first }) } }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    leading(id)
                    Text(name, Modifier.weight(1f).padding(start = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                    trailing(id)
                    Box(
                        Modifier.size(56.dp).pointerInput(id) {
                            detectDragGestures(onDragStart = { lift(id) }, onDragEnd = ::drop, onDragCancel = ::drop) { change, amount ->
                                change.consume()
                                drag(id, amount.y)
                            }
                        },
                        Alignment.Center,
                    ) { Icon(Icons.Rounded.DragHandle, "Drag $name", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

private val ROW = 62.dp
