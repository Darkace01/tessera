package dev.tessera.launcher.notify

import android.app.PendingIntent
import android.app.RemoteInput

data class ChatMessage(val sender: String, val text: String, val time: Long, val mine: Boolean, val pending: Boolean = false)

data class ReplyAction(val intent: PendingIntent, val inputs: List<RemoteInput>, val key: String)

data class Conversation(
    val id: String,
    val packageName: String,
    val title: String,
    val messages: List<ChatMessage>,
    val open: PendingIntent? = null,
    val reply: ReplyAction? = null,
    val unread: Boolean = false,
    val key: String? = null,
    val seen: PendingIntent? = null,
    val group: Boolean = false,
) {
    val updatedAt get() = messages.lastOrNull()?.time ?: 0
}

data class Notice(val key: String, val packageName: String, val title: String, val text: String, val time: Long, val open: PendingIntent?)

private const val MAX_MESSAGES = 60

fun mergeMessages(existing: List<ChatMessage>, incoming: List<ChatMessage>): List<ChatMessage> {
    val confirmed = incoming.filter { it.mine }.groupingBy { it.text }.eachCount().toMutableMap()
    val known = existing.filterNot { it.pending }.mapTo(HashSet()) { Triple(it.text, it.time, it.mine) }
    val kept = existing.filterNot { message ->
        if (!message.pending) return@filterNot false
        val left = confirmed[message.text] ?: 0
        val echoed = left > 0 && incoming.any { it.mine && it.text == message.text && Triple(it.text, it.time, true) !in known }
        if (echoed) confirmed[message.text] = left - 1
        echoed
    }
    return (kept + incoming)
        .distinctBy { Triple(it.text, it.time, it.mine) }
        .sortedBy { it.time }
        .takeLast(MAX_MESSAGES)
}
