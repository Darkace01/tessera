package dev.tessera.launcher.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.ui.motion.Unfold
import dev.tessera.launcher.ui.motion.lively
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.clickable
import kotlin.math.roundToInt

class AccordionState(private val scroll: ScrollState, open: String?) {
    var open by mutableStateOf(open)
        private set
    private val tops = HashMap<String, Float>()

    fun place(title: String, top: Float) {
        tops[title] = top
    }

    fun toggle(title: String) {
        open = if (open == title) null else title
    }

    suspend fun follow(margin: Float) {
        val title = open ?: return
        val from = (tops[title] ?: return) - scroll.value
        val to = from.coerceAtMost(margin)
        val start = withFrameMillis { it }
        var share = 0f
        while (share < 1f) {
            share = withFrameMillis { (it - start) / FOLLOW_MILLIS }.coerceAtMost(1f)
            val eased = 1 - (1 - share) * (1 - share)
            scroll.scrollTo(((tops[title] ?: return) - (from + (to - from) * eased)).roundToInt())
        }
    }

    private companion object {
        const val FOLLOW_MILLIS = 420f
    }
}

@Composable
fun rememberAccordion(scroll: ScrollState): AccordionState {
    var saved by rememberSaveable { mutableStateOf<String?>(null) }
    val state = remember(scroll) { AccordionState(scroll, saved) }
    val margin = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(state.open) {
        val restored = saved == state.open
        saved = state.open
        if (!restored) state.follow(margin)
    }
    return state
}

@Composable
fun AccordionSection(state: AccordionState, title: String, summary: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    val open = state.open == title
    val colors = MaterialTheme.colorScheme
    val turn by animateFloatAsState(if (open) 180f else 0f, lively(), label = "chevron")
    Column(
        Modifier.fillMaxWidth().onPlaced { state.place(title, it.positionInParent().y) }
            .clip(MaterialTheme.shapes.large).background(colors.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { state.toggle(title) }
                .semantics { stateDescription = if (open) "Open" else "Closed" }.heightIn(min = 72.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            Box(Modifier.size(42.dp).background(if (open) colors.primary else colors.primaryContainer, MaterialTheme.shapes.medium), Alignment.Center) {
                Icon(icon, null, Modifier.size(22.dp), tint = if (open) colors.onPrimary else colors.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ExpandMore, null, Modifier.rotate(turn), tint = colors.onSurfaceVariant)
        }
        Unfold(open) { Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 14.dp), content = content) }
    }
}

@Composable
fun Label(text: String) = Text(
    text,
    Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp),
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurface,
)

@Composable
fun Hint(text: String) = Text(
    text,
    Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun <T> Choices(options: List<T>, chosen: T, title: (T) -> String, style: (T) -> TextStyle = { TextStyle.Default }, onPick: (T) -> Unit) {
    FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
        options.forEach { option -> FilterChip(option == chosen, { onPick(option) }, { Text(title(option), style = MaterialTheme.typography.labelLarge.merge(style(option))) }) }
    }
}
