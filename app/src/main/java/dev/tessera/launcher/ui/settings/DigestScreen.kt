package dev.tessera.launcher.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Digest
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.cards.uses24Hours
import dev.tessera.launcher.ui.currentLocale
import dev.tessera.launcher.ui.touch.Checkbox
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.TextButton
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun DigestScreen(state: LauncherState, installed: List<AppEntry>, onBack: () -> Unit) {
    val actions = LocalActions.current
    val graph = LocalContext.current.graph
    val locale = currentLocale()
    val digest = state.digest
    val connected by graph.hub.connected.collectAsStateWithLifecycle()
    val waiting = remember(connected) { graph.hub.waiting() }
    var adding by remember { mutableStateOf(false) }
    val clock = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    fun set(change: (Digest) -> Digest) = actions.edit { it.copy(digest = change(it.digest)) }
    FullPane("Notification digest", onBack) {
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            item(key = "about") {
                Hint("Notifications from the apps you pick are held back, then arrive together at the times you set. Calls and alarms always come through. A held notification may still make a sound as it arrives.")
                if (!connected && !graph.hub.allowed()) {
                    ActionRow("Allow notification access", detail = "The digest needs it", tint = MaterialTheme.colorScheme.primary, onClick = { actions.open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) })
                }
                Toggle("Hold notifications back", digest.on, if (waiting > 0) "$waiting waiting now" else null) { on -> set { it.copy(on = on) } }
                if (waiting > 0 && !digest.on) Hint("Ones already held arrive at their set time.")
                Section("Delivery times")
                digest.times.sorted().forEach { minute ->
                    val time = LocalTime.of(minute / 60, minute % 60).format(clock)
                    ActionRow(time) { IconButton({ set { it.copy(times = it.times - minute) } }) { Icon(Icons.Rounded.Close, "Remove $time", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
                }
                if (digest.times.isEmpty()) Hint("Nothing is held back until you add a time.")
                ActionRow("Add a time", tint = MaterialTheme.colorScheme.primary, onClick = { adding = true })
                Section("Apps to hold back")
            }
            items(installed.filter { it.key !in state.hiddenKeys }.distinctBy { it.packageName }, key = { it.key }) { app ->
                val toggle = { set { it.copy(apps = if (app.packageName in it.apps) it.apps - app.packageName else it.apps + app.packageName) } }
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 36.dp, state.settings.iconPack, state.settings.iconStyle)
                    ActionRow(app.label, onClick = toggle) { Checkbox(app.packageName in digest.apps, { toggle() }) }
                }
            }
        }
    }
    if (adding) {
        val time = rememberTimePickerState(8, 0, uses24Hours(state.settings))
        AlertDialog(
            { adding = false },
            title = { Text("Delivery time") },
            text = { TimeInput(time) },
            confirmButton = {
                TextButton({
                    set { it.copy(times = (it.times + (time.hour * 60 + time.minute)).distinct().sorted()) }
                    adding = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton({ adding = false }) { Text("Cancel") } },
        )
    }
}
