package dev.tessera.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.FocusSchedule
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.TextPrompt
import dev.tessera.launcher.ui.cards.uses24Hours
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.Checkbox
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.Switch
import dev.tessera.launcher.ui.touch.TextButton
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.UUID

@Composable
fun FocusScreen(state: LauncherState, installed: List<AppEntry>, onBack: () -> Unit) {
    val actions = LocalActions.current
    val locale = currentLocale()
    val focus = state.focus
    val active = focus.isActive(System.currentTimeMillis())
    var minutes by remember { mutableIntStateOf(45) }
    var editing by remember { mutableStateOf<FocusSchedule?>(null) }
    var writing by remember { mutableStateOf(false) }
    val clock = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    fun set(change: (FocusState) -> FocusState) = actions.edit { it.copy(focus = change(it.focus)) }
    fun time(minute: Int) = LocalTime.of(minute / 60, minute % 60).format(clock)

    FullPane("Focus", onBack) {
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            item(key = "now") {
                Column(Modifier.padding(horizontal = 8.dp), Arrangement.spacedBy(10.dp)) {
                    Text("Only the apps you pick stay on the home screen. Everything else is paused.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!active) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25, 45, 60, 90, 0).forEach { FilterChip(minutes == it, { minutes = it }, { Text(if (it == 0) "Until I stop" else "$it min") }) }
                        }
                    }
                    Button(
                        {
                            val now = System.currentTimeMillis()
                            set { if (active) it.stop(now) else it.start(now, if (minutes == 0) Long.MAX_VALUE else now + minutes * 60_000L) }
                            onBack()
                        },
                        Modifier.fillMaxWidth(),
                    ) { Text(if (active) "End focus" else "Start focus") }
                }
            }
            item(key = "hours") {
                Section("Focus hours")
                focus.schedules.forEach { schedule ->
                    val days = DayOfWeek.entries.filter { it.value in schedule.days }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
                    ActionRow("${time(schedule.start)} to ${time(schedule.end)}", detail = days, onClick = { editing = schedule }) {
                        Switch(schedule.enabled, { on -> set { f -> f.copy(schedules = f.schedules.map { if (it.id == schedule.id) it.copy(enabled = on) else it }) } })
                    }
                }
                ActionRow("Add focus hours", detail = "Starts and ends by itself on the days you choose", tint = MaterialTheme.colorScheme.primary, onClick = { editing = FocusSchedule(UUID.randomUUID().toString()) })
            }
            item(key = "reply") {
                Section("Auto-reply")
                Toggle("Reply for me while I focus", focus.replying, "Once per person, to one-to-one chats from paused apps. Texts may cost money.") { on -> set { it.copy(replying = on) } }
                if (focus.replying) ActionRow("Message", detail = focus.reply, onClick = { writing = true })
            }
            item(key = "allowed") { Section("Allowed apps") }
            items(installed.filter { it.key !in state.hiddenKeys }.distinctBy { it.packageName }, key = { it.key }) { app ->
                val toggle = { set { f -> f.copy(allowed = if (app.packageName in f.allowed) f.allowed - app.packageName else f.allowed + app.packageName) } }
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 36.dp, state.settings.iconPack, state.settings.iconStyle)
                    ActionRow(app.label, onClick = toggle) { Checkbox(app.packageName in focus.allowed, { toggle() }) }
                }
            }
        }
    }
    editing?.let { schedule ->
        val known = focus.schedules.any { it.id == schedule.id }
        ScheduleDialog(
            schedule, uses24Hours(state.settings),
            onDelete = if (known) ({ set { f -> f.copy(schedules = f.schedules.filterNot { it.id == schedule.id }) } }) else null,
            onDismiss = { editing = null },
        ) { next -> set { f -> f.copy(schedules = if (known) f.schedules.map { if (it.id == next.id) next else it } else f.schedules + next) } }
    }
    if (writing) TextPrompt("Auto-reply message", focus.reply, "Save", limit = 200, onDismiss = { writing = false }) { text -> set { it.copy(reply = text) } }
}

@Composable
private fun ScheduleDialog(schedule: FocusSchedule, full: Boolean, onDelete: (() -> Unit)?, onDismiss: () -> Unit, onSave: (FocusSchedule) -> Unit) {
    val locale = currentLocale()
    val from = rememberTimePickerState(schedule.start / 60, schedule.start % 60, full)
    val to = rememberTimePickerState(schedule.end / 60, schedule.end % 60, full)
    var days by remember { mutableStateOf(schedule.days) }
    AlertDialog(
        onDismiss,
        title = { Text("Focus hours") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Text("From")
                TimeInput(from)
                Text("To")
                TimeInput(to)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(day.value in days, { days = if (day.value in days) days - day.value else days + day.value }, { Text(day.getDisplayName(TextStyle.SHORT, locale)) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                onSave(schedule.copy(days = days, start = from.hour * 60 + from.minute, end = to.hour * 60 + to.minute, enabled = true))
                onDismiss()
            }, enabled = days.isNotEmpty()) { Text("Save") }
        },
        dismissButton = {
            if (onDelete != null) TextButton({
                onDelete()
                onDismiss()
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            TextButton(onDismiss) { Text("Cancel") }
        },
    )
}
