package mx.carrusel.sonoro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import java.io.File

/** Carga de portadas. Primero la miniatura del sistema y luego la imagen incrustada en el archivo. */
object Art {
    private val cache = LruCache<Long, Bitmap>(48)
    private val missing = HashSet<Long>()

    fun load(ctx: Context, song: Song): Bitmap? {
        synchronized(this) {
            val hit = cache.get(song.id)
            if (hit != null) return hit
            if (song.id in missing) return null
        }
        val app = ctx.applicationContext
        var bmp: Bitmap? = null

        if (Build.VERSION.SDK_INT >= 29) {
            try {
                bmp = app.contentResolver.loadThumbnail(song.uri, Size(600, 600), null)
            } catch (_: Exception) {
            }
        }
        if (bmp == null) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(app, song.uri)
                val data = r.embeddedPicture
                if (data != null) bmp = decode(data)
            } catch (_: Exception) {
            } finally {
                try {
                    r.release()
                } catch (_: Exception) {
                }
            }
        }

        synchronized(this) {
            if (bmp != null) cache.put(song.id, bmp) else missing.add(song.id)
        }
        return bmp
    }

    private fun decode(data: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options()
        bounds.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        val side = minOf(bounds.outWidth, bounds.outHeight)
        while (side / (sample * 2) >= 600) sample *= 2
        val opts = BitmapFactory.Options()
        opts.inSampleSize = sample
        return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
    }
}

data class LyricLine(val timeMs: Long, val text: String)

/** Letras locales: se guardan en la app, importadas de un archivo .lrc o .txt, o pegadas. */
object Lyrics {
    private fun file(ctx: Context, id: Long): File {
        val dir = File(ctx.applicationContext.filesDir, "lyrics")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$id.txt")
    }

    fun load(ctx: Context, id: Long): String? {
        val f = file(ctx, id)
        return if (f.exists()) f.readText() else null
    }

    fun save(ctx: Context, id: Long, text: String) {
        val f = file(ctx, id)
        if (text.isBlank()) f.delete() else f.writeText(text)
    }

    fun importFrom(ctx: Context, id: Long, uri: Uri): Boolean {
        return try {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (text == null) {
                false
            } else {
                save(ctx, id, text)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private val tag = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]""")

    /** Devuelve las líneas con tiempo ([mm:ss.xx]). Si el texto no trae tiempos, la lista queda vacía. */
    fun parse(text: String): List<LyricLine> {
        val out = ArrayList<LyricLine>()
        for (line in text.lines()) {
            val marks = tag.findAll(line).toList()
            if (marks.isEmpty()) continue
            val content = line.substring(marks.last().range.last + 1).trim()
            for (m in marks) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val fracText = m.groupValues[3]
                val frac = if (fracText.isEmpty()) 0L else fracText.padEnd(3, '0').take(3).toLong()
                out.add(LyricLine(min * 60000 + sec * 1000 + frac, content))
            }
        }
        out.sortBy { it.timeMs }
        return out
    }
}
