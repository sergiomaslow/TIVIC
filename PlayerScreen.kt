package mx.carrusel.sonoro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
            .padding(bottom = 16.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(AppPrefs.tr("‹ BIBLIOTECA", "‹ LIBRARY"), style = TextStyle(color = Palette.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold), modifier = Modifier.clickable { onClose() })
            Text(AppPrefs.tr("REPRODUCIENDO", "NOW PLAYING"), style = TextStyle(color = Palette.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
            when (panel) {
                1 -> QueuePanel(c)
                2 -> LyricsPanel(c, s)
                3 -> EqPanel()
                4 -> SleepPanel()
                else -> {
                    Box(
                        Modifier.fillMaxWidth(0.80f).aspectRatio(1f).clip(RoundedCornerShape(24.dp))
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        if (dragAmount > 150f) c.previous() else if (dragAmount < -150f) c.next()
                                        dragAmount = 0f
                                    },
                                    onHorizontalDrag = { change, drag -> change.consume(); dragAmount += drag }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) { CoverArt(s, Modifier.fillMaxSize(), 0.dp) }
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(16.dp))
            Text(s?.title ?: "Nada en reproducción", style = TextStyle(color = Palette.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text((s?.artist ?: "Artista desconocido"), style = TextStyle(color = Palette.Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)

            Spacer(Modifier.height(24.dp))
            val total = if (c.duration > 0) c.duration.toFloat() else 1f
            val shown = if (seeking) seekValue else (c.position.toFloat() / total).coerceIn(0f, 1f)
            Slider(
                value = shown,
                onValueChange = { seeking = true; seekValue = it },
                onValueChangeFinished = { c.seek((seekValue * total).toLong()); seeking = false },
                colors = SliderDefaults.colors(thumbColor = Palette.Accent, activeTrackColor = Palette.Accent, inactiveTrackColor = Palette.Line),
                modifier = Modifier.height(24.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(if (seeking) (seekValue * total).toLong() else c.position), style = TextStyle(color = Palette.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                Text(formatTime(c.duration), style = TextStyle(color = Palette.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            }

            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { c.toggleShuffle() }, contentAlignment = Alignment.Center) {
                    IconShuffle(if (c.shuffle) Palette.Accent else Palette.Muted)
                }
                Box(Modifier.size(48.dp).clip(CircleShape).clickable { c.previous() }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Prev, 24.dp, Palette.Text)
                }
                Box(Modifier.size(72.dp).clip(CircleShape).background(Palette.Accent).clickable { c.toggle() }, contentAlignment = Alignment.Center) {
                    GlyphIcon(glyph = if (c.playing) Glyph.Pause else Glyph.Play, size = 36.dp, color = Color.White)
                }
                Box(Modifier.size(48.dp).clip(CircleShape).clickable { c.next() }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Next, 24.dp, Palette.Text)
                }
                val repOn = c.repeat != Player.REPEAT_MODE_OFF
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { c.cycleRepeat() }, contentAlignment = Alignment.Center) {
                    IconRepeat(repOn && c.repeat == Player.REPEAT_MODE_ONE, if (repOn) Palette.Accent else Palette.Muted)
                }
            }

            Spacer(Modifier.height(32.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                val tabs = listOf(
                    Triple("COLA", Icons.Default.FormatListBulleted, 1),
                    Triple("LETRA", Icons.Default.Lyrics, 2),
                    Triple("EQ", Icons.Default.Tune, 3),
                    Triple("TEMPORIZADOR", Icons.Default.Timer, 4)
                )
                
                tabs.forEach { tabItem ->
                    val name = tabItem.first
                    val icon = tabItem.second
                    val index = tabItem.third
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { panel = if (panel == index) 0 else index }
                    ) {
                        Box(
                            Modifier.size(28.dp).background(if (panel == index) Palette.Accent.copy(alpha = 0.2f) else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = icon, contentDescription = name, tint = if (panel == index) Palette.Accent else Palette.Muted, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(name, style = TextStyle(color = if (panel == index) Palette.Accent else Palette.Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun IconShuffle(tint: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.width; val h = size.height
        val st = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p1 = Path().apply { moveTo(w * 0.15f, h * 0.3f); lineTo(w * 0.4f, h * 0.3f); lineTo(w * 0.6f, h * 0.7f); lineTo(w * 0.85f, h * 0.7f) }
        val p2 = Path().apply { moveTo(w * 0.15f, h * 0.7f); lineTo(w * 0.4f, h * 0.7f); lineTo(w * 0.6f, h * 0.3f); lineTo(w * 0.85f, h * 0.3f) }
        drawPath(p1, tint, style = st); drawPath(p2, tint, style = st)
        drawLine(tint, Offset(w * 0.75f, h * 0.2f), Offset(w * 0.85f, h * 0.3f), st.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.75f, h * 0.4f), Offset(w * 0.85f, h * 0.3f), st.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.75f, h * 0.6f), Offset(w * 0.85f, h * 0.7f), st.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.75f, h * 0.8f), Offset(w * 0.85f, h * 0.7f), st.width, StrokeCap.Round)
    }
}

@Composable
fun IconRepeat(one: Boolean, tint: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.width; val h = size.height
        val st = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val pTop = Path().apply { moveTo(w * 0.2f, h * 0.45f); lineTo(w * 0.2f, h * 0.3f); lineTo(w * 0.8f, h * 0.3f) }
        val pBot = Path().apply { moveTo(w * 0.8f, h * 0.55f); lineTo(w * 0.8f, h * 0.7f); lineTo(w * 0.2f, h * 0.7f) }
        drawPath(pTop, tint, style = st); drawPath(pBot, tint, style = st)
        drawLine(tint, Offset(w * 0.7f, h * 0.2f), Offset(w * 0.8f, h * 0.3f), st.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.7f, h * 0.4f), Offset(w * 0.8f, h * 0.3f), st.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.3f, h * 0.6f), Offset(w * 0.2f, h * 0.7f), st.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.3f, h * 0.8f), Offset(w * 0.2f, h * 0.7f), st.width, StrokeCap.Round)
        if (one) drawCircle(tint, 2.dp.toPx(), Offset(w * 0.5f, h * 0.5f))
    }
}
