package mx.carrusel.sonoro

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.media.audiofx.Equalizer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.io.ByteArrayOutputStream

fun Song.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build()
        )
        .build()

class EqInfo(
    val minLevel: Int,
    val maxLevel: Int,
    val freqsHz: List<Int>,
    val presets: List<String>,
)

/**
 * Servicio de reproducción: mantiene la música sonando con la pantalla apagada,
 * muestra los controles en la notificación y la pantalla de bloqueo, y deja
 * navegar la biblioteca desde Android Auto.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private var session: MediaLibraryService.MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private var equalizer: Equalizer? = null
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var sleepEnd = 0L
    private val sleepRunnable = Runnable {
        sleepEnd = 0L
        player.pause()
    }

    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            setUpEqualizer(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            loadArtFor(mediaItem)
            pushWidget()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            pushWidget()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            pushWidget()
        }
    }

    private val callback = object : MediaLibraryService.MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            return Futures.immediateFuture(LibraryResult.ofItem(folderItem(ROOT, "Carrusel Sonoro"), params))
        }

        override fun onGetChildren(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            ensureLibrary()
            val items: List<MediaItem> = when {
                parentId == ROOT -> listOf(folderItem(ALL, "Canciones"), folderItem(LISTS, "Playlists"))
                parentId == ALL -> Library.songs.map { it.toMediaItem() }
                parentId == LISTS -> Store.playlists(this@PlaybackService)
                    .mapIndexed { i, p -> folderItem("pl:$i", p.name) }
                parentId.startsWith("pl:") -> {
                    val index = parentId.substring(3).toIntOrNull() ?: -1
                    val list = Store.playlists(this@PlaybackService).getOrNull(index)
                    list?.ids?.mapNotNull { Library.byId(it)?.toMediaItem() } ?: emptyList()
                }
                else -> emptyList()
            }
            val from = (page.toLong() * pageSize).coerceAtMost(items.size.toLong()).toInt()
            val slice = items.drop(from).take(pageSize)
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(slice), params))
        }

        override fun onGetItem(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            ensureLibrary()
            val song = mediaId.toLongOrNull()?.let { Library.byId(it) }
            return if (song != null) {
                Futures.immediateFuture(LibraryResult.ofItem(song.toMediaItem(), null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            ensureLibrary()
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    item.mediaId.toLongOrNull()?.let { Library.byId(it)?.toMediaItem() } ?: item
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(listener)

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibraryService.MediaLibrarySession.Builder(this, player, callback)
            .setSessionActivity(openApp)
            .build()

        val provider = DefaultMediaNotificationProvider.Builder(this).build()
        provider.setSmallIcon(R.drawable.ic_notif)
        setMediaNotificationProvider(provider)

        setUpEqualizer(player.audioSessionId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibraryService.MediaLibrarySession? =
        session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacksAndMessages(null)
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------
    // Biblioteca y carátulas
    // ---------------------------------------------------------------
    private fun ensureLibrary() {
        if (Library.songs.isEmpty()) Library.scan(this)
    }

    private fun folderItem(id: String, title: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build()
            )
            .build()

    /** Agrega la portada a la canción actual para la notificación y la pantalla de bloqueo. */
    private fun loadArtFor(item: MediaItem?) {
        if (item == null || item.mediaMetadata.artworkData != null) return
        val id = item.mediaId.toLongOrNull() ?: return
        val song = Library.byId(id) ?: return
        val app = applicationContext
        Thread {
            val bmp = Art.load(app, song)
            if (bmp != null) {
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                val bytes = out.toByteArray()
                handler.post {
                    val cur = player.currentMediaItem
                    if (cur != null && cur.mediaId == item.mediaId && cur.mediaMetadata.artworkData == null) {
                        val meta = cur.mediaMetadata.buildUpon()
                            .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                            .build()
                        player.replaceMediaItem(
                            player.currentMediaItemIndex,
                            cur.buildUpon().setMediaMetadata(meta).build(),
                        )
                    }
                }
            }
        }.start()
    }

    private fun pushWidget() {
        val item = player.currentMediaItem
        val title = item?.mediaMetadata?.title?.toString() ?: "Carrusel Sonoro"
        val artist = item?.mediaMetadata?.artist?.toString() ?: "Toca para abrir"
        PlayerWidget.refresh(applicationContext, title, artist, player.isPlaying)
    }

    // ---------------------------------------------------------------
    // Ecualizador
    // ---------------------------------------------------------------
    private fun setUpEqualizer(sessionId: Int) {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        try {
            val eq = Equalizer(0, sessionId)
            val bands = eq.numberOfBands.toInt()
            val saved = Store.eqLevels(this)
            if (saved.size == bands) {
                for (b in 0 until bands) eq.setBandLevel(b.toShort(), saved[b].toShort())
            }
            eq.enabled = Store.eqEnabled(this)
            equalizer = eq
        } catch (_: Exception) {
            equalizer = null
        }
    }

    fun eqInfo(): EqInfo? {
        val eq = equalizer ?: return null
        return try {
            val range = eq.bandLevelRange
            val bands = eq.numberOfBands.toInt()
            val freqs = List(bands) { eq.getCenterFreq(it.toShort()) / 1000 }
            val presets = List(eq.numberOfPresets.toInt()) { eq.getPresetName(it.toShort()) }
            EqInfo(range[0].toInt(), range[1].toInt(), freqs, presets)
        } catch (_: Exception) {
            null
        }
    }

    fun eqEnabled(): Boolean = equalizer?.enabled ?: false

    fun eqSetEnabled(on: Boolean) {
        equalizer?.enabled = on
        persistEq()
    }

    fun eqLevels(): List<Int> {
        val eq = equalizer ?: return emptyList()
        return try {
            List(eq.numberOfBands.toInt()) { eq.getBandLevel(it.toShort()).toInt() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun eqSetBand(band: Int, level: Int) {
        try {
            equalizer?.setBandLevel(band.toShort(), level.toShort())
        } catch (_: Exception) {
        }
        persistEq()
    }

    fun eqUsePreset(index: Int) {
        try {
            equalizer?.usePreset(index.toShort())
        } catch (_: Exception) {
        }
        persistEq()
    }

    private fun persistEq() {
        Store.saveEq(this, eqEnabled(), eqLevels())
    }

    // ---------------------------------------------------------------
    // Temporizador de apagado
    // ---------------------------------------------------------------
    fun setSleepMinutes(minutes: Int) {
        handler.removeCallbacks(sleepRunnable)
        if (minutes <= 0) {
            sleepEnd = 0L
        } else {
            sleepEnd = SystemClock.elapsedRealtime() + minutes * 60_000L
            handler.postDelayed(sleepRunnable, minutes * 60_000L)
        }
    }

    fun sleepRemainingMs(): Long {
        val end = sleepEnd
        return if (end == 0L) 0L else maxOf(0L, end - SystemClock.elapsedRealtime())
    }

    companion object {
        const val ROOT = "root"
        const val ALL = "all"
        const val LISTS = "lists"

        @Volatile
        var instance: PlaybackService? = null
    }
}
