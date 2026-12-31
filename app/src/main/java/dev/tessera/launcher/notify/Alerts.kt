package dev.tessera.launcher.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import dev.tessera.launcher.MainActivity
import dev.tessera.launcher.R
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.usage.formatDuration
import java.time.LocalDate

fun goalLevel(usedMillis: Long, goalMinutes: Int): Int = when {
    goalMinutes <= 0 -> 0
    usedMillis >= goalMinutes * 60_000L -> 2
    usedMillis >= goalMinutes * 54_000L -> 1
    else -> 0
}

class Alerts(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val prefs = context.getSharedPreferences("alerts", Context.MODE_PRIVATE)

    fun allowed() = manager.areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun timer(resting: Boolean) = if (resting) post(TIMER, "Time for a break", "Five minutes. The timer has started.") else post(TIMER, "Break over", "Start the timer when you're ready.")

    fun checkGoal(usedMillis: Long, goalMinutes: Int) {
        val level = goalLevel(usedMillis, goalMinutes)
        val today = "${LocalDate.now()}|$goalMinutes"
        val told = if (prefs.getString(DAY, null) == today) prefs.getInt(LEVEL, 0) else 0
        if (level <= told || !allowed()) return
        prefs.edit { putString(DAY, today).putInt(LEVEL, level) }
        val goal = formatDuration(goalMinutes * 60_000L)
        if (level == 2) post(GOAL, "You've reached your $goal goal", "${formatDuration(usedMillis)} of screen time today.")
        else post(GOAL, "Close to your $goal goal", "${formatDuration(goalMinutes * 60_000L - usedMillis)} left today.")
    }

    fun task(task: TaskItem) = post(TASK, task.text, "Task due", task.id, TASKS, "Task reminders") {
        addAction(0, "Done", ReminderReceiver.done(context, task.id))
    }

    fun dropTask(id: String) = manager.cancel(id, TASK)

    @SuppressLint("MissingPermission")
    private fun post(id: Int, title: String, text: String, tag: String? = null, channel: String = CHANNEL, name: String = "Timer and screen time", more: NotificationCompat.Builder.() -> Unit = {}) {
        if (!allowed()) return
        manager.createNotificationChannel(NotificationChannelCompat.Builder(channel, NotificationManagerCompat.IMPORTANCE_HIGH).setName(name).build())
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            tag,
            id,
            NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_foreground).setContentTitle(title).setContentText(text)
                .setContentIntent(open).setAutoCancel(true).apply(more).build(),
        )
    }

    private companion object {
        const val CHANNEL = "alerts"
        const val TASKS = "tasks"
        const val TASK = 3
        const val TIMER = 1
        const val GOAL = 2
        const val DAY = "day"
        const val LEVEL = "level"
    }
}
