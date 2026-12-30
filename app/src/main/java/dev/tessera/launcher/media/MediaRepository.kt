package dev.tessera.launcher.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.Rating
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.ImageBitmap
import dev.tessera.launcher.R
import dev.tessera.launcher.apps.render
import dev.tessera.launcher.notify.NotificationHub
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import android.os.SystemClock

class MediaButton(val label: String, val icon: ImageBitmap, val onClick: () -> Unit)

data class NowPlaying(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val buttons: List<MediaButton>,
    val controls: MediaController.TransportControls,
    val controller: MediaController,
    val length: Long,
) {
    fun position(): Long {
        val state = controller.playbackState ?: return 0
        val moved = if (state.state == PlaybackState.STATE_PLAYING) ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong() else 0
        return (state.position + moved).coerceAtLeast(0)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepository(private val context: Context, hub: NotificationHub) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)

    val nowPlaying: Flow<NowPlaying?> = hub.connected.flatMapLatest { if (it) sessions(hub) else flowOf(null) }.conflate()

    private fun sessions(hub: NotificationHub): Flow<NowPlaying?> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        var controllers = emptyList<MediaController>()
        lateinit var callback: MediaController.Callback

        fun publish() {
            val current = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: controllers.firstOrNull()
            trySend(current?.toNowPlaying())
        }

        fun attach(next: List<MediaController>) {
            controllers.forEach { it.unregisterCallback(callback) }
            controllers = next
            controllers.forEach { it.registerCallback(callback, handler) }
            publish()
        }

        callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
            override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
            override fun onSessionDestroyed() = publish()
        }
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { attach(it.orEmpty()) }
        try {
            manager.addOnActiveSessionsChangedListener(listener, hub.component, handler)
            attach(manager.getActiveSessions(hub.component))
        } catch (e: SecurityException) {
            trySend(null)
        }
        awaitClose {
            manager.removeOnActiveSessionsChangedListener(listener)
            controllers.forEach { it.unregisterCallback(callback) }
        }
    }

    private val icons = HashMap<Pair<String, Int>, ImageBitmap?>()

    private fun MediaController.buttons(): List<MediaButton> {
        val state = playbackState ?: return emptyList()
        val custom = state.customActions.mapNotNull { action ->
            icon(packageName, action.icon)?.let { icon -> MediaButton(action.name.toString(), icon) { transportControls.sendCustomAction(action, action.extras) } }
        }
        return listOfNotNull(heart(state)) + custom
    }

    private fun MediaController.heart(state: PlaybackState): MediaButton? {
        if (state.actions and PlaybackState.ACTION_SET_RATING == 0L || ratingType != Rating.RATING_HEART) return null
        val liked = metadata?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)?.hasHeart() == true
        val icon = icon(context.packageName, if (liked) R.drawable.ic_heart_filled else R.drawable.ic_heart) ?: return null
        return MediaButton(if (liked) "Remove like" else "Like", icon) { transportControls.setRating(Rating.newHeartRating(!liked)) }
    }

    private fun icon(owner: String, id: Int): ImageBitmap? = icons.getOrPut(owner to id) {
        val size = (context.resources.displayMetrics.density * 24).toInt()
        runCatching { Icon.createWithResource(owner, id).loadDrawable(context)?.render(size) }.getOrNull()
    }

    private fun MediaController.toNowPlaying(): NowPlaying? {
        val data = metadata ?: return null
        val title = data.getString(MediaMetadata.METADATA_KEY_TITLE) ?: data.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
        return NowPlaying(
            packageName = packageName,
            title = title,
            artist = data.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: data.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE).orEmpty(),
            art = data.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: data.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: data.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
            playing = playbackState?.state == PlaybackState.STATE_PLAYING,
            buttons = buttons(),
            controls = transportControls,
            controller = this,
            length = data.getLong(MediaMetadata.METADATA_KEY_DURATION),
        )
    }
}
