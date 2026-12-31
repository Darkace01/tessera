package dev.tessera.launcher.ui.cards

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.provider.Settings.ACTION_BLUETOOTH_SETTINGS
import android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
import android.provider.Settings.ACTION_WIFI_SETTINGS
import android.provider.Settings.Panel
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.apps.render
import dev.tessera.launcher.data.BREAK_MILLIS
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.PinnedShortcut
import dev.tessera.launcher.data.TimerState
import dev.tessera.launcher.data.WORK_MILLIS
import dev.tessera.launcher.data.togglePin
import dev.tessera.launcher.graph
import dev.tessera.launcher.guard.Verdict
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.motion.pressable
import dev.tessera.launcher.ui.motion.rise
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable
import dev.tessera.launcher.ui.touch.combinedClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun formatTimer(millis: Long): String {
    val seconds = (millis + 999) / 1_000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
fun TimerCard(timer: TimerState) {
    val actions = LocalActions.current
    val graph = LocalContext.current.graph
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        now = System.currentTimeMillis()
        while (timer.running) {
            now = System.currentTimeMillis()
            if (now > timer.endsAt + 2_000) actions.edit { it.copy(timer = it.timer.advance(System.currentTimeMillis())) }
            delay(250)
        }
    }
    val change: ((TimerState) -> TimerState) -> Unit = { edit -> actions.edit { it.copy(timer = edit(it.timer)) } }
    CardSurface {
        Text(if (timer.resting) "Break" else "Work timer", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(formatTimer(timer.remaining(now)), Modifier.weight(1f), fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Light)
            if (timer != TimerState()) TextButton({ change { TimerState() } }) { Text("Reset") }
            TextButton({
                if (timer.running) {
                    change { it.pause(System.currentTimeMillis()) }
                } else {
                    if (!graph.alerts.allowed() && Build.VERSION.SDK_INT >= 33) actions.requestPermission(Manifest.permission.POST_NOTIFICATIONS)
                    change { it.start(System.currentTimeMillis()) }
                }
            }) { Text(if (timer.running) "Pause" else "Start") }
        }
        val total = if (timer.resting) BREAK_MILLIS else WORK_MILLIS
        val left by rise((timer.remaining(now).toFloat() / total).coerceIn(0f, 1f))
        LinearProgressIndicator({ left }, Modifier.fillMaxWidth(), drawStopIndicator = {})
        Quiet("25 minutes of work, then a 5 minute break.")
    }
}

@Composable
fun TogglesCard() {
    val context = LocalContext.current
    val actions = LocalActions.current
    val notifications = remember { context.getSystemService(NotificationManager::class.java) }
    var quiet by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        quiet = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        onPauseOrDispose {}
    }
    val torch = rememberTorch()
    CardSurface {
        Text("Quick controls", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth()) {
            if (torch != null) Control("Torch", Icons.Rounded.FlashlightOn, torch.on) { if (!torch.set(!torch.on)) actions.message("The torch is in use by another app") }
            Control("Wi-Fi", Icons.Rounded.Wifi, null) { actions.open(Intent(if (Build.VERSION.SDK_INT >= 29) Panel.ACTION_WIFI else ACTION_WIFI_SETTINGS)) }
            Control("Bluetooth", Icons.Rounded.Bluetooth, null) { actions.open(Intent(ACTION_BLUETOOTH_SETTINGS)) }
            Control("Do not disturb", Icons.Rounded.DoNotDisturbOn, quiet) {
                if (notifications.isNotificationPolicyAccessGranted) {
                    quiet = !quiet
                    notifications.setInterruptionFilter(if (quiet) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
                } else {
                    actions.message("Allow Tessera to change Do not disturb")
                    actions.open(Intent(ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                }
            }
        }
    }
}

@Composable
private fun RowScope.Control(label: String, icon: ImageVector, on: Boolean?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (on == true) colors.primary else colors.surfaceContainerHighest, label = "control")
    Column(
        Modifier.weight(1f).pressable(source, 0.88f).clip(MaterialTheme.shapes.medium).clickable(source, LocalIndication.current, role = if (on == null) Role.Button else Role.Switch, onClick = onClick)
            .semantics(mergeDescendants = true) { if (on != null) stateDescription = if (on) "On" else "Off" }.padding(vertical = 6.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp).background(fill, CircleShape), Alignment.Center) {
            Icon(icon, null, tint = if (on == true) colors.onPrimary else colors.onSurface)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
    }
}

private class Torch(val on: Boolean, val set: (Boolean) -> Boolean)

@Composable
private fun rememberTorch(): Torch? {
    val context = LocalContext.current
    val cameras = remember { context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager }
    val id by produceState<String?>(null) {
        value = withContext(Dispatchers.IO) {
            if (cameras == null || !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) return@withContext null
            runCatching { cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }.getOrNull()
        }
    }
    var on by remember { mutableStateOf(false) }
    val camera = id
    DisposableEffect(camera) {
        if (camera == null || cameras == null) return@DisposableEffect onDispose {}
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == camera) on = enabled
            }
        }
        cameras.registerTorchCallback(callback, null)
        onDispose { cameras.unregisterTorchCallback(callback) }
    }
    if (camera == null || cameras == null) return null
    return Torch(on) { enabled -> runCatching { cameras.setTorchMode(camera, enabled) }.isSuccess }
}

@Composable
fun ShortcutsCard(state: LauncherState) {
    CardSurface {
        Text("Shortcuts", style = MaterialTheme.typography.titleMedium)
        val pins = state.shortcuts.filter { it.packageName !in state.hiddenPackages }
        if (pins.isEmpty()) Quiet("Touch and hold an app, then tap the pin next to one of its shortcuts.")
        FlowRow(Modifier.fillMaxWidth()) { pins.forEach { ShortcutTile(it) } }
    }
}

@Composable
private fun ShortcutTile(pin: PinnedShortcut) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val icon by produceState<ImageBitmap?>(null, pin) {
        value = withContext(Dispatchers.IO) { graph.apps.shortcut(pin)?.let(graph.apps::shortcutIcon)?.let { image: Drawable -> image.render(120) } }
    }
    val remove = {
        graph.togglePin(pin)
        actions.message("Removed ${pin.label}")
    }
    Column(
        Modifier.width(84.dp).clip(MaterialTheme.shapes.medium).combinedClickable(onLongClickLabel = "Remove shortcut", onLongClick = remove) {
            graph.scope.launch(Dispatchers.Main) {
                val info = withContext(Dispatchers.IO) { graph.apps.shortcut(pin) }
                when {
                    info == null -> actions.message("${pin.label} is no longer available. Touch and hold to remove it.")
                    graph.guard.check(pin.packageName) == Verdict.Allow -> graph.apps.launchShortcut(info)
                    else -> graph.apps.findByPackage(pin.packageName)?.let(actions::launch)
                }
            }
        }.padding(8.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally,
    ) {
        val image = icon
        if (image == null) Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) else Image(image, null, Modifier.size(44.dp))
        Text(pin.label, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
