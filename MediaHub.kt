package com.shashwat.island.services

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import com.shashwat.island.core.EventKind
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.core.IslandBus
import com.shashwat.island.core.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaInfo(
    val pkg: String, val title: String, val artist: String, val art: Bitmap?,
    val playing: Boolean, val positionMs: Long, val durationMs: Long
)

/**
 * Reads whatever media session is active (Spotify, YouTube Music, any app that publishes a
 * MediaSession). Requires notification-listener access, which is how Android authorises
 * MediaSessionManager.getActiveSessions for third-party apps.
 */
object MediaHub {
    private val _info = MutableStateFlow<MediaInfo?>(null)
    val info: StateFlow<MediaInfo?> = _info.asStateFlow()
    private var controller: MediaController? = null
    private var msm: MediaSessionManager? = null
    private var listenerComponent: ComponentName? = null

    private val cb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onSessionDestroyed() = pickController()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { pickController() }

    fun start(c: Context, listener: ComponentName) {
        listenerComponent = listener
        msm = c.getSystemService(MediaSessionManager::class.java)
        runCatching { msm?.addOnActiveSessionsChangedListener(sessionsListener, listener) }
        pickController()
    }

    fun stop() {
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        controller?.unregisterCallback(cb); controller = null
        _info.value = null; IslandBus.remove("media")
    }

    private fun pickController() {
        val l = listenerComponent ?: return
        val list = runCatching { msm?.getActiveSessions(l) }.getOrNull().orEmpty()
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(cb)
            controller = best
            best?.registerCallback(cb)
        }
        refresh()
    }

    private fun refresh() {
        val c = controller
        val md = c?.metadata
        if (c == null || md == null) { _info.value = null; IslandBus.remove("media"); return }
        val st = c.playbackState
        val playing = st?.state == PlaybackState.STATE_PLAYING
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: return
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        val art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val dur = md.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val info = MediaInfo(c.packageName, title, artist, art, playing, currentPosition(), dur)
        _info.value = info
        if (st?.state == PlaybackState.STATE_STOPPED || st?.state == PlaybackState.STATE_NONE) {
            IslandBus.remove("media"); return
        }
        IslandBus.post(
            IslandActivity("media", EventKind.MEDIA, title, artist, persistent = true,
                priority = if (playing) Priority.NORMAL else Priority.LOW, on = playing, icon = art,
                extra = mapOf("pkg" to c.packageName))
        )
    }

    fun currentPosition(): Long {
        val st = controller?.playbackState ?: return 0
        if (st.state != PlaybackState.STATE_PLAYING) return st.position
        val delta = SystemClock.elapsedRealtime() - st.lastPositionUpdateTime
        return st.position + (delta * st.playbackSpeed).toLong()
    }

    fun playPause() {
        val t = controller?.transportControls ?: return
        if (controller?.playbackState?.state == PlaybackState.STATE_PLAYING) t.pause() else t.play()
    }
    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
    fun seekTo(ms: Long) { controller?.transportControls?.seekTo(ms) }
}
