package dev.tessera.launcher.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import dev.tessera.launcher.data.finishTask
import dev.tessera.launcher.graph
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val graph = context.graph
        val done = intent.data?.schemeSpecificPart
        val pending = goAsync()
        graph.scope.launch {
            try {
                if (done == null) {
                    graph.remind()
                } else {
                    graph.store.updateNow { it.finishTask(done, System.currentTimeMillis()) }
                    graph.alerts.dropTask(done)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun due(context: Context): PendingIntent = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)

        fun done(context: Context, id: String): PendingIntent =
            PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java).setData(Uri.fromParts("task", id, null)), PendingIntent.FLAG_IMMUTABLE)
    }
}
