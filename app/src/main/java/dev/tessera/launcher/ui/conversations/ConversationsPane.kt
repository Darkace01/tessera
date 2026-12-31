package dev.tessera.launcher.ui.conversations

import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.graph
import dev.tessera.launcher.guard.Verdict
import dev.tessera.launcher.notify.Conversation
import dev.tessera.launcher.notify.Notice
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.motion.LocalMotion
import dev.tessera.launcher.ui.motion.moving
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.IconButton
import dev.tessera.launcher.ui.touch.SegmentedButton
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.clickable
import kotlinx.coroutines.launch

fun visibleConversations(all: Map<String, Conversation>, state: LauncherState, focused: Boolean): List<Conversation> =
    all.values
        .filter { it.packageName !in state.hiddenPackages && it.packageName !in state.lockedPackages }
        .filter { !focused || it.packageName in state.focus.allowed }
        .sortedByDescending { it.updatedAt }

@Composable
fun ConversationsPane(state: LauncherState, focused: Boolean, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val connected by graph.hub.connected.collectAsStateWithLifecycle()
    val all by graph.hub.conversations.collectAsStateWithLifecycle()
    val received by graph.hub.notices.collectAsStateWithLifecycle()
    val notices = remember(received, state, focused) { visibleNotices(received, state, focused) }
    val visible = remember(all, state, focused) { visibleConversations(all, state, focused) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = visible.firstOrNull { it.id == openId }

    var assisting by rememberSaveable { mutableStateOf(false) }
    val unread = visible.filter { it.unread }

    Column(modifier.fillMaxSize().padding(contentPadding)) {
        if (open == null || assisting) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                SegmentedButton(!assisting, { assisting = false }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(if (unread.isEmpty()) "Chats" else "Chats (${unread.size})") }
                SegmentedButton(assisting, { assisting = true }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Assistant") }
            }
        }
        if (assisting) {
            AssistantPane(state)
            return@Column
        }
        val screen = when {
            open != null -> open.id
            !connected && !graph.hub.allowed() -> ACCESS
            else -> LIST
        }
        val enter = if (LocalMotion.current == Motion.Off) EnterTransition.None else fadeIn() + scaleIn(initialScale = 0.96f)
        val exit = if (LocalMotion.current == Motion.Off) ExitTransition.None else fadeOut()
        AnimatedContent(screen, transitionSpec = { enter togetherWith exit }, label = "conversations") { shown -> when (shown) {
            !in setOf(ACCESS, LIST) -> {
                val last = remember { arrayOf(open) }
                (visible.firstOrNull { it.id == shown } ?: last[0])?.let {
                    last[0] = it
                    Thread(it, state, onBack = { openId = null })
                }
            }
            ACCESS -> Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                Text("Conversations", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "See messages from every chat app in one list and reply without opening it. Tessera reads them from notifications, keeps them in memory only and never sends them anywhere.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button({ actions.open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Allow notification access") }
            }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                item(key = "title") {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Conversations", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                        if (unread.isNotEmpty()) TextButton({ graph.hub.finish(unread.map { it.id }) }) { Text("Mark all as read") }
                    }
                }
                if (visible.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "New messages show up here as they arrive.",
                            Modifier.padding(horizontal = 12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(visible, key = { it.id }) { conversation ->
                    ConversationRow(conversation, state, { openId = conversation.id }, { graph.hub.finish(listOf(conversation.id)) }, { graph.hub.dismiss(conversation.id) }, moving())
                }
                if (notices.isNotEmpty()) {
                    item(key = "notices") {
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Notifications", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                            TextButton({ graph.hub.clear(notices.map { it.key }) }) { Text("Clear all") }
                        }
                    }
                    items(notices, key = { "notice:${it.key}" }) { notice -> NoticeRow(notice, state, moving()) }
                }
            }
        } }
    }
}

private const val ACCESS = "access"
private const val LIST = "list"

fun visibleNotices(all: List<Notice>, state: LauncherState, focused: Boolean): List<Notice> =
    all.filter { it.packageName !in state.hiddenPackages && it.packageName !in state.lockedPackages && (!focused || it.packageName in state.focus.allowed) }

@Composable
private fun NoticeRow(notice: Notice, state: LauncherState, modifier: Modifier) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val app = graph.apps.findByPackage(notice.packageName)
    val open: () -> Unit = {
        graph.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
            if (graph.guard.check(notice.packageName) != Verdict.Allow || !graph.hub.open(notice)) app?.let(actions::launch) else graph.hub.clear(listOf(notice.key))
        }
    }
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = open).padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        if (app != null) AppIcon(app, 40.dp, state.settings.iconPack, state.settings.iconStyle)
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(notice.title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(relativeTime(notice.time), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (notice.text.isNotBlank()) Text(notice.text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        IconButton({ graph.hub.clear(listOf(notice.key)) }) { Icon(Icons.Rounded.Close, "Clear ${notice.title}", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private fun relativeTime(time: Long): String {
    val now = System.currentTimeMillis()
    if (now - time < DateUtils.MINUTE_IN_MILLIS) return "Now"
    return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
}

@Composable
private fun ConversationRow(conversation: Conversation, state: LauncherState, onOpen: () -> Unit, onRead: () -> Unit, onDismiss: () -> Unit, modifier: Modifier) {
    val app = LocalContext.current.graph.apps.findByPackage(conversation.packageName)
    val last = conversation.messages.last()
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onOpen).padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        app?.let { AppIcon(it, 40.dp, state.settings.iconPack, state.settings.iconStyle) }
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(
                    conversation.title,
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = if (conversation.unread) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    relativeTime(last.time),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (conversation.unread) Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
            }
            Text(
                if (last.mine) "You: ${last.text}" else last.text,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (conversation.unread) IconButton(onRead) { Icon(Icons.Rounded.DoneAll, "Mark ${conversation.title} as read", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) }
        IconButton(onDismiss) { Icon(Icons.Rounded.Close, "Remove ${conversation.title}", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Thread(conversation: Conversation, state: LauncherState, onBack: () -> Unit) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val draft = key(conversation.id) { rememberTextFieldState() }
    BackHandler(onBack = onBack)
    LaunchedEffect(conversation.messages) { graph.hub.markRead(conversation.id) }

    val send = {
        val text = draft.text.toString().trim()
        if (text.isNotEmpty()) {
            if (graph.hub.reply(conversation, text)) draft.clearText() else actions.message("Couldn't send. Open the app to reply.")
        }
    }
    val group = conversation.messages.filter { !it.mine }.distinctBy { it.sender }.size > 1

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onBackground) }
            Text(
                conversation.title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton({
                graph.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    val app = graph.apps.findByPackage(conversation.packageName)
                    if (graph.guard.check(conversation.packageName) != Verdict.Allow || !graph.hub.open(conversation)) app?.let(actions::launch)
                }
            }) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open in app", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
        ) {
            items(conversation.messages.asReversed()) { message ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start) {
                    if (group && !message.mine) {
                        Text(message.sender, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        message.text,
                        Modifier
                            .widthIn(max = 300.dp)
                            .background(
                                if (message.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                RoundedCornerShape(16.dp),
                            )
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        if (conversation.reply != null) {
            OutlinedTextField(
                draft,
                Modifier.fillMaxWidth().padding(8.dp),
                placeholder = { Text("Reply") },
                shape = MaterialTheme.shapes.extraLarge,
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                onKeyboardAction = { send() },
                trailingIcon = {
                    IconButton(send, enabled = draft.text.isNotBlank()) { Icon(Icons.AutoMirrored.Rounded.Send, "Send") }
                },
            )
        } else {
            Text("Open the app to reply.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
