package mx.carrusel.sonoro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign

/** Pantalla horizontal: carrusel de portadas. Al deslizar cambia la canción. */
@Composable
fun CoverFlowScreen(c: PlayerController) {
    val items = if (c.queue.isNotEmpty()) c.queue else c.songs
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (items.isEmpty()) {
            EmptyLibrary(c)
        } else {
            CoverFlowBody(c, items)
        }
    }
}

@Composable
fun EmptyLibrary(c: PlayerController) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Label(if (c.scanning) "buscando música" else "sin canciones")
            Text(
                if (c.scanning) "Un momento…" else "No encontré música en el teléfono, o falta el permiso para leerla.",
                style = thin(16.sp, Palette.Text),
                textAlign = TextAlign.Center,
            )
            if (!c.scanning) {
                Chip("Buscar de nuevo") { c.reload() }
            }
        }
    }
}

@Composable
private fun CoverFlowBody(c: PlayerController, items: List<Song>) {
    val scope = rememberCoroutineScope()
    val last = items.lastIndex
    val startIndex = if (c.queue.isNotEmpty() && c.index in 0..last) c.index else 0
    val pos = remember { Animatable(startIndex.toFloat()) }
    var dragging by remember { mutableStateOf(false) }

    // Sigue a la canción actual cuando cambia con los botones, la notificación, etc.
    LaunchedEffect(c.index, c.queue.size) {
        if (c.queue.isNotEmpty() && c.index in 0..last && !dragging && abs(pos.value - c.index) > 0.01f) {
            pos.animateTo(c.index.toFloat(), tween(450))
        }
    }

    fun pick(i: Int) {
        if (c.queue.isEmpty()) {
            c.play(c.songs, i)
        } else if (i != c.index) {
            c.skipTo(i)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val coverDp = minOf(maxHeight * 0.40f, maxWidth * 0.28f)
        val coverPx = with(LocalDensity.current) { coverDp.toPx() }
        val stepPx = coverPx * 0.30f
        val top = maxHeight * 0.34f - coverDp / 2f

        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    state = rememberDraggableState { dx ->
                        scope.launch {
                            pos.snapTo((pos.value - dx / stepPx).coerceIn(0f, last.toFloat()))
                        }
                    },
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        dragging = true
                        pos.stop()
                    },
                    onDragStopped = { velocity ->
                        val target = (pos.value - velocity / (stepPx * 5f)).roundToInt().coerceIn(0, last)
                        pos.animateTo(target.toFloat(), spring(stiffness = Spring.StiffnessMediumLow))
                        dragging = false
                        pick(target)
                    },
                )
        ) {
            val p = pos.value.coerceIn(0f, last.toFloat())
            val from = (floor(p).toInt() - 4).coerceAtLeast(0)
            val to = (ceil(p).toInt() + 4).coerceAtMost(last)

            for (i in from..to) {
                val d = i - p
                val a = abs(d)
                val s = sign(d)
                val near = minOf(a, 1f)
                val shift = if (a <= 1f) d * 0.78f else s * (0.78f + (a - 1f) * 0.20f)
                val song = items[i]

                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = top)
                        .size(coverDp)
                        .zIndex(-a)
                        .graphicsLayer {
                            translationX = shift * coverPx
                            rotationY = -s * 62f * near
                            val sc = 1f - 0.12f * near
                            scaleX = sc
                            scaleY = sc
                            cameraDistance = 14f * density
                            alpha = 1f - (a - 3f).coerceIn(0f, 1f)
                        }
                        .clickable {
                            if (a < 0.5f) {
                                c.toggle()
                            } else {
                                scope.launch {
                                    pos.animateTo(i.toFloat(), tween(350))
                                    pick(i)
                                }
                            }
                        }
                ) {
                    CoverArt(song, Modifier.fillMaxSize(), 4.dp)

                    // Reflejo
                    Box(
                        Modifier
                            .offset(y = coverDp + 2.dp)
                            .size(coverDp)
                            .graphicsLayer { scaleY = -1f }
                    ) {
                        CoverArt(song, Modifier.fillMaxSize(), 4.dp)
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.35f to Palette.Bg,
                                        1f to Palette.Bg.copy(alpha = 0.55f),
                                    )
                                )
                        )
                    }
                }
            }

            // Encabezado
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Label("Carrusel Sonoro")
                Label("${p.roundToInt() + 1} / ${items.size}")
            }

            // Título, progreso y controles
            val shown = items[p.roundToInt().coerceIn(0, last)]
            val frac = if (c.duration > 0 && c.current?.id == shown.id) {
                (c.position.toFloat() / c.duration.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    shown.title,
                    style = thin(22.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    shown.artist.uppercase(),
                    style = mono(11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.5f)
                        .height(2.dp)
                        .background(Palette.Line)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(frac)
                            .height(2.dp)
                            .background(Palette.Accent)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundButton(Glyph.Prev, 44.dp) { c.previous() }
                    RoundButton(if (c.playing) Glyph.Pause else Glyph.Play, 56.dp, accent = true) { c.toggle() }
                    RoundButton(Glyph.Next, 44.dp) { c.next() }
                }
            }
        }
    }
}
