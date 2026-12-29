package com.monitorbox.lite.data.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.monitorbox.lite.data.model.MediaInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reads active music/video sessions playing directly on this Android device
 * (Spotify, YouTube Music, Zing MP3, Chrome, etc.) via MediaSessionManager.
 *
 * Fixes PhoneBox's common issues:
 * 1. Exposes real-time permission state so UI can offer a 1-tap Settings shortcut.
 * 2. Actively reads already-playing sessions on attach/resume (not only future callbacks).
 * 3. Automatically picks the currently PLAYING controller first and safely scales artwork.
 */
object PhoneMediaMonitor {
    private val _hasPermission = MutableStateFlow(false)
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val _phoneMedia = MutableStateFlow(MediaInfo(source = "phone"))
    val phoneMedia: StateFlow<MediaInfo> = _phoneMedia.asStateFlow()

    private var sessionManager: MediaSessionManager? = null
    private var activeControllers: List<MediaController> = emptyList()
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var appContext: Context? = null

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(context, MediaNotificationListener::class.java).flattenToString()
        val shortExpected = ComponentName(context, MediaNotificationListener::class.java).flattenToShortString()
        return enabled.split(':').any { it.equals(expected, true) || it.equals(shortExpected, true) }
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun refreshPermissionState(context: Context): Boolean {
        val ok = isNotificationAccessEnabled(context)
        _hasPermission.value = ok
        return ok
    }

    fun attach(context: Context) {
        appContext = context.applicationContext
        val ok = refreshPermissionState(context)
        if (!ok) {
            clearControllers()
            _phoneMedia.value = MediaInfo(source = "phone")
            return
        }

        val component = ComponentName(context, MediaNotificationListener::class.java)
        runCatching { NotificationListenerService.requestRebind(component) }

        val mgr = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        sessionManager = mgr

        sessionsListener?.let { runCatching { mgr.removeOnActiveSessionsChangedListener(it) } }
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
            updateControllers(list.orEmpty())
        }
        sessionsListener = listener

        runCatching {
            mgr.addOnActiveSessionsChangedListener(listener, component)
            val current = mgr.getActiveSessions(component)
            updateControllers(current)
        }
    }

    fun playPause() {
        val c = pickPrimaryController() ?: return
        val playing = isPlayingState(c.playbackState)
        if (playing) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() {
        pickPrimaryController()?.transportControls?.skipToNext()
    }

    fun previous() {
        pickPrimaryController()?.transportControls?.skipToPrevious()
    }

    fun seekBy(deltaMs: Long) {
        val c = pickPrimaryController() ?: return
        val curPos = c.playbackState?.position ?: 0L
        val nextPos = (curPos + deltaMs).coerceAtLeast(0L)
        c.transportControls.seekTo(nextPos)
    }

    fun adjustVolume(raise: Boolean) {
        val ctx = appContext ?: return
        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val dir = if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
    }

    private fun clearControllers() {
        callbacks.forEach { (controller, cb) ->
            runCatching { controller.unregisterCallback(cb) }
        }
        callbacks.clear()
        activeControllers = emptyList()
    }

    private fun updateControllers(controllers: List<MediaController>) {
        clearControllers()
        activeControllers = controllers
        controllers.forEach { controller ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = emitBestSnapshot()
                override fun onMetadataChanged(metadata: MediaMetadata?) = emitBestSnapshot()
            }
            callbacks[controller] = cb
            runCatching { controller.registerCallback(cb) }
        }
        emitBestSnapshot()
    }

    private fun pickPrimaryController(): MediaController? {
        if (activeControllers.isEmpty()) return null
        return activeControllers.firstOrNull { isPlayingState(it.playbackState) }
            ?: activeControllers.firstOrNull { !extractTitle(it.metadata).isNullOrBlank() }
            ?: activeControllers.firstOrNull()
    }

    private fun emitBestSnapshot() {
        val c = pickPrimaryController()
        if (c == null) {
            _phoneMedia.value = MediaInfo(source = "phone")
            return
        }
        val meta = c.metadata
        val title = extractTitle(meta).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: loadArtFromUri(
                meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
                    ?: meta?.getString(MediaMetadata.METADATA_KEY_ART_URI)
                    ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            )
        val art = rawArt?.let { scaleBitmap(it, 192) }

        val posMs = (c.playbackState?.position ?: 0L).coerceAtLeast(0L)
        val durMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)

        _phoneMedia.value = MediaInfo(
            title = title,
            artist = artist,
            appName = resolveAppLabel(c.packageName),
            isPlaying = isPlayingState(c.playbackState),
            source = "phone",
            artwork = art,
            positionSec = posMs / 1000L,
            durationSec = durMs / 1000L
        )
    }

    private fun loadArtFromUri(uriStr: String?): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        val ctx = appContext ?: return null
        return runCatching {
            val uri = Uri.parse(uriStr)
            if (uri.scheme == "content" || uri.scheme == "file" || uri.scheme == "android.resource") {
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            } else null
        }.getOrNull()
    }

    private fun extractTitle(meta: MediaMetadata?): String? =
        meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)

    private fun isPlayingState(state: PlaybackState?): Boolean {
        val code = state?.state ?: return false
        return code == PlaybackState.STATE_PLAYING || code == PlaybackState.STATE_BUFFERING
    }

    private fun resolveAppLabel(pkg: String): String {
        val ctx = appContext ?: return pkg
        return runCatching {
            val pm = ctx.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }

    private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(src, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }
}
