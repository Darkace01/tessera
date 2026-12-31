package dev.tessera.launcher.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.BuildConfig
import dev.tessera.launcher.apps.IconPackInfo
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.AppFont
import dev.tessera.launcher.data.CORNERS
import dev.tessera.launcher.data.ClockStyle
import dev.tessera.launcher.data.DrawerPosition
import dev.tessera.launcher.data.DrawerSide
import dev.tessera.launcher.data.DrawerStyle
import dev.tessera.launcher.data.GAPS
import dev.tessera.launcher.data.HourFormat
import dev.tessera.launcher.data.ICON_SIZES
import dev.tessera.launcher.data.IconShape
import dev.tessera.launcher.data.IconStyle
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.Settings
import dev.tessera.launcher.data.SwipeDownAction
import dev.tessera.launcher.data.SwipeUpAction
import dev.tessera.launcher.data.ThemeMode
import dev.tessera.launcher.data.autoSortAll
import dev.tessera.launcher.data.backupText
import dev.tessera.launcher.data.reconcile
import dev.tessera.launcher.data.restore
import dev.tessera.launcher.data.updateApp
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.LocalWallpaperVisible
import dev.tessera.launcher.ui.cards.ClockFace
import dev.tessera.launcher.ui.motion.Unfold
import dev.tessera.launcher.ui.theme.Accents
import dev.tessera.launcher.ui.theme.CUSTOM_ACCENT
import dev.tessera.launcher.ui.theme.WALLPAPER_ACCENT
import dev.tessera.launcher.ui.theme.family
import dev.tessera.launcher.ui.theme.isDark
import dev.tessera.launcher.ui.tiles.Swatch
import dev.tessera.launcher.ui.touch.FilterChip
import dev.tessera.launcher.ui.touch.Haptics
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.LocalTouch
import dev.tessera.launcher.ui.touch.Slider
import dev.tessera.launcher.ui.touch.Switch
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.Touch
import dev.tessera.launcher.ui.touch.clickable
import dev.tessera.launcher.ui.touch.selectable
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
fun SettingsScreen(state: LauncherState, dressed: Boolean, onHidden: () -> Unit, onDigest: () -> Unit, onSetup: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val actions = LocalActions.current
    val graph = context.graph
    val scope = rememberCoroutineScope()
    val settings = state.settings
    val installed by graph.apps.installed.collectAsStateWithLifecycle()
    var refresh by remember { mutableIntStateOf(0) }
    var guardConsent by remember { mutableStateOf(false) }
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

    val scroll = rememberScrollState()
    val accordion = rememberAccordion(scroll)
    val default = remember(refresh) { actions.isDefault() }
    val granted = remember(refresh) { Access.entries.filter { it.granted(graph) } }
    val askWidgets = rememberWidgetAccess { refresh++ }
    val sample = remember(installed, state.favourites, state.hiddenKeys) {
        (state.favourites.mapNotNull { key -> installed.firstOrNull { it.key == key } } + installed).distinct().filter { it.key !in state.hiddenKeys }.take(4)
    }

    FullPane("Settings", onBack) {
        Column(Modifier.verticalScroll(scroll).padding(horizontal = 12.dp).padding(top = 4.dp, bottom = 32.dp), Arrangement.spacedBy(10.dp)) {
            Preview(settings, sample)
            if (!default) Banner("Make Tessera your home app", "Pressing home will open it", Icons.Rounded.Home, actions::becomeDefault)
            else if (granted.size < Access.entries.size) Banner("Finish setting up", (Access.entries.size - granted.size).let { if (it == 1) "1 permission is off" else "$it permissions are off" }, Icons.Rounded.CheckCircle, onSetup)

            if (dressed) Hint("Focus is using its own look right now. Changes to colours, icons and layout show when it ends.")
            AccordionSection(accordion, "Looks", if (state.looks.isEmpty()) "Ready-made styles, or save and share yours" else "${state.looks.size} saved", Icons.Rounded.Style) { LooksRow(state) }

            AccordionSection(accordion, "Colours", "${settings.theme.name} theme, ${accentName(settings)}", Icons.Rounded.Palette) {
                Label("Theme")
                Choices(ThemeMode.entries, settings.theme, { it.name }) { mode -> set { it.copy(theme = mode) } }
                PrimaryColour(settings) { next -> set { it.copy(accent = next.accent, customAccent = next.customAccent, backdrop = next.backdrop) } }
                Toggle("Show wallpaper", settings.showWallpaper) { on -> set { it.copy(showWallpaper = on) } }
                Unfold(settings.showWallpaper) {
                    Column {
                        ActionRow("Choose wallpaper", onClick = { actions.open(Intent(Intent.ACTION_SET_WALLPAPER)) })
                        SliderRow("Wallpaper dimming", settings.wallpaperDim, 0f..0.9f) { dim -> set { it.copy(wallpaperDim = dim) } }
                    }
                }
            }

            AccordionSection(accordion, "Background and shape", listOf("Wallpaper".takeIf { settings.showWallpaper } ?: "Photos", "corners ${settings.corners}", "spacing ${settings.gap}").joinToString(", "), Icons.Rounded.Wallpaper) {
                Hint("Use your own photos, one for light themes and one for dark.")
                PhotoRows()
                Unfold(LocalWallpaperVisible.current) {
                    Column {
                        if (!settings.showWallpaper) SliderRow("Photo dimming", settings.wallpaperDim, 0f..0.9f) { dim -> set { it.copy(wallpaperDim = dim) } }
                        SliderRow("Card opacity", settings.cardOpacity, 0.2f..1f) { value -> set { it.copy(cardOpacity = value) } }
                        if (android.os.Build.VERSION.SDK_INT >= 31) SliderRow("Background blur", settings.backdropBlur.toFloat(), 0f..40f) { value -> set { it.copy(backdropBlur = value.roundToInt()) } }
                    }
                }
                SliderRow("Rounded corners", settings.corners.toFloat(), CORNERS.first.toFloat()..CORNERS.last.toFloat()) { value -> set { it.copy(corners = value.roundToInt()) } }
                SliderRow("Spacing", settings.gap.toFloat(), GAPS.first.toFloat()..GAPS.last.toFloat()) { value -> set { it.copy(gap = value.roundToInt()) } }
            }

            AccordionSection(accordion, "Icons", listOfNotNull(settings.iconStyle.title, "with backgrounds".takeIf { settings.iconBackground }, "size ${settings.iconSize}").joinToString(", "), Icons.Rounded.Apps) {
                Label("Style")
                Choices(IconStyle.entries, settings.iconStyle, { it.title }) { style -> set { it.copy(iconStyle = style) } }
                Toggle("Icon backgrounds", settings.iconBackground) { on -> set { it.copy(iconBackground = on) } }
                Unfold(settings.iconBackground) { Choices(IconShape.entries, settings.iconShape, { it.title }) { shape -> set { it.copy(iconShape = shape) } } }
                Toggle("App names", settings.showLabels) { on -> set { it.copy(showLabels = on) } }
                IconSizeRow(settings, sample) { size -> set { it.copy(iconSize = size) } }
                if (packs.isNotEmpty()) {
                    Label("Icon pack")
                    Choices(listOf(null) + packs, packs.firstOrNull { it.packageName == settings.iconPack }, { it?.label ?: "System" }) { pack ->
                        set { if (pack == null) it.copy(iconPack = null) else it.copy(iconPack = pack.packageName, iconStyle = IconStyle.Colour) }
                    }
                }
                Hint("To make one app bigger or stand out, touch and hold it and choose Tile size or Important app.")
            }

            AccordionSection(accordion, "Text and motion", "${settings.font.title}, ${settings.motion.title.lowercase()} animations", Icons.Rounded.TextFields) {
                Label("Font")
                Choices(AppFont.entries, settings.font, { it.title }, { androidx.compose.ui.text.TextStyle(fontFamily = it.family) }) { font -> set { it.copy(font = font) } }
                Label("Text size")
                Choices(textSizes, textSizes.firstOrNull { it.first == settings.textScale }, { it?.second.orEmpty() }) { size -> size?.let { (scale, _) -> set { it.copy(textScale = scale) } } }
                Label("Animations")
                Choices(Motion.entries, settings.motion, { it.title }) { motion -> set { it.copy(motion = motion) } }
                Hint(
                    when (settings.motion) {
                        Motion.Lively -> "Drawer icons move by themselves now and then."
                        Motion.Gentle -> "Things move only when you use them."
                        Motion.Off -> "Nothing moves."
                    },
                )
            }

            AccordionSection(accordion, "Clock and top bar", listOfNotNull("${settings.clockStyle.title} clock", "seconds".takeIf { settings.showSeconds }).joinToString(", "), Icons.Rounded.Schedule) {
                ClockStyles(settings) { style -> set { it.copy(clockStyle = style) } }
                Choices(HourFormat.entries, settings.hours, { it.title }) { hours -> set { it.copy(hours = hours) } }
                Toggle("Show seconds", settings.showSeconds) { on -> set { it.copy(showSeconds = on) } }
                Toggle("Time and weather above apps", settings.showGlance) { on -> set { it.copy(showGlance = on) } }
                Toggle("Hide the status bar", settings.hideStatusBar, "Shows Wi-Fi and battery in its place") { on -> set { it.copy(hideStatusBar = on) } }
            }

            AccordionSection(accordion, "Drawers", "${settings.drawerPosition.title}, ${settings.drawerSide.title.lowercase()}", Icons.Rounded.ViewAgenda) {
                Label("Style")
                Choices(DrawerStyle.entries, settings.drawerStyle, { it.title }) { style -> set { it.copy(drawerStyle = style) } }
                Toggle("Backgrounds behind drawer icons", settings.drawerIconBackground) { on -> set { it.copy(drawerIconBackground = on) } }
                Toggle("A different colour for each drawer", settings.rainbowDrawers) { on -> set { it.copy(rainbowDrawers = on) } }
                Toggle("Close drawers when you leave", settings.closeOnLeave, "Your home screen is tidy when you come back") { on -> set { it.copy(closeOnLeave = on) } }
                Label("Position")
                Choices(DrawerPosition.entries, settings.drawerPosition, { it.title }) { position -> set { it.copy(drawerPosition = position) } }
                Label("Side")
                Choices(DrawerSide.entries, settings.drawerSide, { it.title }) { side -> set { it.copy(drawerSide = side) } }
                Toggle("Sort new apps into drawers", settings.autoSort, "Otherwise you'll find them in All apps") { on -> set { it.copy(autoSort = on) } }
                Toggle("Show the app box", settings.showAppBox, "A drawer for apps that aren't in any other") { on -> set { it.copy(showAppBox = on) } }
                Toggle("Time spent per drawer", settings.showUsage) { on -> set { it.copy(showUsage = on) } }
                ActionRow("Sort all apps again", detail = "Replaces your current drawers", onClick = { confirmSort = true })
                Hint("Touch and hold a drawer, then drag it to move it.")
            }

            AccordionSection(accordion, "Apps", if (state.hiddenKeys.isEmpty()) "Suggestions, notification counts, hidden apps" else "${state.hiddenKeys.size} hidden", Icons.Rounded.AutoAwesome) {
                Toggle("Suggested apps row", settings.showSuggestions, "The row at the top with what you usually open at this time") { on -> set { it.copy(showSuggestions = on) } }
                Toggle("Suggest apps that are in the dock", settings.suggestDocked) { on -> set { it.copy(suggestDocked = on) } }
                Toggle("Live information on bigger tiles", settings.liveTiles, "Never shown for locked apps") { on -> set { it.copy(liveTiles = on) } }
                Toggle("Notification counts", settings.showBadges) { on -> set { it.copy(showBadges = on) } }
                ActionRow("Hidden apps", detail = "${state.hiddenKeys.size} hidden", onClick = {
                    if (graph.guard.canAuthenticate()) actions.authenticate("Show hidden apps", onHidden) else onHidden()
                })
            }

            AccordionSection(accordion, "Gestures", "Up: ${settings.swipeUp.title.lowercase()}, down: ${listOf(settings.swipeDownLeft, settings.swipeDown).distinct().joinToString(" and ") { it.name.lowercase() }}", Icons.Rounded.Swipe) {
                Label("Swipe up")
                Choices(SwipeUpAction.entries, settings.swipeUp, { it.title }) { action -> set { it.copy(swipeUp = action) } }
                Hint("Swiping down closes any open drawers first.")
                Label("Swipe down on the left")
                Choices(SwipeDownAction.entries, settings.swipeDownLeft, { it.name }) { action -> set { it.copy(swipeDownLeft = action) } }
                Label("Swipe down on the right")
                Choices(SwipeDownAction.entries, settings.swipeDown, { it.name }) { action -> set { it.copy(swipeDown = action) } }
                Toggle("Double tap to turn off the screen", settings.doubleTapToLock) { on -> set { it.copy(doubleTapToLock = on) } }
            }

            if (remember { Haptics.available(context) }) {
                AccordionSection(accordion, "Haptic feedback", if (settings.haptics) "On, ${(settings.hapticStrength * 100).roundToInt()}% strength" else "Off", Icons.Rounded.Vibration) {
                    HapticsSection(settings) { change -> set(change) }
                }
            }

            AccordionSection(accordion, "Screen time", "Daily goal", Icons.Rounded.HourglassBottom) { GoalChips(state) }

            ActionRow("Notification digest", Icons.Rounded.Notifications, if (state.digest.on) "On for ${state.digest.apps.size} apps" else "Get less important notifications together, at set times", onClick = onDigest)

            AccordionSection(accordion, "Permissions", "${granted.size} of ${Access.entries.size} on", Icons.Rounded.Shield) {
                Hint("Everything here is optional. What Tessera reads stays on this device, except a rough position used to get your weather.")
                if (granted.size < Access.entries.size) ActionRow("Set up permissions", detail = "Go through everything that's off in one go", tint = MaterialTheme.colorScheme.primary, onClick = onSetup)
                Access.entries.forEach { access ->
                    PermissionRow(access.title, access.why, access in granted) {
                        if (access == Access.Guard && access !in granted) {
                            guardConsent = true
                        } else if (access == Access.Widgets) {
                            if (access !in granted) askWidgets()
                        } else {
                            val opened = access.screens(context, graph).any { runCatching { context.startActivity(it) }.isSuccess }
                            if (!opened) access.permission?.let(actions::requestPermission)
                        }
                    }
                }
                PrivacyPolicyRow()
            }

            AccordionSection(accordion, "Backup", "Save or restore your setup", Icons.Rounded.Save) {
                ActionRow("Save a backup", detail = "Drawers, cards, notes and settings, in a plain text file", onClick = { export.launch("tessera-${LocalDate.now()}.json") })
                ActionRow("Restore a backup", onClick = {
                    val open = { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                    if (state.lockedPackages.isNotEmpty() || state.hiddenKeys.isNotEmpty()) actions.authenticate("Restore a backup", open) else open()
                })
                AutoBackup()
            }
            ActionRow("Take the tour", detail = "A short walkthrough of the home screen", onClick = {
                actions.edit { it.copy(touring = true) }
                onBack()
            })
            Hint("Tessera ${BuildConfig.VERSION_NAME}")
        }
    }
    if (guardConsent) {
        GuardConsent({
            guardConsent = false
            Access.Guard.screens(context, graph).any { runCatching { context.startActivity(it) }.isSuccess }
        }, { guardConsent = false })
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

private val textSizes = listOf(0.9f to "Small", 1f to "Normal", 1.15f to "Large", 1.3f to "Larger", 1.45f to "Largest")

private fun accentName(settings: Settings) = when (settings.accent) {
    CUSTOM_ACCENT -> "your own colour"
    WALLPAPER_ACCENT -> "wallpaper colour"
    else -> Accents.getOrElse(settings.accent) { Accents[0] }.name.lowercase()
}

@Composable
private fun Preview(settings: Settings, sample: List<AppEntry>) {
    Column(
        Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large).padding(16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        ClockFace(settings, small = true)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            sample.forEach { AppIcon(it, settings.iconSize.coerceAtMost(64).dp, settings.iconPack, settings.iconStyle) }
        }
    }
}

@Composable
private fun Banner(title: String, detail: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.primary).clickable(onClick = onClick).padding(16.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = colors.onPrimary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onPrimary)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimary)
        }
    }
}

@Composable
private fun ClockStyles(settings: Settings, onPick: (ClockStyle) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp)) {
        ClockStyle.entries.forEach { style ->
            val chosen = settings.clockStyle == style
            Column(
                Modifier.width(180.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .then(if (chosen) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large) else Modifier)
                    .selectable(chosen, role = Role.RadioButton) { onPick(style) }.padding(12.dp),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(72.dp), Alignment.Center) { ClockFace(settings.copy(clockStyle = style, showSeconds = false), small = true) }
                Text(style.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private suspend fun writeBackup(context: android.content.Context, uri: Uri, state: LauncherState) = withContext(Dispatchers.IO) {
    runCatching {
        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(state.backupText().encodeToByteArray()) }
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
private fun HapticsSection(settings: Settings, set: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val touch = LocalTouch.current
    var strength by remember(settings.hapticStrength) { mutableFloatStateOf(settings.hapticStrength) }
    var blocked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        blocked = Haptics.blockedBySystem(context)
        onPauseOrDispose {}
    }
    Toggle("Haptic feedback", settings.haptics, if (blocked) "Touch vibration is off in your phone's settings, so you won't feel anything" else "Small vibrations when you tap, hold and swipe") { on ->
        if (on) touch?.play(Touch.Confirm, settings.hapticStrength)
        set { it.copy(haptics = on) }
    }
    if (settings.haptics) Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text("Strength: ${(strength * 100).roundToInt()}%", color = MaterialTheme.colorScheme.onSurface)
        Slider(
            strength, { strength = it }, Modifier.semantics { contentDescription = "Haptic strength" },
            valueRange = 0.1f..1f, steps = 8,
            onValueChangeFinished = {
                touch?.play(Touch.Hold, strength)
                set { it.copy(hapticStrength = strength) }
            },
            onNotch = { touch?.play(Touch.Tap, it) },
        )
    }
}

@Composable
private fun IconSizeRow(settings: Settings, sample: List<AppEntry>, onChange: (Int) -> Unit) {
    var size by remember(settings.iconSize) { mutableFloatStateOf(settings.iconSize.toFloat()) }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        Text("Icon size: ${size.roundToInt()}", color = MaterialTheme.colorScheme.onSurface)
        Slider(
            size, { size = it }, Modifier.semantics { contentDescription = "Icon size" },
            valueRange = ICON_SIZES.first.toFloat()..ICON_SIZES.last.toFloat(), steps = 22, onValueChangeFinished = { onChange(size.roundToInt()) },
        )
        Row(Modifier.fillMaxWidth().height(maxOf(84, size.roundToInt()).dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            sample.take(if (size > 80) 2 else 4).forEach { AppIcon(it, size.roundToInt().dp, settings.iconPack, settings.iconStyle) }
        }
    }
}

@Composable
private fun PrimaryColour(settings: Settings, onChange: (Settings) -> Unit) {
    val dark = isDark(settings.theme, settings.backdrop)
    val primary = MaterialTheme.colorScheme.primary.toArgb()
    val background = MaterialTheme.colorScheme.background.toArgb()
    var picking by remember { mutableStateOf(false) }
    var painting by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 14.dp)) {
        Text("Primary colour", Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Accents.forEachIndexed { index, accent ->
                Swatch(if (dark) accent.onDark else accent.onLight, settings.accent == index, "${accent.name} colour") { onChange(settings.copy(accent = index)) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(settings.accent == CUSTOM_ACCENT, { picking = true }, { Text("Your own colour") })
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                FilterChip(settings.accent == WALLPAPER_ACCENT, { onChange(settings.copy(accent = WALLPAPER_ACCENT)) }, { Text("From wallpaper") })
            }
        }
        Text("Background colour", Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(settings.backdrop == null, { onChange(settings.copy(backdrop = null)) }, { Text("From theme") })
            FilterChip(settings.backdrop != null, { painting = true }, { Text("Your own colour") })
        }
    }
    if (picking) ColourDialog("Primary colour", primary, { picking = false }) { onChange(settings.copy(accent = CUSTOM_ACCENT, customAccent = it)) }
    if (painting) ColourDialog("Background colour", background, { painting = false }) { onChange(settings.copy(backdrop = it)) }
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
