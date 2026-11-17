package mx.carrusel.sonoro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

/** Reproductor completo en vertical: portada, barra de avance, controles y paneles. */
@Composable
fun PlayerScreen(c: PlayerController, onClose: () -> Unit) {
    var panel by remember { mutableIntStateOf(0) }
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    val s = c.current

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Chip("‹ Biblioteca", onClick = onClose)
            Label("reproduciendo")
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when (panel) {
                1 -> QueuePanel(c)
                2 -> LyricsPanel(c, s)
                3 -> EqPanel()
                4 -> SleepPanel()
                else -> CoverArt(
                    s,
                    Modifier
                        .fillMaxWidth(0.74f)
                        .aspectRatio(1f),
                    8.dp,
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            Text(
                s?.title ?: "Nada en reproducción",
                style = thin(24.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                (s?.artist ?: "Elige una canción").uppercase(),
                style = mono(11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val total = if (c.duration > 0) c.duration.toFloat() else 1f
            val shown = if (seeking) seekValue else (c.position.toFloat() / total).coerceIn(0f, 1f)
            Slider(
                value = shown,
                onValueChange = {
                    seeking = true
                    seekValue = it
                },
                onValueChangeFinished = {
                    c.seek((seekValue * total).toLong())
                    seeking = false
                },
                colors = SliderDefaults.colors(
                    thumbColor = Palette.Accent,
                    activeTrackColor = Palette.Accent,
                    inactiveTrackColor = Palette.Line,
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(if (seeking) (seekValue * total).toLong() else c.position), style = mono(10.sp))
                Text(formatTime(c.duration), style = mono(10.sp))
            }

            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Chip("Azar", active = c.shuffle) { c.toggleShuffle() }
                RoundButton(Glyph.Prev, 48.dp) { c.previous() }
                RoundButton(if (c.playing) Glyph.Pause else Glyph.Play, 64.dp, accent = true) { c.toggle() }
                RoundButton(Glyph.Next, 48.dp) { c.next() }
                Chip(
                    when (c.repeat) {
                        Player.REPEAT_MODE_ONE -> "Rep 1"
                        Player.REPEAT_MODE_ALL -> "Rep"
                        else -> "Rep"
                    },
                    active = c.repeat != Player.REPEAT_MODE_OFF,
                ) { c.cycleRepeat() }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                val names = listOf("Cola", "Letra", "EQ", "Temporizador")
                names.forEachIndexed { i, name ->
                    Chip(name, active = panel == i + 1) { panel = if (panel == i + 1) 0 else i + 1 }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
