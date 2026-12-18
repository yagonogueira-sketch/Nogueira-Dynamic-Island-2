package com.seupacote.dynamicisland.service

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.MediaInfo
import com.seupacote.dynamicisland.data.MediaState
import com.seupacote.dynamicisland.data.NotifKind

/**
 * Descobre a música tocando agora (Spotify, YouTube, YouTube Music...) pelas sessões de mídia.
 * Funciona porque o app tem "Acesso às notificações".
 */
object MediaWatcher {
    private val MUSIC_APPS = setOf(
        "com.spotify.music",
        "com.google.android.youtube",
        "com.google.android.apps.youtube.music",
    )

    /** Apps de vídeo: a ilha diminui e os olhos ficam "assistindo". */
    private val VIDEO_APPS = setOf(
        "com.google.android.youtube", "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient",
        "com.disney.disneyplus", "com.wbd.stream", "com.hbo.hbonow", "com.globo.globotv",
        "com.google.android.videos", "com.plexapp.android", "org.videolan.vlc", "com.mxtech.videoplayer.ad",
        "tv.twitch.android.app", "com.crunchyroll.crunchyroid", "com.apple.atve.androidtv.appletv",
    )

    private val handler = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null
    private var listenerComponent: ComponentName? = null
    private var appContext: Context? = null
    private var current: MediaController? = null
    private var artKey: String? = null
    private var artCache: ImageBitmap? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() {
            detach()
            refresh()
        }
    }

    fun start(service: NotificationListenerService) {
        appContext = service.applicationContext
        val manager = service.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        msm = manager
        val cn = ComponentName(service, IslandNotificationListener::class.java)
        listenerComponent = cn
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, cn, handler)
            pick(manager.getActiveSessions(cn))
        }
    }

    fun stop() {
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        detach()
        MediaState.update(null)
    }

    /** Relê as sessões (ex.: quando o usuário liga/desliga a música na ilha). */
    fun refresh() {
        val m = msm ?: return
        val cn = listenerComponent ?: return
        runCatching { pick(m.getActiveSessions(cn)) }
    }

    private fun detach() {
        runCatching { current?.unregisterCallback(callback) }
        current = null
        MediaState.controller = null
    }

    private fun pick(list: List<MediaController>?) {
        val s = Graph.settings.state.value
        if (!s.musicEnabled) {
            detach()
            MediaState.update(null)
            return
        }
        val allowed = list.orEmpty().filter {
            s.musicAnyPlayer || it.packageName in MUSIC_APPS || (s.watchVideos && it.packageName in VIDEO_APPS)
        }
        val best = allowed.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: allowed.firstOrNull()
        if (best?.sessionToken != current?.sessionToken) {
            detach()
            current = best
            best?.registerCallback(callback, handler)
            MediaState.controller = best
        }
        publish()
    }

    private fun publish() {
        val c = current
        if (c == null) {
            MediaState.update(null)
            return
        }
        val md = c.metadata
        val st = c.playbackState
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) {
            MediaState.update(null)
            return
        }
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val key = "${c.packageName}|$title|$artist"
        if (key != artKey) {
            artKey = key
            val bmp: Bitmap? = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            artCache = bmp?.let { runCatching { Bitmap.createScaledBitmap(it, 128, 128, true).asImageBitmap() }.getOrNull() }
        }
        val pm = appContext?.packageManager
        val appName = runCatching {
            pm?.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0))?.toString()
        }.getOrNull() ?: c.packageName
        val playing = st?.state == PlaybackState.STATE_PLAYING
        val info = MediaInfo(
            packageName = c.packageName,
            appName = appName,
            title = title,
            artist = artist,
            art = artCache,
            playing = playing,
            durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            positionMs = st?.position ?: 0L,
            positionAt = System.currentTimeMillis(),
            speed = st?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            isVideo = c.packageName in VIDEO_APPS,
        )
        val prev = MediaState.info.value
        MediaState.update(info)

        if (!playing) IslandStateManager.removeByKey("music")

        // Música nova começou: mostra "Tocando agora" na ilha
        if (playing && !info.isVideo && (prev == null || !prev.playing || prev.title != title)) {
            IslandStateManager.onNewNotification(
                IslandNotification(
                    key = "music",
                    packageName = c.packageName,
                    appName = appName,
                    title = title,
                    text = artist,
                    postedAt = System.currentTimeMillis(),
                    appIcon = artCache,
                    kind = NotifKind.MUSIC,
                    contentIntent = c.sessionActivity,
                )
            )
        }
    }
}
