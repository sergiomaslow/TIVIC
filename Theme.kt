package mx.carrusel.sonoro

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect

object AppPrefs {
    var dark by mutableStateOf(true) // Por defecto oscuro como en tu imagen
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
    // Modo Oscuro (Basado en tu nueva imagen)
    val BgDark = Color(0xFF121212) // Fondo oscuro casi negro
    val SurfaceDark = Color(0xFF1E1E1E) // Superficie un poco más clara
    val LineDark = Color(0xFF333333) // Líneas sutiles
    val TextDark = Color(0xFFFFFFFF)
    val MutedDark = Color(0xFFA0A0A0)
    val AccentDark = Color(0xFF4FC3F7) // Azul eléctrico (Cyan claro)

    // Modo Claro (Basado en tu primera imagen)
    val BgLight = Color(0xFFF7F9FC) // Blanco azulado muy suave
    val SurfaceLight = Color(0xFFFFFFFF)
    val LineLight = Color(0xFFE0E0E0)
    val TextLight = Color(0xFF1E1E1E)
    val MutedLight = Color(0xFF757575)
    val AccentLight = Color(0xFF0288D1) // Azul un poco más oscuro para contraste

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

// Letra redonda y limpia (parecida a la de la imagen)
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
