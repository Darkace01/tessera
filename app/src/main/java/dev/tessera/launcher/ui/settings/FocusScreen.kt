package dev.tessera.launcher.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.FocusMode
import dev.tessera.launcher.data.FocusSchedule
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.packagesOf
import dev.tessera.launcher.data.readyLooks
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.TextPrompt
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.ui.cards.title
import dev.tessera.launcher.ui.cards.uses24Hours
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.motion.Unfold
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

private val starters = listOf("Work", "Sleep", "Weekend")

@Composable
fun FocusScreen(state: LauncherState, installed: List<AppEntry>, onBack: () -> Unit) {
    val actions = LocalActions.current
    val locale = currentLocale()
    val focus = state.focus
    val now = rememberMinute()
    val active = focus.isActive(now)
    val running = if (active) focus.modeAt(now) else null
    var chosen by rememberSaveable { mutableStateOf(running?.id ?: focus.mode(focus.modeId).id) }
    val mode = focus.mode(chosen)
    var minutes by remember { mutableIntStateOf(45) }
    var editing by remember { mutableStateOf<FocusSchedule?>(null) }
    var writing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var part by rememberSaveable { mutableStateOf<String?>(null) }
    val clock = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    fun set(change: (FocusState) -> FocusState) = actions.edit { it.copy(focus = change(it.focus.settle(System.currentTimeMillis()))) }
    fun tune(change: (FocusMode) -> FocusMode) = set { it.updateMode(mode.id, change) }
    fun time(minute: Int) = LocalTime.of(minute / 60, minute % 60).format(clock)
    fun toggle(name: String) {
        part = if (part == name) null else name
    }

    FullPane("Focus", onBack) {
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            item(key = "now") {
                Column(Modifier.padding(horizontal = 8.dp), Arrangement.spacedBy(10.dp)) {
                    Text("Only the apps you pick stay on the home screen. Everything else is paused.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (listOf(focus.standard) + focus.modes).forEach { FilterChip(mode.id == it.id, { chosen = it.id }, { Text(it.name) }) }
                        FilterChip(false, { adding = true }, { Text("New") }, leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) })
                    }
                    if (running?.id != mode.id) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(25, 45, 60, 90, 0).forEach { FilterChip(minutes == it, { minutes = it }, { Text(if (it == 0) "Until I stop" else "$it min") }) }
                        }
                    }
                    Button(
                        {
                            val moment = System.currentTimeMillis()
                            set { if (running?.id == mode.id) it.stop(moment) else it.start(moment, if (minutes == 0) Long.MAX_VALUE else moment + minutes * 60_000L, mode.id.ifEmpty { null }) }
                            onBack()
                        },
                        Modifier.fillMaxWidth(),
                    ) { Text(if (running?.id == mode.id) "End ${named(mode)}" else if (active) "Switch to ${named(mode)}" else "Start ${named(mode)}") }
                    if (running != null && running.id != mode.id) TextButton({
                        set { it.stop(System.currentTimeMillis()) }
                        onBack()
                    }) { Text("End ${named(running)}") }
                }
            }
            item(key = "hours") {
                Section("Focus hours")
                focus.schedules.forEach { schedule ->
                    val days = DayOfWeek.entries.filter { it.value in schedule.days }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
                    val detail = if (focus.modes.isEmpty()) days else "${focus.mode(schedule.mode).name}: $days"
                    ActionRow("${time(schedule.start)} to ${time(schedule.end)}", detail = detail, onClick = { editing = schedule }) {
                        Switch(schedule.enabled, { on -> set { f -> f.copy(schedules = f.schedules.map { if (it.id == schedule.id) it.copy(enabled = on) else it }) } })
                    }
                }
                ActionRow("Add focus hours", detail = "Starts and ends by itself on the days you choose", tint = MaterialTheme.colorScheme.primary, onClick = { editing = FocusSchedule(UUID.randomUUID().toString(), mode = mode.id.ifEmpty { null }) })
            }
            item(key = "mode") {
                Section(if (mode.id.isEmpty()) "During focus" else "During ${mode.name}")
                Toggle("Reply for me while I focus", mode.replying, "Once per person, to one-to-one chats from paused apps. Texts may cost money.") { on -> tune { it.copy(replying = on) } }
                if (mode.replying) ActionRow("Message", detail = mode.reply, onClick = { writing = true })
                ActionRow("Look", detail = mode.look?.name ?: "Same as usual", onClick = { toggle("look") })
                Unfold(part == "look") {
                    FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                        FilterChip(mode.look == null, { tune { it.copy(look = null) } }, { Text("Same as usual") })
                        (state.looks + readyLooks).distinctBy { it.name }.forEach { look -> FilterChip(mode.look == look, { tune { it.copy(look = look) } }, { Text(look.name) }) }
                    }
                }
                val hidden = state.cards.count { it.id in mode.hiddenCards }
                ActionRow("Cards", detail = if (hidden == 0) "All shown" else "$hidden hidden", onClick = { toggle("cards") })
                Unfold(part == "cards") {
                    FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                        state.cards.forEach { card -> FilterChip(card.id !in mode.hiddenCards, { tune { it.copy(hiddenCards = it.hiddenCards.flip(card.id)) } }, { Text(card.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }) }
                    }
                }
                val open = state.homeDrawers.filter { it.id in mode.drawers }
                ActionRow("Allowed drawers", detail = open.joinToString(", ") { it.name }.ifEmpty { "None" }, onClick = { toggle("drawers") })
                Unfold(part == "drawers") {
                    Column {
                        Hint("Every app in these drawers stays open to you, including ones you add later.")
                        FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                            state.homeDrawers.forEach { drawer -> FilterChip(drawer.id in mode.drawers, { tune { it.copy(drawers = it.drawers.flip(drawer.id)) } }, { Text(drawer.name) }) }
                        }
                    }
                }
                if (mode.id.isNotEmpty()) {
                    ActionRow("Rename ${mode.name}", onClick = { renaming = true })
                    ActionRow("Delete ${mode.name}", detail = "Its focus hours use plain focus instead", tint = MaterialTheme.colorScheme.error, onClick = {
                        set { it.removeMode(mode.id) }
                        chosen = ""
                    })
                }
            }
            item(key = "allowed") { Section("Allowed apps") }
            val viaDrawers = state.drawers.filter { it.id in mode.drawers }.flatMapTo(HashSet()) { it.apps.flatMap(state::packagesOf) }
            items(installed.filter { it.key !in state.hiddenKeys }.distinctBy { it.packageName }, key = { it.key }) { app ->
                val covered = app.packageName in viaDrawers
                val flip = { tune { it.copy(allowed = it.allowed.flip(app.packageName)) } }
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 36.dp, state.settings.iconPack, state.settings.iconStyle)
                    ActionRow(app.label, detail = "In an allowed drawer".takeIf { covered }, onClick = if (covered) null else flip) {
                        Checkbox(covered || app.packageName in mode.allowed, if (covered) null else ({ flip() }))
                    }
                }
            }
        }
    }
    editing?.let { schedule ->
        val known = focus.schedules.any { it.id == schedule.id }
        ScheduleDialog(
            schedule, uses24Hours(state.settings), listOf(focus.standard) + focus.modes,
            onDelete = if (known) ({ set { f -> f.copy(schedules = f.schedules.filterNot { it.id == schedule.id }) } }) else null,
            onDismiss = { editing = null },
        ) { next -> set { f -> f.copy(schedules = if (known) f.schedules.map { if (it.id == next.id) next else it } else f.schedules + next) } }
    }
    if (writing) TextPrompt("Auto-reply message", mode.reply, "Save", limit = 200, onDismiss = { writing = false }) { text -> tune { it.copy(reply = text) } }
    if (renaming) TextPrompt("Rename focus mode", mode.name, "Save", onDismiss = { renaming = false }) { name -> tune { it.copy(name = name) } }
    if (adding) {
        val idea = starters.firstOrNull { name -> focus.modes.none { it.name == name } }.orEmpty()
        TextPrompt("New focus mode", idea, "Create", onDismiss = { adding = false }) { name ->
            val id = UUID.randomUUID().toString()
            set { it.copy(modes = it.modes + it.standard.copy(id = id, name = name)) }
            chosen = id
        }
    }
}

private fun named(mode: FocusMode) = if (mode.id.isEmpty()) "focus" else mode.name

private fun Set<String>.flip(item: String) = if (item in this) this - item else this + item

@Composable
private fun ScheduleDialog(schedule: FocusSchedule, full: Boolean, modes: List<FocusMode>, onDelete: (() -> Unit)?, onDismiss: () -> Unit, onSave: (FocusSchedule) -> Unit) {
    val locale = currentLocale()
    val from = rememberTimePickerState(schedule.start / 60, schedule.start % 60, full)
    val to = rememberTimePickerState(schedule.end / 60, schedule.end % 60, full)
    var days by remember { mutableStateOf(schedule.days) }
    var mode by remember { mutableStateOf(modes.firstOrNull { it.id == schedule.mode }?.id.orEmpty()) }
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
                if (modes.size > 1) {
                    Text("Mode")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { modes.forEach { FilterChip(mode == it.id, { mode = it.id }, { Text(it.name) }) } }
                }
            }
        },
        confirmButton = {
            TextButton({
                onSave(schedule.copy(days = days, start = from.hour * 60 + from.minute, end = to.hour * 60 + to.minute, enabled = true, mode = mode.ifEmpty { null }))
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
