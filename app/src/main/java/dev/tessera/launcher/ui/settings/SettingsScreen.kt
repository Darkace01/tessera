package dev.tessera.launcher.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
import android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
import android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.BuildConfig
import dev.tessera.launcher.apps.IconPackInfo
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.AppFont
import dev.tessera.launcher.data.ClockStyle
import dev.tessera.launcher.data.DrawerPosition
import dev.tessera.launcher.data.DrawerSide
import dev.tessera.launcher.data.HourFormat
import dev.tessera.launcher.data.IconStyle
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.SwipeDownAction
import dev.tessera.launcher.data.ThemeMode
import dev.tessera.launcher.data.autoSortAll
import dev.tessera.launcher.data.reconcile
import dev.tessera.launcher.data.restore
import dev.tessera.launcher.data.updateApp
import dev.tessera.launcher.data.withoutDeviceBindings
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.cards.ClockFace
import dev.tessera.launcher.ui.theme.Accents
import dev.tessera.launcher.ui.theme.WALLPAPER_ACCENT
import dev.tessera.launcher.ui.theme.family
import dev.tessera.launcher.ui.theme.isDark
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FullPane(title: String, onBack: () -> Unit, buttons: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onBackground) }
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                buttons()
            }
            content()
        }
    }
}

@Composable
internal fun Section(title: String) = Text(
    title,
    Modifier.padding(start = 14.dp, top = 22.dp, bottom = 4.dp),
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
internal fun Toggle(title: String, checked: Boolean, detail: String? = null, onChange: (Boolean) -> Unit) =
    ActionRow(title, detail = detail, onClick = { onChange(!checked) }) { Switch(checked, onChange) }

@Composable
fun SettingsScreen(state: LauncherState, onHidden: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val actions = LocalActions.current
    val graph = context.graph
    val scope = rememberCoroutineScope()
    val settings = state.settings
    val installed by graph.apps.installed.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    var confirmSort by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose {}
    }
    fun set(change: (Settings) -> Settings) = actions.edit { it.copy(settings = change(it.settings)) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { actions.message(if (writeBackup(context, uri, state)) "Backup saved" else "Couldn't save the backup") }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val backup = readBackup(context, uri)
            if (backup == null) {
                actions.message("That file isn't a Tessera backup")
            } else {
                graph.notes.replaceWith(backup)
                graph.store.updateNow { it.restore(backup).reconcile(graph.apps.installed.value) }
                actions.message("Backup restored")
            }
        }
    }
    val packs by produceState(emptyList<IconPackInfo>()) { value = withContext(Dispatchers.IO) { graph.icons.packs() } }

    FullPane("Settings", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 8.dp).padding(bottom = 32.dp)) {
            val default = remember(refresh) { actions.isDefault() }
            if (!default) ActionRow("Make Tessera your home app", detail = "Pressing home will open it", tint = MaterialTheme.colorScheme.primary, onClick = actions::becomeDefault)

            Section("Look")
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode -> FilterChip(settings.theme == mode, { set { it.copy(theme = mode) } }, { Text(mode.name) }) }
            }
            AccentPicker(settings) { accent -> set { it.copy(accent = accent) } }
            Toggle("Show wallpaper", settings.showWallpaper) { on -> set { it.copy(showWallpaper = on) } }
            if (settings.showWallpaper) {
                ActionRow("Choose wallpaper", onClick = { actions.open(Intent(Intent.ACTION_SET_WALLPAPER)) })
                SliderRow("Wallpaper dimming", settings.wallpaperDim, 0f..0.9f) { dim -> set { it.copy(wallpaperDim = dim) } }
            }
            Text("Font", Modifier.padding(start = 14.dp, top = 8.dp), color = MaterialTheme.colorScheme.onSurface)
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                AppFont.entries.forEach { font ->
                    FilterChip(settings.font == font, { set { it.copy(font = font) } }, { Text(font.title, fontFamily = font.family) })
                }
            }
            Text("Text size", Modifier.padding(start = 14.dp, top = 8.dp), color = MaterialTheme.colorScheme.onSurface)
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                listOf(0.9f to "Small", 1f to "Normal", 1.15f to "Large", 1.3f to "Larger", 1.45f to "Largest").forEach { (scale, name) ->
                    FilterChip(settings.textScale == scale, { set { it.copy(textScale = scale) } }, { Text(name) })
                }
            }
            Toggle("Hide the status bar", settings.hideStatusBar, "Shows Wi-Fi and battery in its place") { on -> set { it.copy(hideStatusBar = on) } }
            Text("Animations", Modifier.padding(start = 14.dp, top = 8.dp), color = MaterialTheme.colorScheme.onSurface)
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                Motion.entries.forEach { motion -> FilterChip(settings.motion == motion, { set { it.copy(motion = motion) } }, { Text(motion.title) }) }
            }
            Text(
                when (settings.motion) {
                    Motion.Lively -> "Drawer icons move by themselves now and then."
                    Motion.Gentle -> "Things move only when you use them."
                    Motion.Off -> "Nothing moves."
                },
                Modifier.padding(horizontal = 14.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Icons", Modifier.padding(start = 14.dp, top = 8.dp), color = MaterialTheme.colorScheme.onSurface)
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                IconStyle.entries.forEach { style -> FilterChip(settings.iconStyle == style, { set { it.copy(iconStyle = style) } }, { Text(style.title) }) }
            }
            Toggle("App names", settings.showLabels) { on -> set { it.copy(showLabels = on) } }
            IconSizeRow(settings, remember(installed, state.favourites, state.hiddenKeys) { (state.favourites.mapNotNull { key -> installed.firstOrNull { it.key == key } } + installed).distinct().filter { it.key !in state.hiddenKeys }.take(4) }) { size -> set { it.copy(iconSize = size) } }
            if (packs.isNotEmpty()) {
                Text("Icon pack", Modifier.padding(start = 14.dp, top = 8.dp))
                FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                    FilterChip(settings.iconPack == null, { set { it.copy(iconPack = null) } }, { Text("System") })
                    packs.forEach { pack -> FilterChip(settings.iconPack == pack.packageName, { set { it.copy(iconPack = pack.packageName, iconStyle = IconStyle.Colour) } }, { Text(pack.label) }) }
                }
            }

            Section("Clock")
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp)) {
                ClockStyle.entries.forEach { style ->
                    val chosen = settings.clockStyle == style
                    Column(
                        Modifier.width(180.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer)
                            .then(if (chosen) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
                            .selectable(chosen, role = Role.RadioButton) { set { it.copy(clockStyle = style) } }.padding(12.dp),
                        Arrangement.spacedBy(6.dp),
                        Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.height(72.dp), Alignment.Center) { ClockFace(settings.copy(clockStyle = style, showSeconds = false), small = true) }
                        Text(style.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                HourFormat.entries.forEach { hours -> FilterChip(settings.hours == hours, { set { it.copy(hours = hours) } }, { Text(hours.title) }) }
            }
            Toggle("Show seconds", settings.showSeconds) { on -> set { it.copy(showSeconds = on) } }

            Section("Drawers")
            Text("Position", Modifier.padding(start = 14.dp, top = 4.dp), color = MaterialTheme.colorScheme.onSurface)
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                DrawerPosition.entries.forEach { position -> FilterChip(settings.drawerPosition == position, { set { it.copy(drawerPosition = position) } }, { Text(position.title) }) }
            }
            Text("Side", Modifier.padding(start = 14.dp, top = 8.dp), color = MaterialTheme.colorScheme.onSurface)
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                DrawerSide.entries.forEach { side -> FilterChip(settings.drawerSide == side, { set { it.copy(drawerSide = side) } }, { Text(side.title) }) }
            }
            Toggle("Show the app box", settings.showAppBox, "A drawer for apps that aren't in any other. They're always in All apps.") { on -> set { it.copy(showAppBox = on) } }

            Section("Apps")
            Toggle("Sort new apps into drawers", settings.autoSort, "Otherwise you'll find them in All apps") { on -> set { it.copy(autoSort = on) } }
            ActionRow("Sort all apps again", detail = "Replaces your current drawers", onClick = { confirmSort = true })
            Toggle("Time and weather above apps", settings.showGlance) { on -> set { it.copy(showGlance = on) } }
            Toggle("Suggested apps", settings.showSuggestions, "What you usually open at this time of day") { on -> set { it.copy(showSuggestions = on) } }
            Toggle("Notification counts", settings.showBadges) { on -> set { it.copy(showBadges = on) } }
            Toggle("Time spent per drawer", settings.showUsage) { on -> set { it.copy(showUsage = on) } }
            ActionRow("Hidden apps", detail = "${state.hiddenKeys.size} hidden", onClick = {
                if (graph.guard.canAuthenticate()) actions.authenticate("Show hidden apps", onHidden) else onHidden()
            })

            Section("Gestures")
            Text("Swipe up for all apps. Swipe down to close your drawers. When they're closed, swipe down opens:", Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            FlowRow(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp)) {
                SwipeDownAction.entries.forEach { action -> FilterChip(settings.swipeDown == action, { set { it.copy(swipeDown = action) } }, { Text(action.name) }) }
            }
            Toggle("Double tap to turn off the screen", settings.doubleTapToLock) { on -> set { it.copy(doubleTapToLock = on) } }

            Section("Daily screen time goal")
            GoalChips(state)

            Section("Permissions")
            Text(
                "Everything here is optional. What Tessera reads stays on this device, except a rough position used to get your weather.",
                Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PermissionRow("Notification access", "Conversations, counts and media controls", remember(refresh) { graph.hub.allowed() }) {
                actions.open(Intent(ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            PermissionRow("Usage access", "Screen time and daily limits", remember(refresh) { graph.usage.allowed() }) {
                actions.open(Intent(ACTION_USAGE_ACCESS_SETTINGS))
            }
            PermissionRow(
                "Guard service",
                "Applies locks, limits and focus when apps open from recents, links or notifications. Also needed for screen off and the notification shade. It can't read your screen.",
                remember(refresh) { graph.guard.serviceEnabled() },
            ) { actions.open(Intent(ACTION_ACCESSIBILITY_SETTINGS)) }
            PermissionRow("Calendar", "Your next events", remember(refresh) { graph.calendar.allowed() }) { actions.requestPermission(Manifest.permission.READ_CALENDAR) }
            PermissionRow("Location", "Weather where you are. Approximate only.", remember(refresh) { graph.location.allowed() }) { actions.requestPermission(Manifest.permission.ACCESS_COARSE_LOCATION) }
            PermissionRow("Contacts", "People in search", remember(refresh) { graph.contacts.allowed() }) { actions.requestPermission(Manifest.permission.READ_CONTACTS) }

            Section("Backup")
            ActionRow("Save a backup", detail = "Drawers, cards, notes and settings, in a plain text file", onClick = { export.launch("tessera-${LocalDate.now()}.json") })
            ActionRow("Restore a backup", onClick = {
                val open = { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                if (state.lockedPackages.isNotEmpty() || state.hiddenKeys.isNotEmpty()) actions.authenticate("Restore a backup", open) else open()
            })
            Text(
                "Tessera ${BuildConfig.VERSION_NAME}",
                Modifier.padding(start = 14.dp, top = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    if (confirmSort) {
        AlertDialog(
            { confirmSort = false },
            title = { Text("Sort all apps again?") },
            text = { Text("Your own drawers and their order will be replaced. Your dock, locks and hidden apps stay.") },
            confirmButton = {
                TextButton({
                    actions.edit { it.autoSortAll(graph.apps.installed.value) }
                    confirmSort = false
                }) { Text("Sort apps") }
            },
            dismissButton = { TextButton({ confirmSort = false }) { Text("Cancel") } },
        )
    }
}

private suspend fun writeBackup(context: android.content.Context, uri: Uri, state: LauncherState) = withContext(Dispatchers.IO) {
    runCatching {
        val text = LauncherJson.encodeToString(LauncherState.serializer(), state.withoutDeviceBindings().copy(onboarded = true))
        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(text.encodeToByteArray()) }
    }.isSuccess
}

private suspend fun readBackup(context: android.content.Context, uri: Uri): LauncherState? = withContext(Dispatchers.IO) {
    runCatching {
        val text = checkNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes().decodeToString() }
        LauncherJson.decodeFromString(LauncherState.serializer(), text).takeIf { it.onboarded && it.drawers.isNotEmpty() }
    }.getOrNull()
}

@Composable
private fun PermissionRow(title: String, detail: String, granted: Boolean, onClick: () -> Unit) = ActionRow(title, detail = detail, onClick = onClick) {
    Text(if (granted) "On" else "Off", color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    var current by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurface)
        Slider(current, { current = it }, Modifier.semantics { contentDescription = title }, valueRange = range, onValueChangeFinished = { onChange(current) })
    }
}

@Composable
private fun IconSizeRow(settings: Settings, sample: List<AppEntry>, onChange: (Int) -> Unit) {
    var size by remember(settings.iconSize) { mutableFloatStateOf(settings.iconSize.toFloat()) }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text("Icon size: ${size.roundToInt()}", color = MaterialTheme.colorScheme.onSurface)
        Slider(
            size, { size = it }, Modifier.semantics { contentDescription = "Icon size" },
            valueRange = 36f..84f, steps = 11, onValueChangeFinished = { onChange(size.roundToInt()) },
        )
        Row(Modifier.fillMaxWidth().height(84.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            sample.forEach { AppIcon(it, size.roundToInt().dp, settings.iconPack, settings.iconStyle) }
        }
    }
}

@Composable
private fun AccentPicker(settings: Settings, onPick: (Int) -> Unit) {
    val dark = isDark(settings.theme)
    Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        Accents.forEachIndexed { index, accent ->
            val chosen = settings.accent == index
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable { onPick(index) }.semantics {
                    contentDescription = "${accent.name} accent"
                    selected = chosen
                },
                Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .then(if (chosen) Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                        .padding(5.dp)
                        .background(if (dark) accent.onDark else accent.onLight, CircleShape),
                )
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            FilterChip(settings.accent == WALLPAPER_ACCENT, { onPick(WALLPAPER_ACCENT) }, { Text("Auto") }, Modifier.padding(start = 4.dp))
        }
    }
}

@Composable
fun HiddenAppsScreen(state: LauncherState, installed: List<AppEntry>, onBack: () -> Unit) {
    val actions = LocalActions.current
    val hidden = installed.filter { it.key in state.hiddenKeys }
    FullPane("Hidden apps", onBack) {
        if (hidden.isEmpty()) {
            Text("Touch and hold an app, then choose Hide app.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.padding(horizontal = 8.dp)) {
            items(hidden, key = { it.key }) { app ->
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, 40.dp, state.settings.iconPack, state.settings.iconStyle)
                    ActionRow(app.label, onClick = { actions.launch(app) }) {
                        TextButton({ actions.edit { s -> s.updateApp(app.key) { it.copy(hidden = false) } } }) { Text("Unhide") }
                    }
                }
            }
        }
    }
}
