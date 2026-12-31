package dev.tessera.fixture

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput

private const val TAG = "Fixture"
private const val REPLY = "reply"
private val me = Person.Builder().setName("Me").setKey("me").build()
private val sam = Person.Builder().setName("Sam").setKey("sam").build()
private val messages = mutableListOf(NotificationCompat.MessagingStyle.Message("Are we still on for tonight?", System.currentTimeMillis(), sam))
private var session: MediaSession? = null

class FixtureActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "Fixture is open" })
        intent.getStringExtra("say")?.let { messages += NotificationCompat.MessagingStyle.Message(it, System.currentTimeMillis(), sam) }
        post(this)
        postPlain(this)
        playMusic(applicationContext, intent.getStringExtra("track") ?: "Test Track", intent.getStringExtra("artist") ?: "Fixture Band")
    }
}

class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(REPLY) ?: return
        Log.i(TAG, "reply=$text")
        messages += NotificationCompat.MessagingStyle.Message(text, System.currentTimeMillis(), null as Person?)
        post(context)
    }
}

class ReadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "read")
        context.getSystemService(NotificationManager::class.java).cancel(7)
    }
}

private fun post(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel("chat", "Chat", NotificationManager.IMPORTANCE_DEFAULT))
    val style = NotificationCompat.MessagingStyle(me)
    messages.forEach(style::addMessage)
    val open = PendingIntent.getActivity(context, 0, Intent(context, FixtureActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val reply = PendingIntent.getBroadcast(context, 1, Intent(context, ReplyReceiver::class.java), PendingIntent.FLAG_MUTABLE)
    val action = NotificationCompat.Action.Builder(0, "Reply", reply).addRemoteInput(RemoteInput.Builder(REPLY).setLabel("Reply").build()).build()
    val read = PendingIntent.getBroadcast(context, 2, Intent(context, ReadReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
    val seen = NotificationCompat.Action.Builder(0, "Mark as read", read).setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ).setShowsUserInterface(false).build()
    manager.notify(
        7,
        NotificationCompat.Builder(context, "chat")
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setStyle(style)
            .setContentIntent(open)
            .addAction(action)
            .addAction(seen)
            .build(),
    )
}

private fun postPlain(context: Context) = context.getSystemService(NotificationManager::class.java).notify(
    8,
    NotificationCompat.Builder(context, "chat").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Parcel arriving today").setContentText("Two stops away").build(),
)

private fun cover(): Bitmap {
    val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    Canvas(bitmap).apply {
        drawColor(Color.rgb(30, 60, 110))
        repeat(5) {
            paint.color = Color.rgb(240, 110 + it * 25, 70 + it * 20)
            drawCircle(200f, 230f, 170f - it * 32, paint)
        }
    }
    return bitmap
}

private fun playMusic(context: Context, track: String, artist: String) {
    if (session != null) return
    var liked = false
    var active = true
    fun state(playing: Boolean) = PlaybackState.Builder()
        .addCustomAction("like", if (liked) "Unlike" else "Like", if (liked) android.R.drawable.star_on else android.R.drawable.star_off)
        .addCustomAction("save", "Save", android.R.drawable.ic_menu_save)
        .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT)
        .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, 60_000, 1f)
        .build()
    session = MediaSession(context, TAG).apply {
        setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, 200_000)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover())
                .build(),
        )
        setPlaybackState(state(true))
        setCallback(object : MediaSession.Callback() {
            override fun onCustomAction(action: String, extras: Bundle?) {
                Log.i(TAG, "custom=$action")
                if (action == "like") liked = !liked
                setPlaybackState(state(active))
            }

            override fun onPause() {
                active = false
                Log.i(TAG, "pause")
                setPlaybackState(state(false))
            }

            override fun onPlay() {
                active = true
                Log.i(TAG, "play")
                setPlaybackState(state(true))
            }
        })
        isActive = true
    }
}
