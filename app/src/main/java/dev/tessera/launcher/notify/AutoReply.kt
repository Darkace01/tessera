package dev.tessera.launcher.notify

import android.content.Context
import androidx.core.content.edit
import dev.tessera.launcher.data.FocusState
import dev.tessera.launcher.data.StateStore
import dev.tessera.launcher.data.during
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

fun shouldAutoReply(focus: FocusState, conversation: Conversation, now: Long): Boolean {
    val last = conversation.messages.lastOrNull() ?: return false
    val shortCode = conversation.title.none { it.isLetter() } && conversation.title.count { it.isDigit() } < 7
    return focus.replying && focus.reply.isNotBlank() && focus.isActive(now) && conversation.packageName !in focus.allowed &&
        !conversation.group && !last.mine && now - last.time in -FRESH..FRESH && !shortCode
}

private const val FRESH = 2 * 60_000L

class AutoReply(context: Context, private val store: StateStore, private val hub: NotificationHub, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("auto_reply", Context.MODE_PRIVATE)
    private val lock = Mutex()

    fun consider(conversation: Conversation) {
        scope.launch {
            val now = System.currentTimeMillis()
            val focus = store.current().during(now).focus
            if (conversation.reply == null || !shouldAutoReply(focus, conversation, now)) return@launch
            val first = lock.withLock {
                val session = focus.session(now)
                val answered = if (prefs.getLong(SESSION, 0) == session) prefs.getStringSet(ANSWERED, null).orEmpty() else emptySet()
                val id = conversation.id.hashCode().toString()
                (id !in answered).also { fresh -> if (fresh) prefs.edit { putLong(SESSION, session).putStringSet(ANSWERED, answered + id) } }
            }
            if (first) hub.reply(conversation, focus.reply, read = false)
        }
    }

    private companion object {
        const val SESSION = "session"
        const val ANSWERED = "answered"
    }
}
