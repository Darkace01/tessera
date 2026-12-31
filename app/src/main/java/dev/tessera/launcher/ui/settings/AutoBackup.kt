package dev.tessera.launcher.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.BackupPace
import dev.tessera.launcher.data.KEPT_BACKUPS
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.currentLocale
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

@Composable
internal fun AutoBackup() {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val locale = currentLocale()
    val plan by graph.backups.plan.collectAsStateWithLifecycle()
    var wanted by rememberSaveable { mutableStateOf(BackupPace.Weekly) }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        graph.backups.useFolder(uri, wanted)
        graph.scope.launch {
            graph.backups.saveIfDue()
            actions.message(if (graph.backups.plan.value.failed) "Couldn't save there. Choose another folder." else "Backup saved")
        }
    }
    fun choose(pace: BackupPace) {
        wanted = pace
        if (runCatching { folder.launch(null) }.isFailure) actions.message("No app can choose a folder")
    }
    Label("Save automatically")
    Choices(BackupPace.entries, plan.pace, { it.title }) { pace -> if (pace == BackupPace.Off || plan.folder != null) graph.backups.setPace(pace) else choose(pace) }
    if (plan.pace == BackupPace.Off) return
    val last = plan.last?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    ActionRow(
        "Backup folder",
        detail = when {
            plan.failed -> "The last backup couldn't be saved. Choose the folder again."
            last != null -> "Last saved $last. Tessera keeps the newest $KEPT_BACKUPS."
            else -> "Saves when the screen turns off"
        },
        onClick = { choose(plan.pace) },
    )
    Hint("Anyone who can open the folder can read these files, including your notes.")
}
