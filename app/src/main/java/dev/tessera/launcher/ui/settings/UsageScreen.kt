package dev.tessera.launcher.ui.settings

import android.Manifest
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.motion.rise
import dev.tessera.launcher.ui.tiles.WeekChart
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.usage.DayUsage
import dev.tessera.launcher.usage.formatDuration

@Composable
fun GoalChips(state: LauncherState) {
    val actions = LocalActions.current
    val graph = LocalContext.current.graph
    FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
        listOf(0, 60, 120, 180, 240, 300, 360).forEach { minutes ->
            FilterChip(state.settings.goalMinutes == minutes, {
                actions.edit { it.copy(settings = it.settings.copy(goalMinutes = minutes)) }
                if (minutes > 0 && Build.VERSION.SDK_INT >= 33 && !graph.alerts.allowed()) actions.requestPermission(Manifest.permission.POST_NOTIFICATIONS)
            }, { Text(if (minutes == 0) "No goal" else formatDuration(minutes * 60_000L)) })
        }
    }
}

@Composable
fun UsageScreen(state: LauncherState, onBack: () -> Unit) {
    val graph = LocalContext.current.graph
    val usage by graph.usage.today.collectAsStateWithLifecycle()
    val week by produceState(emptyList<DayUsage>(), usage) { value = graph.usage.week(null) }
    val rows = usage.entries.filter { it.key !in state.hiddenPackages && it.value >= 1_000 }.sortedByDescending { it.value }
        .mapNotNull { (name, time) -> graph.apps.findByPackage(name)?.let { it to time } }
    val peak = rows.firstOrNull()?.second ?: 1
    FullPane("Screen time", onBack) {
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            item(key = "week") { if (week.isNotEmpty()) WeekChart(week, Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
            item(key = "goal") {
                Text("Daily goal", Modifier.padding(start = 14.dp, top = 12.dp), style = MaterialTheme.typography.titleMedium)
                GoalChips(state)
                Text("You get a notification when you're close and when you reach it.", Modifier.padding(horizontal = 14.dp, vertical = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(rows, key = { it.first.key }) { (app, time) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    AppIcon(app, 36.dp, state.settings.iconPack, state.settings.iconStyle)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                            Text(app.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatDuration(time), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val share by rise(time.toFloat() / peak)
                        LinearProgressIndicator({ share }, Modifier.fillMaxWidth(), drawStopIndicator = {})
                    }
                }
            }
        }
    }
}
