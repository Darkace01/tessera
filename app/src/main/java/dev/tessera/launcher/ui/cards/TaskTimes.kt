package dev.tessera.launcher.ui.cards

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.tessera.launcher.Graph
import dev.tessera.launcher.data.Repeat
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.Actions
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.TextButton
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun Actions.allowReminders(graph: Graph) {
    if (Build.VERSION.SDK_INT >= 33 && !graph.alerts.allowed()) requestPermission(Manifest.permission.POST_NOTIFICATIONS)
}

fun dueLabel(due: Long, locale: Locale): String {
    val at = Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault())
    return "${dayLabel(at.toLocalDate(), locale)} ${DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(at)}"
}

private fun dayLabel(day: LocalDate, locale: Locale): String = when (day) {
    LocalDate.now() -> "Today"
    LocalDate.now().plusDays(1) -> "Tomorrow"
    else -> DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale).format(day)
}

@Composable
fun TaskDialog(task: TaskItem, full: Boolean, onDismiss: () -> Unit, onSave: (TaskItem?) -> Unit) {
    val actions = LocalActions.current
    val graph = LocalContext.current.graph
    val locale = currentLocale()
    val zone = ZoneId.systemDefault()
    val start = remember { task.due.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() } }
    var day by remember { mutableStateOf(start?.toLocalDate() ?: if (LocalTime.now().hour < 17) LocalDate.now() else LocalDate.now().plusDays(1)) }
    var repeat by remember { mutableStateOf(task.repeat) }
    var picking by remember { mutableStateOf(false) }
    val time = rememberTimePickerState(start?.hour ?: if (LocalTime.now().hour < 17) 18 else 9, start?.minute ?: 0, full)
    val due = day.atTime(time.hour, time.minute).atZone(zone).toInstant().toEpochMilli()
    val late = due <= System.currentTimeMillis()
    val quick = listOf(LocalDate.now(), LocalDate.now().plusDays(1), LocalDate.now().plusDays(7))
    fun close(next: TaskItem?) {
        graph.alerts.dropTask(task.id)
        onSave(next)
        onDismiss()
    }
    AlertDialog(
        onDismiss,
        title = { Text(task.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quick.forEach { choice -> FilterChip(day == choice, { day = choice }, { Text(dayLabel(choice, locale)) }) }
                    FilterChip(day !in quick, { picking = true }, { Text(if (day in quick) "Another day" else dayLabel(day, locale)) })
                }
                TimeInput(time)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Repeat.entries.forEach { FilterChip(repeat == it, { repeat = it }, { Text(it.title) }) } }
                if (late) Text("Choose a time that hasn't passed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton({ close(null) }) { Text("Delete task", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({
                close(task.copy(due = due, repeat = repeat, reminded = 0))
                actions.allowReminders(graph)
            }, enabled = !late) { Text("Remind me") }
        },
        dismissButton = {
            if (task.due > 0) TextButton({ close(task.copy(due = 0, repeat = Repeat.Never, reminded = 0)) }) { Text("No reminder") }
            TextButton(onDismiss) { Text("Cancel") }
        },
    )
    if (picking) {
        val picker = rememberDatePickerState(day.toEpochDay() * 86_400_000L)
        DatePickerDialog(
            { picking = false },
            confirmButton = {
                TextButton({
                    picker.selectedDateMillis?.let { day = LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L)) }
                    picking = false
                }) { Text("Choose") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } },
        ) { DatePicker(picker, showModeToggle = false) }
    }
}
