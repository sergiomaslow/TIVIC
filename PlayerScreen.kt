package mx.carrusel.sonoro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

@Composable
fun PlayerScreen(c: PlayerController, onClose: () -> Unit) {
    var panel by remember { mutableIntStateOf(0) }
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    val s = c.current
    var dragAmount by remember { mutableFloatStateOf(0f) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(AppPrefs.tr("‹ BIBLIOTECA", "‹ LIBRARY"), style = thin(12.sp, Palette.Muted), modifier = Modifier.clickable { onClose() })
            Text(AppPrefs.tr("REPRODUCIENDO", "NOW PLAYING"), style = mono(10.sp, Palette.Text))
        }

        // Carátula Central con Swipe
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
                else -> {
                    Box(
                        Modifier
                            .fillMaxWidth(0.85f) // Un poco más grande
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        if (dragAmount > 150f) c.previous()
                                        else if (dragAmount < -150f) c.next()
                                        dragAmount = 0f
                                    },
                                    onHorizontalDrag = { change, drag ->
                                        change.consume()
                                        dragAmount += drag
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CoverArt(s, Modifier.fillMaxSize(), 0.dp)
                    }
                }
            }
        }

        // Controles Inferiores
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            
            // Título y Artista
            Text(
                s?.title ?: "Nada en reproducción",
                style = thin(22.sp, Palette.Text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                (s?.artist ?: "Artista desconocido"),
                style = thin(12.sp, Palette.Muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(16.dp))

            // Barra de Progreso
            val total = if (c.duration > 0) c.duration.toFloat() else 1f
            val shown = if (seeking) seekValue else (c.position.toFloat() / total).coerceIn(0f, 1f)
            
            Slider(
                value = shown,
                onValueChange = { seeking = true; seekValue = it },
                onValueChangeFinished = { c.seek((seekValue * total).toLong()); seeking = false },
                colors = SliderDefaults.colors(
                    thumbColor = Palette.Accent,
                    activeTrackColor = Palette.Accent,
                    inactiveTrackColor = Palette.Line,
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(if (seeking) (seekValue * total).toLong() else c.position), style = mono(10.sp, Palette.Muted))
                Text(formatTime(c.duration), style = mono(10.sp, Palette.Muted))
            }

            Spacer(Modifier.height(16.dp))

            // Botones de Control
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Shuffle
                PlayerControlButton(if (c.shuffle) Palette.Accent else Palette.Muted) { c.toggleShuffle() } {
                    IconShuffle()
                }

                RoundButton(Glyph.Prev, 48.dp) { c.previous() }
                
                // Botón Play/Pause central (Azul, Redondo) - CORREGIDO
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Palette.Accent)
                        .clickable { c.toggle() },
                    contentAlignment = Alignment.Center
                ) {
                    // Al estar dentro de un Box, GlyphIcon se puede llamar aquí
                    GlyphIcon(
                        glyph = if (c.playing) Glyph.Pause else Glyph.Play,
                        size = 28.dp,
                        color = Palette.Bg
                    )
                }
                
                RoundButton(Glyph.Next, 48.dp) { c.next() }

                // Repeat
                val repOn = c.repeat != Player.REPEAT_MODE_OFF
                PlayerControlButton(if (repOn) Palette.Accent else Palette.Muted) { c.cycleRepeat() } {
                    IconRepeat(repOn && c.repeat == Player.REPEAT_MODE_ONE)
                }
            }

            Spacer(Modifier.height(24.dp))
            
            // Pestañas inferiores (Cola, Letra, EQ, Temporizador)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val names = listOf(
                    AppPrefs.tr("COLA", "QUEUE"),
                    AppPrefs.tr("LETRA", "LYRICS"),
                    "EQ",
                    AppPrefs.tr("TEMPORIZADOR", "SLEEP")
                )
                names.forEachIndexed { i, name ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .background(if (panel == i + 1) Palette.Accent.copy(alpha = 0.2f) else Color.Transparent, CircleShape)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            name,
                            style = mono(9.sp, if (panel == i + 1) Palette.Accent else Palette.Muted),
                            modifier = Modifier.clickable { panel = if (panel == i + 1) 0 else i + 1 }
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun PlayerControlButton(tint: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun IconShuffle() {
    val tint = Palette.Muted
    Canvas(Modifier.size(20.dp)) {
        val w = size.width; val h = size.height
        val st = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(tint, Offset(w*0.2f, h*0.3f), Offset(w*0.8f, h*0.7f), st.width)
        drawLine(tint, Offset(w*0.2f, h*0.7f), Offset(w*0.8f, h*0.3f), st.width)
    }
}

@Composable
fun IconRepeat(one: Boolean) {
    val tint = Palette.Muted
    Canvas(Modifier.size(20.dp)) {
        val w = size.width; val h = size.height
        val st = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(tint, Offset(w*0.2f, h*0.4f), Offset(w*0.8f, h*0.4f), st.width)
        drawLine(tint, Offset(w*0.8f, h*0.6f), Offset(w*0.2f, h*0.6f), st.width)
        if (one) drawCircle(tint, 2.dp.toPx(), Offset(w*0.5f, h*0.5f))
    }
}

enum class Glyph { Play, Pause, Next, Prev }

@Composable
fun GlyphIcon(glyph: Glyph, size: androidx.compose.ui.unit.Dp, color: Color) {
    Canvas(Modifier.size(size)) {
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
fun RoundButton(glyph: Glyph, size: androidx.compose.ui.unit.Dp, accent: Boolean = false, onClick: () -> Unit) {
    val tint = if (accent) Palette.Accent else Palette.Text
    Box(
        modifier = Modifier.size(size).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, size * 0.4f, tint)
    }
}
