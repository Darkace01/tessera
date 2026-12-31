package dev.tessera.launcher.ui.cards

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.round
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

fun dropPlace(slots: List<Rect>, from: Int, at: Offset): Int {
    val held = slots.getOrNull(from) ?: return from
    if (at.y > slots.maxOf { it.bottom }) return slots.lastIndex
    if (at.y < slots.minOf { it.top }) return 0
    val over = slots.indexOfFirst { it.contains(at) }
    if (over < 0 || over == from) return from
    val slot = slots[over]
    val beside = slot.top < held.bottom && held.top < slot.bottom
    val past = when {
        beside && over > from -> at.x > slot.center.x
        beside -> at.x < slot.center.x
        over > from -> at.y > slot.center.y
        else -> at.y < slot.center.y
    }
    return if (past) over else from
}

class CardDragState(private val scroll: ScrollState, private val scope: CoroutineScope) {
    var held by mutableStateOf<String?>(null)
        private set
    var dragging by mutableStateOf(false)
        private set
    private var spot by mutableStateOf(Offset.Zero)
    private var rest by mutableStateOf(Offset.Zero)
    private var slots by mutableStateOf(emptyMap<String, Rect>())
    private var armed: String? = null
    private var grab = Offset.Zero
    private var finger = Offset.Zero
    private var swappedAt: Offset? = null
    private var settling: Job? = null
    internal var pointerDown = false
    internal var pane: LayoutCoordinates? = null
    internal var board: LayoutCoordinates? = null
    internal var still = false
    internal var ids: List<String> = emptyList()
    internal lateinit var onLift: () -> Unit
    internal lateinit var onMove: (Int, Int) -> Unit
    internal lateinit var onSettle: () -> Unit

    val isArmed get() = armed != null

    fun arm(id: String) {
        if (pointerDown) armed = id
    }

    fun place(id: String, slot: Rect) {
        if (slots[id] != slot) slots = slots + (id to slot)
    }

    fun forget(id: String) {
        slots = slots - id
    }

    fun shift(id: String): Offset = when {
        id != held -> Offset.Zero
        dragging -> spot - grab - (slots[id]?.topLeft ?: Offset.Zero)
        else -> rest
    }

    internal fun move(to: Offset) {
        finger = to
        locate()
        if (!dragging) {
            val id = armed ?: return
            settling?.cancel()
            grab = spot - (slots[id]?.topLeft ?: return)
            swappedAt = null
            held = id
            dragging = true
            onLift()
        }
        reorder()
    }

    private fun locate() {
        val area = pane?.takeIf { it.isAttached } ?: return
        spot = board?.takeIf { it.isAttached }?.localPositionOf(area, finger) ?: return
    }

    private fun reorder() {
        if (swappedAt?.let { (it - spot).getDistance() < SETTLED } == true) return
        val order = ids
        val from = order.indexOf(held)
        val bounds = order.map { slots[it] ?: return }
        val to = dropPlace(bounds, from, spot)
        if (from < 0 || to == from) return
        swappedAt = spot
        onMove(from, to)
    }

    internal suspend fun scrollNearEdge(top: Float, bottom: Float, step: Float) {
        val height = pane?.takeIf { it.isAttached }?.size?.height ?: return
        val start = top + EDGE_SHARE * height
        val end = height - bottom - EDGE_SHARE * height
        val amount = when {
            finger.y < start -> -step * ((start - finger.y) / (EDGE_SHARE * height)).coerceAtMost(1f)
            finger.y > end -> step * ((finger.y - end) / (EDGE_SHARE * height)).coerceAtMost(1f)
            else -> return
        }
        if (scroll.scrollBy(amount) == 0f) return
        locate()
        reorder()
    }

    internal fun release() {
        armed = null
        pointerDown = false
        val id = held
        if (!dragging || id == null) return
        rest = shift(id)
        dragging = false
        onSettle()
        if (still) {
            held = null
            return
        }
        settling = scope.launch {
            animate(Offset.VectorConverter, rest, Offset.Zero, animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { value, _ -> rest = value }
            held = null
        }
    }

    private companion object {
        const val SETTLED = 24f
        const val EDGE_SHARE = 0.12f
    }
}

fun Modifier.cardBoard(state: CardDragState): Modifier = onPlaced { state.board = it }

fun Modifier.cardSlot(state: CardDragState, id: String): Modifier =
    onPlaced { state.place(id, it.boundsInParent()) }.offset { state.shift(id).round() }

fun Modifier.cardDrag(state: CardDragState): Modifier = onPlaced { state.pane = it }.pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.pointerDown = true
        var origin: Offset? = null
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (state.isArmed) {
                    val start = origin ?: change.previousPosition.also { origin = it }
                    if (state.dragging || (change.position - start).getDistance() > viewConfiguration.touchSlop) {
                        state.move(change.position)
                        change.consume()
                    }
                }
                if (!change.pressed) break
            }
        } finally {
            state.release()
        }
    }
}
