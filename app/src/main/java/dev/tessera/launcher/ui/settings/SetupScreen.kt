package dev.tessera.launcher.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.tessera.launcher.Graph
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.ActionRow
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.TextButton

enum class Access(val title: String, val why: String, val icon: ImageVector, val permission: String? = null) {
    Calendar("Calendar", "Shows your next events", Icons.Rounded.CalendarMonth, Manifest.permission.READ_CALENDAR),
    Location("Approximate location", "Shows the weather where you are", Icons.Rounded.Place, Manifest.permission.ACCESS_COARSE_LOCATION),
    Contacts("Contacts", "Finds people when you search", Icons.Rounded.Contacts, Manifest.permission.READ_CONTACTS),
    Alerts("Send notifications", "Tells you when a timer ends or you reach your screen time goal", Icons.Rounded.Timer, "android.permission.POST_NOTIFICATIONS"),
    Listener("Notification access", "Chats, notification counts and music controls", Icons.Rounded.Notifications),
    Usage("Usage access", "Screen time and daily limits", Icons.Rounded.HourglassBottom),
    Widgets("Widgets", "Adds widgets to your cards without asking each time. Tick the always allow box when Android asks.", Icons.Rounded.Widgets),
    Guard("Guard service (accessibility)", "Notices which app comes to the front so app locks, limits, pauses and focus work everywhere. Also turns the screen off and opens the notification shade. It can't read your screen.", Icons.Rounded.Shield),
    ;

    fun granted(graph: Graph): Boolean = when (this) {
        Calendar -> graph.calendar.allowed()
        Location -> graph.location.allowed()
        Contacts -> graph.contacts.allowed()
        Alerts -> Build.VERSION.SDK_INT < 33 || graph.alerts.allowed()
        Listener -> graph.hub.allowed()
        Usage -> graph.usage.allowed()
        Widgets -> graph.widgets.allowed()
        Guard -> graph.guard.serviceEnabled()
    }

    fun screens(context: Context, graph: Graph): List<Intent> = when (this) {
        Listener -> listOfNotNull(
            if (Build.VERSION.SDK_INT >= 30) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, graph.hub.component.flattenToString())
            } else {
                null
            },
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
        Usage -> listOf(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", context.packageName, null)), Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        Guard -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        else -> emptyList()
    }
}

fun missingAccess(graph: Graph): List<Access> = Access.entries.filterNot { it.granted(graph) }

fun nextScreen(missing: List<Access>, after: Access?): Access? = missing.firstOrNull { it.permission == null && (after == null || it > after) }

const val PRIVACY_POLICY_URL = "https://beere-softwares.github.io/tessera/privacy/"

@Composable
fun PrivacyPolicyRow() {
    val actions = LocalActions.current
    ActionRow("Privacy policy", detail = "What Tessera reads and where it goes", onClick = { actions.open(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))) })
}

@Composable
fun GuardConsent(onAgree: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDecline,
        title = { Text("Use the accessibility service?") },
        text = {
            Text(
                "Tessera uses Android's accessibility service to see which app comes to the front, so app locks, time limits, pauses and focus work everywhere. It also uses it to turn the screen off on double tap and to open the notification shade.\n\n" +
                    "It can't read what is on your screen. The name of the open app is only used on this phone and is never sent or shared.\n\n" +
                    "If you agree, turn on Tessera guard and gestures on the next page. You can turn it off there at any time.",
            )
        },
        confirmButton = { TextButton(onAgree) { Text("Agree") } },
        dismissButton = { TextButton(onDecline) { Text("No thanks") } },
    )
}

@Composable
fun rememberWidgetAccess(onAnswer: (Boolean) -> Unit): () -> Unit {
    val widgets = LocalContext.current.graph.widgets
    val actions = LocalActions.current
    var asked by rememberSaveable { mutableIntStateOf(-1) }
    val prompt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (asked >= 0) widgets.delete(asked)
        asked = -1
        val allowed = widgets.allowed()
        if (!allowed && result.resultCode == Activity.RESULT_OK) actions.message("To stop Android asking each time, tick the always allow box")
        onAnswer(allowed)
    }
    return {
        widgets.sample()?.let { sample ->
            asked = widgets.allocate()
            runCatching { prompt.launch(widgets.bindIntent(asked, sample)) }.onFailure {
                widgets.delete(asked)
                asked = -1
                actions.message("Couldn't ask for widget access")
            }
        }
    }
}

@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val graph = context.graph
    val actions = LocalActions.current
    var refresh by remember { mutableIntStateOf(0) }
    var waiting by rememberSaveable { mutableStateOf<Access?>(null) }
    var left by rememberSaveable { mutableStateOf(false) }
    var consent by rememberSaveable { mutableStateOf(false) }
    val missing = remember(refresh) { missingAccess(graph) }

    var answered by remember { mutableIntStateOf(0) }
    val askWidgets = rememberWidgetAccess { allowed ->
        refresh++
        if (allowed) answered++
    }

    fun openScreen(access: Access) {
        waiting = access
        left = false
        val opened = access.screens(context, graph).any { runCatching { context.startActivity(it) }.isSuccess }
        if (!opened) {
            waiting = null
            actions.message("Couldn't open that settings page")
        }
    }
    fun visit(access: Access) {
        when (access) {
            Access.Guard -> consent = true
            Access.Widgets -> askWidgets()
            else -> openScreen(access)
        }
    }
    LaunchedEffect(answered) { if (answered > 0) nextScreen(missingAccess(graph), Access.Widgets)?.let(::visit) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        nextScreen(missingAccess(graph), null)?.let(::visit)
    }
    LifecycleResumeEffect(Unit) {
        refresh++
        waiting?.takeIf { left }?.let { last ->
            waiting = null
            if (last.granted(graph)) nextScreen(missingAccess(graph), last)?.let(::visit)
        }
        onPauseOrDispose { left = waiting != null }
    }

    if (consent) {
        GuardConsent({
            consent = false
            openScreen(Access.Guard)
        }, { consent = false })
    }
    FullPane("Set up Tessera", onDone) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            Text(
                if (missing.isEmpty()) "Everything is on. You're ready to go."
                else "Allow these now and everything works from the start. Android asks for the first ones together, then takes you through the others one by one. Come back after each settings page and the next opens by itself.",
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Access.entries.forEach { access ->
                val on = access !in missing
                ActionRow(access.title, access.icon, access.why, onClick = if (on) null else ({ if (access.permission != null) actions.requestPermission(access.permission) else visit(access) })) {
                    if (on) Icon(Icons.Rounded.CheckCircle, "On", tint = MaterialTheme.colorScheme.primary)
                    else Text("Allow", color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                "What Tessera reads stays on this phone, except a rough position used to get your weather. You can turn any of these off later.",
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            PrivacyPolicyRow()
            if (Build.VERSION.SDK_INT >= 33 && missing.any { it.permission == null }) {
                ActionRow(
                    "Is a switch greyed out?",
                    detail = "Android does this for apps from outside Google Play. Tap here, open the menu at the top right and choose Allow restricted settings.",
                    onClick = { actions.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) },
                )
            }
        }
        Column(Modifier.padding(horizontal = 22.dp, vertical = 10.dp)) {
            if (missing.isEmpty()) {
                Button(onDone, Modifier.fillMaxWidth()) { Text("Done") }
            } else {
                Button({
                    val together = missing.mapNotNull { it.permission }
                    if (together.isNotEmpty()) ask.launch(together.toTypedArray()) else nextScreen(missing, null)?.let(::visit)
                }, Modifier.fillMaxWidth()) { Text("Allow all") }
                TextButton(onDone, Modifier.fillMaxWidth()) { Text("Not now") }
            }
        }
    }
}
