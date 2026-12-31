package dev.tessera.launcher.notify

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import dev.tessera.launcher.graph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class NotificationHub(private val context: Context) {
    val component = ComponentName(context, TesseraNotificationListener::class.java)

    private val promises = context.getSharedPreferences("digest", Context.MODE_PRIVATE)
    private val connectedFlow = MutableStateFlow(false)
    private val badgeFlow = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val conversationFlow = MutableStateFlow<Map<String, Conversation>>(emptyMap())

    private val noticeFlow = MutableStateFlow<List<Notice>>(emptyList())
    private var service: NotificationListenerService? = null

    val notices: StateFlow<List<Notice>> = noticeFlow
    val connected: StateFlow<Boolean> = connectedFlow
    val badges: StateFlow<Map<String, Int>> = badgeFlow
    val conversations: StateFlow<Map<String, Conversation>> = conversationFlow

    fun allowed() = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun ensureConnected() {
        if (allowed() && !connectedFlow.value) runCatching { NotificationListenerService.requestRebind(component) }
    }

    internal fun connected(source: NotificationListenerService, active: List<StatusBarNotification>) {
        service = source
        connectedFlow.value = true
        updateActive(active)
        active.forEach { capture(it) }
    }

    internal fun disconnected() {
        connectedFlow.value = false
        service = null
        badgeFlow.value = emptyMap()
        noticeFlow.value = emptyList()
    }

    internal fun updateActive(active: List<StatusBarNotification>) {
        val shown = active.filter { it.isClearable && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
        badgeFlow.value = shown.groupingBy { it.packageName }.eachCount()
        noticeFlow.value = shown.mapNotNull(::notice).sortedByDescending { it.time }
    }

    private fun notice(sbn: StatusBarNotification): Notice? {
        val extras = sbn.notification.extras
        if (sbn.packageName == context.packageName || extras.getString(Notification.EXTRA_TEMPLATE)?.endsWith("MessagingStyle") == true) return null
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty().trim()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        if (title.isEmpty() && text.isEmpty()) return null
        return Notice(sbn.key, sbn.packageName, title.ifEmpty { text }, if (title.isEmpty()) "" else text, sbn.postTime, sbn.notification.contentIntent)
    }

    fun promised(packageName: String): Long? = promises.getLong(packageName, 0).takeIf { it > 0 }

    fun promise(packageName: String, until: Long) = promises.edit { putLong(packageName, until) }

    fun waiting(): Int = runCatching { service?.snoozedNotifications?.count { it.packageName != context.packageName } }.getOrNull() ?: 0

    fun clear(keys: List<String>) {
        runCatching { service?.cancelNotifications(keys.toTypedArray()) }
    }

    fun open(notice: Notice): Boolean = notice.open?.let { runCatching { it.sendFromForeground() }.isSuccess } == true

    internal fun capture(sbn: StatusBarNotification): Conversation? {
        val notification = sbn.notification
        val style = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification) }.getOrNull() ?: return null
        val self = style.user.name?.toString()
        val messages = (style.historicMessages + style.messages).mapNotNull { message ->
            val text = message.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val sender = message.person?.name?.toString()
            val mine = message.person == null || (message.person?.key != null && message.person?.key == style.user.key) || sender == self
            ChatMessage(sender.orEmpty(), text, message.timestamp, mine)
        }
        if (messages.isEmpty()) return null
        val title = style.conversationTitle?.toString()?.takeIf { it.isNotBlank() }
            ?: messages.lastOrNull { !it.mine }?.sender?.takeIf { it.isNotBlank() }
            ?: notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: return null
        val shortcut = notification.shortcutId
        val id = "${sbn.packageName}|${sbn.user.hashCode()}|${shortcut ?: sbn.tag ?: sbn.id}"
        var arrived: Conversation? = null
        conversationFlow.update { all ->
            val previous = all[id]
            val merged = mergeMessages(previous?.messages.orEmpty(), messages)
            val hasNew = previous == null || merged.lastOrNull { !it.mine } != previous.messages.lastOrNull { !it.mine }
            val next = Conversation(
                id = id,
                packageName = sbn.packageName,
                title = title,
                messages = merged,
                open = notification.contentIntent ?: previous?.open,
                reply = replyAction(notification, sbn.key) ?: previous?.reply,
                key = sbn.key,
                seen = seenAction(notification),
                unread = hasNew || previous?.unread == true,
                group = style.isGroupConversation || !style.conversationTitle.isNullOrBlank(),
            )
            arrived = next.takeIf { hasNew }
            (all + (id to next)).entries.sortedByDescending { it.value.updatedAt }.take(MAX_CONVERSATIONS).associate { it.toPair() }
        }
        return arrived
    }

    private fun seenAction(notification: Notification): PendingIntent? =
        (0 until NotificationCompat.getActionCount(notification)).mapNotNull { NotificationCompat.getAction(notification, it) }
            .firstOrNull { it.semanticAction == NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ }?.actionIntent

    fun finish(ids: List<String>) {
        val chosen = conversationFlow.value.filterKeys(ids::contains).values
        chosen.forEach { chat ->
            val told = chat.seen?.let { runCatching { it.send() }.isSuccess } == true
            if (!told) chat.key?.let { clear(listOf(it)) }
            markRead(chat.id)
        }
    }

    private fun replyAction(notification: Notification, key: String): ReplyAction? =
        notification.actions.orEmpty().firstNotNullOfOrNull { action ->
            val inputs = action.remoteInputs?.toList().orEmpty()
            if (inputs.none { it.allowFreeFormInput } || action.actionIntent == null) null else ReplyAction(action.actionIntent, inputs, key)
        }

    fun reply(conversation: Conversation, text: String, read: Boolean = true): Boolean {
        val action = conversation.reply ?: return false
        val results = Bundle()
        action.inputs.filter { it.allowFreeFormInput }.forEach { results.putCharSequence(it.resultKey, text) }
        val fill = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        RemoteInput.addResultsToIntent(action.inputs.toTypedArray(), fill, results)
        val sent = runCatching { action.intent.send(context, 0, fill) }.isSuccess
        conversationFlow.update { all ->
            val current = all[conversation.id] ?: return@update all
            val next = if (sent) {
                val time = maxOf(System.currentTimeMillis(), current.updatedAt + 1)
                current.copy(messages = current.messages + ChatMessage("", text, time, mine = true, pending = true), unread = !read && current.unread)
            } else {
                current.copy(reply = null)
            }
            all + (conversation.id to next)
        }
        return sent
    }

    fun open(conversation: Conversation): Boolean {
        val intent = conversation.open ?: return false
        return runCatching { intent.sendFromForeground() }.isSuccess
    }

    fun markRead(id: String) = conversationFlow.update { all ->
        val current = all[id]
        if (current == null || !current.unread) all else all + (id to current.copy(unread = false))
    }

    fun dismiss(id: String) = conversationFlow.update { it - id }

    private companion object {
        const val MAX_CONVERSATIONS = 80
    }
}

fun PendingIntent.sendFromForeground() {
    if (Build.VERSION.SDK_INT >= 34) {
        val options = ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(
                if (Build.VERSION.SDK_INT >= 36) {
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                } else {
                    @Suppress("DEPRECATION")
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                },
            )
        send(options.toBundle())
    } else {
        send()
    }
}

class TesseraNotificationListener : NotificationListenerService() {
    private val hub get() = applicationContext.graph.hub

    override fun onListenerConnected() = hub.connected(this, active())

    override fun onListenerDisconnected() = hub.disconnected()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        hub.capture(sbn)?.let(applicationContext.graph.autoReply::consider)
        hold(sbn)
        hub.updateActive(active())
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) = hub.updateActive(active())

    private fun hold(sbn: StatusBarNotification) {
        val digest = applicationContext.graph.store.state.value?.digest ?: return
        if (!digest.on || !canWait(sbn)) return
        val now = System.currentTimeMillis()
        val until = digest.holdUntil(sbn.packageName, now, hub.promised(sbn.packageName)) ?: return
        if (runCatching { snoozeNotification(sbn.key, until - now) }.isSuccess) hub.promise(sbn.packageName, until)
    }

    private fun canWait(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification
        return sbn.isClearable && sbn.packageName != packageName && notification.fullScreenIntent == null &&
            notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 && notification.category !in URGENT
    }

    private fun active(): List<StatusBarNotification> = runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()
}

private val URGENT = setOf(Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM, Notification.CATEGORY_TRANSPORT)
