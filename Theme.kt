package mx.carrusel.sonoro

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppPrefs {
    var dark by mutableStateOf(true)
    var lang by mutableStateOf("es")

    fun load(ctx: Context) {
        val p = ctx.applicationContext.getSharedPreferences("carrusel", 0)
        dark = p.getBoolean("dark_theme", true)
        lang = p.getString("app_lang", "es") ?: "es"
    }
    fun setDark(ctx: Context, v: Boolean) {
        dark = v
        ctx.applicationContext.getSharedPreferences("carrusel", 0).edit().putBoolean("dark_theme", v).apply()
    }
    fun setLang(ctx: Context, v: String) {
        lang = v
        ctx.applicationContext.getSharedPreferences("carrusel", 0).edit().putString("app_lang", v).apply()
    }
    fun tr(es: String, en: String) = if (lang == "en") en else es
}

object Palette {
    // Modo Oscuro
    val BgDark = Color(0xFF121212)
    val SurfaceDark = Color(0xFF1E1E1E)
    val LineDark = Color(0xFF333333)
    val TextDark = Color(0xFFFFFFFF)
    val MutedDark = Color(0xFFA0A0A0)
    val AccentDark = Color(0xFF4FC3F7)

    // Modo Claro
    val BgLight = Color(0xFFF7F9FC)
    val SurfaceLight = Color(0xFFFFFFFF)
    val LineLight = Color(0xFFE0E0E0)
    val TextLight = Color(0xFF1E1E1E)
    val MutedLight = Color(0xFF757575)
    val AccentLight = Color(0xFF0288D1)

    val Bg get() = if (AppPrefs.dark) BgDark else BgLight
    val Surface get() = if (AppPrefs.dark) SurfaceDark else SurfaceLight
    val Line get() = if (AppPrefs.dark) LineDark else LineLight
    val Text get() = if (AppPrefs.dark) TextDark else TextLight
    val Muted get() = if (AppPrefs.dark) MutedDark else MutedLight
    val Accent get() = if (AppPrefs.dark) AccentDark else AccentLight
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AppPrefs.load(ctx) }
    val cs = if (AppPrefs.dark) {
        darkColorScheme(
            primary = Palette.Accent, onPrimary = Color.Black, background = Palette.Bg,
            onBackground = Palette.Text, surface = Palette.Surface, onSurface = Palette.Text,
            surfaceVariant = Palette.Surface, onSurfaceVariant = Palette.Muted, outline = Palette.Line
        )
    } else {
        lightColorScheme(
            primary = Palette.Accent, onPrimary = Color.White, background = Palette.Bg,
            onBackground = Palette.Text, surface = Palette.Surface, onSurface = Palette.Text,
            surfaceVariant = Palette.Surface, onSurfaceVariant = Palette.Muted, outline = Palette.Line
        )
    }
    MaterialTheme(colorScheme = cs, content = content)
}

fun thin(size: TextUnit, color: Color = Palette.Text) = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = size,
    color = color,
    letterSpacing = 0.sp,
)

fun mono(size: TextUnit = 10.sp, color: Color = Palette.Muted) = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = size,
    color = color,
    letterSpacing = 1.sp,
    fontWeight = FontWeight.Medium
)

fun formatTime(ms: Long): String {
    val total = if (ms < 0) 0L else ms / 1000
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}

@Composable
fun Label(text: String, color: Color = Palette.Muted, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = mono(10.sp, color), modifier = modifier)
}

@Composable
fun Chip(text: String, active: Boolean = false, onClick: () -> Unit) {
    val color = if (active) Palette.Accent else Palette.Muted
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, if (active) Palette.Accent else Palette.Line, RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            style = mono(10.sp, color),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun CoverArt(song: Song?, modifier: Modifier = Modifier, corner: Dp = 6.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(initialValue = null, song?.id) {
        value = null
        if (song != null) {
            value = withContext(Dispatchers.IO) { Art.load(ctx, song)?.asImageBitmap() }
        }
    }
    val shape = RoundedCornerShape(corner)
    val image = bmp
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape),
        )
    } else {
        val h = hueFor(song)
        Box(
            modifier = modifier
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(Color.hsv(h, 0.55f, 0.50f), Color.hsv((h + 50f) % 360f, 0.70f, 0.16f))
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            val letter = song?.title?.trim()?.take(1)?.uppercase() ?: ""
            Text(letter, style = thin(40.sp, Color(0xCCFFFFFF)))
        }
    }
}

private fun hueFor(song: Song?): Float {
    if (song == null) return 200f
    return ((song.album.hashCode() and 0x7fffffff) % 360).toFloat()
}

// --- FUNCIONES DE ICONOS Y BOTONES ---

enum class Glyph { Play, Pause, Next, Prev }

@Composable
fun GlyphIcon(glyph: Glyph, size: Dp, color: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        when (glyph) {
            Glyph.Play -> {
                val p = Path()
                p.moveTo(w * 0.30f, h * 0.18f)
                p.lineTo(w * 0.82f, h * 0.50f)
                p.lineTo(w * 0.30f, h * 0.82f)
                p.close()
                drawPath(p, color)
            }
            Glyph.Pause -> {
                drawRect(color, Offset(w * 0.26f, h * 0.18f), androidx.compose.ui.geometry.Size(w * 0.17f, h * 0.64f))
                drawRect(color, Offset(w * 0.57f, h * 0.18f), androidx.compose.ui.geometry.Size(w * 0.17f, h * 0.64f))
            }
            Glyph.Next -> {
                val p = Path()
                p.moveTo(w * 0.20f, h * 0.22f)
                p.lineTo(w * 0.66f, h * 0.50f)
                p.lineTo(w * 0.20f, h * 0.78f)
                p.close()
                drawPath(p, color)
                drawRect(color, Offset(w * 0.72f, h * 0.22f), androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.56f))
            }
            Glyph.Prev -> {
                val p = Path()
                p.moveTo(w * 0.80f, h * 0.22f)
                p.lineTo(w * 0.34f, h * 0.50f)
                p.lineTo(w * 0.80f, h * 0.78f)
                p.close()
                drawPath(p, color)
                drawRect(color, Offset(w * 0.19f, h * 0.22f), androidx.compose.ui.geometry.Size(w * 0.09f, h * 0.56f))
            }
        }
    }
}

@Composable
fun RoundButton(glyph: Glyph, size: Dp, accent: Boolean = false, onClick: () -> Unit) {
    val tint = if (accent) Palette.Accent else Palette.Text
    Box(
        modifier = Modifier.size(size).clip(CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, size * 0.4f, tint)
    }
}
