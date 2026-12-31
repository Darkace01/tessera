package dev.tessera.launcher.ui.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.WeekReview
import dev.tessera.launcher.data.review
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.usage.DayUsage
import dev.tessera.launcher.usage.formatDuration
import java.time.format.TextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ReviewCard(state: LauncherState, now: Long, onUsage: () -> Unit) {
    val graph = LocalContext.current.graph
    val locale = currentLocale()
    val usage by graph.usage.today.collectAsStateWithLifecycle()
    val week by produceState<List<DayUsage>?>(null, usage) { value = graph.usage.week(null) }
    val review by produceState<WeekReview?>(null, week, state.focus, state.cards, state.settings.goalMinutes, now) {
        val days = week ?: return@produceState
        value = withContext(Dispatchers.Default) { state.review(days, now) }
    }
    CardSurface(onClick = onUsage) {
        Text("Your last 7 days", style = MaterialTheme.typography.titleMedium)
        val shown = review ?: return@CardSurface
        if (shown.screen > 0) Line("Screen time a day", formatDuration(shown.screen))
        shown.lightest?.let { Line("Lightest day", "${it.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)}, ${formatDuration(it.millis)}") }
        shown.inGoal?.let { Line("Days within your goal", "$it") }
        if (shown.focus >= 60_000) Line("Time in focus", formatDuration(shown.focus))
        shown.habits.forEach { Line(it.name, "${it.days} of 7 days") }
        if (shown.screen == 0L && shown.focus < 60_000 && shown.habits.isEmpty()) Quiet("Use focus, add habits or allow usage access, and your week shows up here.")
    }
}

@Composable
private fun Line(name: String, value: String) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
    Quiet(name, Modifier.weight(1f))
    Text(value)
}
