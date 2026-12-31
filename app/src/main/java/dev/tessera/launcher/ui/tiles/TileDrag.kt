package dev.tessera.launcher.ui.tiles

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates

const val FAVOURITES = "favourites"

data class TileRef(val section: String, val key: String?) {
    val id get() = if (key == null) "h|$section" else "t|$section|$key"

    companion object {
        fun parse(id: Any): TileRef? {
            val parts = (id as? String)?.split('|', limit = 3) ?: return null
            return when (parts[0]) {
                "h" -> TileRef(parts[1], null)
                "t" -> TileRef(parts[1], parts[2])
                else -> null
            }
        }
    }
}

class TileDragState(private val grid: LazyGridState) {
    var dragging by mutableStateOf<TileRef?>(null)
        private set
    var position by mutableStateOf(Offset.Zero)
        private set
    var target by mutableStateOf<TileRef?>(null)
        private set
    var startedLeft = false
        internal set
    var pointerDown = false
        internal set
    internal var armed: TileRef? = null
    internal var pane: LayoutCoordinates? = null
    internal var dock: LayoutCoordinates? = null
    internal var shift: (TileRef) -> Float = { 0f }
    internal val docked = HashMap<String, LayoutCoordinates>()
    internal val packed = HashMap<TileRef, LayoutCoordinates>()
    lateinit var onDrop: (TileRef, TileRef) -> Unit
    lateinit var onHold: (TileRef) -> Unit
    lateinit var onArm: (TileRef) -> Unit
    lateinit var onPass: (String, String) -> Unit
    lateinit var onSettle: () -> Unit

    fun hold(ref: TileRef) {
        if (pointerDown) {
            armed = ref
            onArm(ref)
        } else {
            onHold(ref)
        }
    }

    internal fun move(to: Offset) {
        dragging = armed
        position = to
        retarget()
    }

    fun retarget() {
        val held = dragging ?: return
        if (held.key == null) {
            hit(position)?.let { TileRef.parse(it.key) }?.takeIf { it.section != held.section }?.let { onPass(held.section, it.section) }
            return
        }
        target = dockHit(position) ?: packed.entries.firstOrNull { (_, item) -> boundsOf(item)?.contains(position) == true }?.key ?: hit(position)?.let { TileRef.parse(it.key) }
    }

    internal fun release() {
        val source = armed
        val destination = target
        val moved = dragging != null
        reset()
        if (source == null) return
        if (!moved) onHold(source) else if (source.key != null && destination != null && destination != source) onDrop(source, destination)
    }

    internal fun reset() {
        if (dragging?.key == null && dragging != null) onSettle()
        armed = null
        dragging = null
        target = null
        pointerDown = false
    }

    private fun boundsOf(item: LayoutCoordinates?): Rect? {
        val area = pane?.takeIf { it.isAttached } ?: return null
        return item?.takeIf { it.isAttached }?.let { area.localBoundingBoxOf(it) }
    }

    private fun dockHit(at: Offset): TileRef? {
        if (boundsOf(dock)?.contains(at) != true) return null
        return TileRef(FAVOURITES, docked.entries.firstOrNull { (_, item) -> boundsOf(item)?.contains(at) == true }?.key)
    }

    private fun hit(at: Offset): LazyGridItemInfo? {
        val y = at.y + grid.layoutInfo.viewportStartOffset
        return grid.layoutInfo.visibleItemsInfo.firstOrNull {
            val x = at.x - (TileRef.parse(it.key)?.let(shift) ?: 0f)
            x >= it.offset.x && x < it.offset.x + it.size.width && y >= it.offset.y && y < it.offset.y + it.size.height
        }
    }
}

fun Modifier.tileDrag(state: TileDragState): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.pointerDown = true
        state.startedLeft = down.position.x < size.width / 2
        var origin: Offset? = null
        var completed = false
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (state.armed != null) {
                    val start = origin ?: change.position.also { origin = it }
                    if (state.dragging != null || (change.position - start).getDistance() > viewConfiguration.touchSlop) {
                        state.move(change.position)
                        change.consume()
                    }
                }
                if (!change.pressed) {
                    completed = true
                    state.release()
                    break
                }
            }
        } finally {
            if (!completed) state.reset()
            state.pointerDown = false
        }
    }
}
