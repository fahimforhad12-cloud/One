package app.sawari.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService

/** Android only shows other apps' music to a notification listener. This one reads no notifications. */
class MediaAccess : NotificationListenerService() {
    override fun onListenerConnected() = MediaHub.start(applicationContext)
}

/** Whatever is playing, in any music app. */
object MediaHub {
    private var controller: MediaController? = null
    private var manager: MediaSessionManager? = null
    var listener: (() -> Unit)? = null

    val title get() = text(MediaMetadata.METADATA_KEY_TITLE) ?: text(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
    val artist get() = text(MediaMetadata.METADATA_KEY_ARTIST) ?: text(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
    val art: Bitmap?
        get() = controller?.metadata?.let {
            it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
        }
    val playing get() = controller?.playbackState?.state in setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING)
    val app get() = controller?.packageName
    val active get() = controller != null

    private fun text(key: String) = controller?.metadata?.getString(key)?.takeIf { it.isNotBlank() }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(s: PlaybackState?) { listener?.invoke() }
        override fun onMetadataChanged(m: MediaMetadata?) { listener?.invoke() }
        override fun onSessionDestroyed() = follow(null)
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { pick(it.orEmpty()) }

    fun allowed(c: Context) = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners")
        .orEmpty().split(':').any { ComponentName.unflattenFromString(it)?.packageName == c.packageName }

    fun start(c: Context) {
        if (!allowed(c)) {
            follow(null)
            return
        }
        try {
            val name = ComponentName(c, MediaAccess::class.java)
            val m = manager ?: c.getSystemService(MediaSessionManager::class.java).also {
                it.addOnActiveSessionsChangedListener(sessions, name)
                manager = it
            }
            pick(m.getActiveSessions(name))
        } catch (e: SecurityException) { // allowed in settings but not connected yet; onListenerConnected retries
        }
    }

    private fun pick(all: List<MediaController>) =
        follow(all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: all.firstOrNull())

    private fun follow(c: MediaController?) {
        controller?.unregisterCallback(callback)
        controller = c
        c?.registerCallback(callback)
        listener?.invoke()
    }

    fun toggle() = controller?.transportControls?.run { if (playing) pause() else play() }
    fun next() = controller?.transportControls?.skipToNext()
    fun previous() = controller?.transportControls?.skipToPrevious()
}
