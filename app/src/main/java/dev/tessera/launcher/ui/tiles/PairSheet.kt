package dev.tessera.launcher.ui.tiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import dev.tessera.launcher.data.AppPair
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.addFavourite
import dev.tessera.launcher.data.moveApp
import dev.tessera.launcher.data.removeFavourite
import dev.tessera.launcher.data.removePair
import dev.tessera.launcher.data.updatePair
import dev.tessera.launcher.graph
import dev.tessera.launcher.search.AppMatcher
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.TextPrompt
import dev.tessera.launcher.ui.motion.Unfold
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.TextButton

@Composable
fun PairSheet(app: AppEntry, pair: AppPair, state: LauncherState, onEditDock: () -> Unit, onDismiss: () -> Unit) {
    val actions = LocalActions.current
    val drawer = state.drawers.firstOrNull { app.key in it.apps }
    val favourite = app.key in state.favourites
    var renaming by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    fun closing(action: () -> Unit) = {
        action()
        onDismiss()
    }
    ModalBottomSheet(onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                AppIcon(app, 48.dp, state.settings.iconPack, state.settings.iconStyle)
                Column {
                    Text(app.label, style = MaterialTheme.typography.titleLarge)
                    Text("Opens side by side, if your device allows it", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ActionRow(
                if (favourite) "Remove from dock" else "Add to dock",
                if (favourite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                onClick = closing { actions.edit { if (favourite) it.removeFavourite(app.key) else it.addFavourite(app.key) } },
            )
            if (favourite) ActionRow("Edit dock", Icons.Rounded.Edit, onClick = closing(onEditDock))
            ActionRow("Swap sides", Icons.Rounded.SwapVert, onClick = closing { actions.edit { s -> s.updatePair(pair.id) { it.copy(first = it.second, second = it.first) } } })
            ActionRow("Move to drawer", Icons.Rounded.Folder, onClick = { moving = !moving })
            Unfold(moving) {
                FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                    state.homeDrawers.forEach { target ->
                        FilterChip(target.id == drawer?.id, closing { if (target.id != drawer?.id) actions.edit { it.moveApp(app.key, target.id) } }, { Text(target.name) })
                    }
                }
            }
            ActionRow("Rename", Icons.Rounded.Edit, onClick = { renaming = true })
            ActionRow("Remove pair", Icons.Rounded.Delete, "Both apps stay", tint = MaterialTheme.colorScheme.error, onClick = closing { actions.edit { it.removePair(pair.id) } })
        }
    }
    if (renaming) TextPrompt("Rename pair", app.label, "Save", allowEmpty = true, onDismiss = { renaming = false }) { name -> actions.edit { s -> s.updatePair(pair.id) { it.copy(label = name.ifBlank { null }) } } }
}

@Composable
fun PairPicker(app: AppEntry, state: LauncherState, onDismiss: () -> Unit, onPick: (AppEntry) -> Unit) {
    val installed by LocalContext.current.graph.apps.installed.collectAsStateWithLifecycle()
    val field = rememberTextFieldState()
    val query = field.text.toString().trim()
    val choices = remember(installed, query, state.hiddenKeys) {
        installed.filter { !it.isWork && it.packageName != app.packageName && it.key !in state.hiddenKeys && (query.isEmpty() || AppMatcher.score(query, it.label) > 0) }
    }
    AlertDialog(
        onDismiss,
        title = { Text("Pair ${app.label} with") },
        text = {
            Column {
                OutlinedTextField(field, Modifier.fillMaxWidth(), placeholder = { Text("Find an app") }, lineLimits = TextFieldLineLimits.SingleLine)
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                    items(choices, key = { it.key }) { other ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(other, 36.dp, state.settings.iconPack, state.settings.iconStyle)
                            ActionRow(state.appPrefs[other.key]?.label ?: other.label, onClick = { onPick(other) })
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
