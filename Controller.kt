package mx.carrusel.sonoro

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/**
 * Une la pantalla con el servicio de reproducción. Todo lo que la interfaz
 * muestra (cola, canción actual, posición) se lee de aquí.
 */
class PlayerController(context: Context) {

    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var future: ListenableFuture<MediaController>? = null
    private var mc: MediaController? = null

    var songs by mutableStateOf<List<Song>>(emptyList())
    var folders by mutableStateOf<List<Pair<String, Int>>>(emptyList())
    var playlists by mutableStateOf<List<Playlist>>(emptyList())

    var queue by mutableStateOf<List<Song>>(emptyList())
    var index by mutableIntStateOf(-1)
    var playing by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var shuffle by mutableStateOf(false)
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var scanning by mutableStateOf(false)

    val current: Song? get() = queue.getOrNull(index)

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            playing = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncQueue()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncQueue()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            shuffle = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            repeat = repeatMode
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val c = mc ?: return
            duration = maxOf(0L, c.duration)
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val c = mc
            if (c != null) {
                position = c.currentPosition
                duration = maxOf(0L, c.duration)
            }
            handler.postDelayed(this, 250)
        }
    }

    fun connect() {
        playlists = Store.playlists(app)
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        future = f
        f.addListener({
            try {
                val c = f.get()
                mc = c
                c.addListener(listener)
                playing = c.isPlaying
                shuffle = c.shuffleModeEnabled
                repeat = c.repeatMode
                syncQueue()
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(app))
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    fun release() {
        handler.removeCallbacks(ticker)
        mc?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        mc = null
        future = null
    }

    private fun songFromItem(item: MediaItem): Song? {
        val id = item.mediaId.toLongOrNull() ?: return null
        val known = Library.byId(id)
        if (known != null) return known
        val uri = item.localConfiguration?.uri ?: return null
        val m = item.mediaMetadata
        return Song(
            id = id,
            title = m.title?.toString() ?: "Sin título",
            artist = m.artist?.toString() ?: "Artista desconocido",
            album = m.albumTitle?.toString() ?: "Álbum desconocido",
            durationMs = 0L,
            folder = "",
            uri = uri,
        )
    }

    private fun syncQueue() {
        val c = mc ?: return
        val list = ArrayList<Song>()
        for (i in 0 until c.mediaItemCount) {
            val s = songFromItem(c.getMediaItemAt(i))
            if (s != null) list.add(s)
        }
        queue = list
        index = if (c.mediaItemCount == 0) -1 else c.currentMediaItemIndex
    }

    // ---------------------------------------------------------------
    // Biblioteca
    // ---------------------------------------------------------------
        fun reload() {
        if (songs.isEmpty()) {
            val cached = Library.loadCache(app)
            if (cached.isNotEmpty()) {
                songs = cached
                folders = Library.folders
            }
        }
        if (songs.isEmpty()) scanning = true
        Thread {
            val list = Library.scan(app)
            val fl = Library.folders
            handler.post {
                songs = list
                folders = fl
                scanning = false
            }
        }.start()
    }

    fun setFolderIncluded(folder: String, included: Boolean) {
        val set = HashSet(Store.excluded(app))
        if (included) set.remove(folder) else set.add(folder)
        Store.setExcluded(app, set)
        reload()
    }

    fun isFolderIncluded(folder: String): Boolean = folder !in Store.excluded(app)

    fun editMeta(song: Song, title: String, artist: String, album: String) {
        Store.setMeta(app, song.id, title.trim().ifEmpty { song.title }, artist.trim().ifEmpty { song.artist }, album.trim().ifEmpty { song.album })
        reload()
    }

    fun restoreMeta(song: Song) {
        Store.clearMeta(app, song.id)
        reload()
    }

    // ---------------------------------------------------------------
    // Reproducción
    // ---------------------------------------------------------------
    fun play(list: List<Song>, start: Int) {
        val c = mc ?: return
        if (list.isEmpty()) return
        c.setMediaItems(list.map { it.toMediaItem() }, start.coerceIn(0, list.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun toggle() {
        val c = mc ?: return
        if (c.mediaItemCount == 0) {
            if (songs.isNotEmpty()) play(songs, 0)
        } else if (c.isPlaying) {
            c.pause()
        } else {
            c.play()
        }
    }

    fun next() {
        mc?.seekToNextMediaItem()
    }

    fun previous() {
        val c = mc ?: return
        if (c.currentPosition > 3000) c.seekTo(0L) else c.seekToPreviousMediaItem()
    }

    fun seek(ms: Long) {
        mc?.seekTo(ms)
    }

    fun skipTo(i: Int) {
        val c = mc ?: return
        if (i in 0 until c.mediaItemCount) {
            c.seekTo(i, 0L)
            c.play()
        }
    }

    fun toggleShuffle() {
        val c = mc ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeat() {
        val c = mc ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // ---------------------------------------------------------------
    // Cola
    // ---------------------------------------------------------------
    fun enqueue(song: Song) {
        val c = mc ?: return
        if (c.mediaItemCount == 0) {
            play(listOf(song), 0)
        } else {
            c.addMediaItem(song.toMediaItem())
        }
    }

    fun playNext(song: Song) {
        val c = mc ?: return
        if (c.mediaItemCount == 0) {
            play(listOf(song), 0)
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
        }
    }

    fun removeFromQueue(i: Int) {
        val c = mc ?: return
        if (i in 0 until c.mediaItemCount) c.removeMediaItem(i)
    }

    fun moveInQueue(from: Int, to: Int) {
        val c = mc ?: return
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) {
            c.moveMediaItem(from, to)
        }
    }

    fun clearQueue() {
        val c = mc ?: return
        c.stop()
        c.clearMediaItems()
    }

    // ---------------------------------------------------------------
    // Playlists
    // ---------------------------------------------------------------
    private fun savePlaylists(list: List<Playlist>) {
        Store.savePlaylists(app, list)
        playlists = list
    }

    fun createPlaylist(name: String, firstSong: Song? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val ids = if (firstSong != null) listOf(firstSong.id) else emptyList()
        savePlaylists(playlists + Playlist(clean, ids))
    }

    fun addToPlaylist(playlistIndex: Int, song: Song) {
        val list = playlists.toMutableList()
        val p = list.getOrNull(playlistIndex) ?: return
        if (song.id in p.ids) return
        list[playlistIndex] = p.copy(ids = p.ids + song.id)
        savePlaylists(list)
    }

    fun removeFromPlaylist(playlistIndex: Int, songId: Long) {
        val list = playlists.toMutableList()
        val p = list.getOrNull(playlistIndex) ?: return
        list[playlistIndex] = p.copy(ids = p.ids.filter { it != songId })
        savePlaylists(list)
    }

    fun deletePlaylist(playlistIndex: Int) {
        val list = playlists.toMutableList()
        if (playlistIndex in list.indices) {
            list.removeAt(playlistIndex)
            savePlaylists(list)
        }
    }

    fun songsOf(p: Playlist): List<Song> = p.ids.mapNotNull { Library.byId(it) }
}
