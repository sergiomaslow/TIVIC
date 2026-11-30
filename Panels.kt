package mx.carrusel.sonoro

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.roundToInt

// ---------------------------------------------------------------
// Cola de reproducción
// ---------------------------------------------------------------
@Composable
fun QueuePanel(c: PlayerController) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label("cola · ${c.queue.size}")
            Chip("Vaciar") { c.clearQueue() }
        }
        if (c.queue.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "La cola está vacía. Toca una canción de la biblioteca o usa ⋯ para agregarla.",
                    style = thin(15.sp, Palette.Muted),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(c.queue) { i, s ->
                    val active = i == c.index
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${i + 1}", style = mono(10.sp, if (active) Palette.Accent else Palette.Muted), modifier = Modifier.width(26.dp))
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { c.skipTo(i) }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                s.title,
                                style = thin(15.sp, if (active) Palette.Accent else Palette.Text),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(s.artist.uppercase(), style = mono(10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        QueueButton("↑") { if (i > 0) c.moveInQueue(i, i - 1) }
                        QueueButton("↓") { if (i < c.queue.lastIndex) c.moveInQueue(i, i + 1) }
                        QueueButton("✕") { c.removeFromQueue(i) }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
                }
            }
        }
    }
}

@Composable
private fun QueueButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = TextStyle(color = Palette.Muted, fontSize = 18.sp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    )
}

// ---------------------------------------------------------------
// Letras locales + búsqueda con caché sin conexión
// ---------------------------------------------------------------
private suspend fun fetchLyricsOnline(song: Song): String? = withContext(Dispatchers.IO) {
    try {
        val title = URLEncoder.encode(song.title.trim(), "UTF-8")
        val artist = URLEncoder.encode(song.artist.trim(), "UTF-8")
        val url = URL("https://lrclib.net/api/get?track_name=$title&artist_name=$artist")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("User-Agent", "TIVIC-Android/1.0")
        }
        if (conn.responseCode != 200) return@withContext null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val synced = json.optString("syncedLyrics", "").trim()
        val plain = json.optString("plainLyrics", "").trim()
        when {
            synced.isNotEmpty() -> synced
            plain.isNotEmpty() -> plain
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun LyricsPanel(c: PlayerController, song: Song?) {
    if (song == null) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("Reproduce una canción para ver su letra.", style = thin(15.sp, Palette.Muted), textAlign = TextAlign.Center)
        }
    } else {
        LyricsBody(c, song)
    }
}

@Composable
private fun LyricsBody(c: PlayerController, song: Song) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    val text = remember(song.id, version) { Lyrics.load(ctx, song.id) }
    val lines = remember(text) { if (text != null) Lyrics.parse(text) else emptyList() }

    fun triggerFetch() {
        if (searching) return
        searching = true
        statusMsg = null
        scope.launch {
            val found = fetchLyricsOnline(song)
            if (!found.isNullOrBlank()) {
                Lyrics.save(ctx, song.id, found)
                version++
                statusMsg = "Guardada sin conexión"
            } else {
                statusMsg = "Sin letra en línea (sin red o no encontrada)"
            }
            searching = false
        }
    }

    LaunchedEffect(song.id, text) {
        statusMsg = null
        if (text == null) {
            triggerFetch()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && Lyrics.importFrom(ctx, song.id, uri)) version++
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Chip(if (searching) "Buscando…" else "Buscar") { triggerFetch() }
            Chip("Importar") { picker.launch(arrayOf("*/*")) }
            Chip(if (text == null) "Escribir" else "Editar") { editing = true }
            if (text != null) {
                Chip("Borrar") {
                    Lyrics.save(ctx, song.id, "")
                    version++
                }
            }
        }

        if (statusMsg != null) {
            Text(
                statusMsg!!,
                style = mono(10.sp, Palette.Muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (text == null) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (searching) {
                            "Buscando letra para \"${song.title}\"…"
                        } else {
                            "No hay letra guardada para esta canción. Toca Buscar, importa un archivo .lrc o .txt, o escríbela aquí. Con un .lrc las líneas avanzan solas."
                        },
                        style = thin(15.sp, Palette.Muted),
                        textAlign = TextAlign.Center,
                    )
                }
            } else if (lines.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Text(text, style = TextStyle(color = Palette.Text, fontSize = 16.sp, lineHeight = 26.sp))
                }
            } else {
                val state = rememberLazyListState()
                val current = lines.indexOfLast { it.timeMs <= c.position }
                LaunchedEffect(current, song.id) {
                    if (current >= 0) state.animateScrollToItem(max(0, current - 2))
                }
                LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(lines) { i, l ->
                        Text(
                            if (l.text.isEmpty()) "♪" else l.text,
                            style = thin(if (i == current) 20.sp else 16.sp, if (i == current) Palette.Accent else Palette.Muted),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { c.seek(l.timeMs) }
                                .padding(horizontal = 24.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }

    if (editing) {
        var draft by remember { mutableStateOf(text ?: "") }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = Palette.Surface,
            title = { Text("Letra de ${song.title}", style = thin(18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    placeholder = { Text("Pega o escribe la letra. Formato con tiempo: [01:23.45] texto") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Lyrics.save(ctx, song.id, draft)
                    version++
                    editing = false
                }) { Text("GUARDAR", style = mono(11.sp, Palette.Accent)) }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("CANCELAR", style = mono(11.sp)) } },
        )
    }
}

// ---------------------------------------------------------------
// Ecualizador
// ---------------------------------------------------------------
@Composable
fun EqPanel() {
    val svc = PlaybackService.instance
    val info = remember(svc) { svc?.eqInfo() }
    if (svc == null || info == null) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "El ecualizador se activa cuando empieza a sonar una canción. Reproduce algo y vuelve a abrir este panel.",
                style = thin(15.sp, Palette.Muted),
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    var on by remember { mutableStateOf(svc.eqEnabled()) }
    val levels = remember { mutableStateListOf<Int>().apply { addAll(svc.eqLevels()) } }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label("ecualizador")
            Switch(checked = on, onCheckedChange = {
                on = it
                svc.eqSetEnabled(it)
            })
        }
        if (info.presets.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                info.presets.forEachIndexed { i, name ->
                    Chip(name) {
                        svc.eqUsePreset(i)
                        levels.clear()
                        levels.addAll(svc.eqLevels())
                    }
                }
            }
        }
        if (levels.size == info.freqsHz.size) {
            info.freqsHz.forEachIndexed { b, hz ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz",
                        style = mono(10.sp),
                        modifier = Modifier.width(56.dp),
                    )
                    Slider(
                        value = levels[b].toFloat(),
                        onValueChange = {
                            val v = it.roundToInt()
                            levels[b] = v
                            svc.eqSetBand(b, v)
                        },
                        valueRange = info.minLevel.toFloat()..info.maxLevel.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Palette.Accent,
                            activeTrackColor = Palette.Accent,
                            inactiveTrackColor = Palette.Line,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------
// Temporizador de apagado
// ---------------------------------------------------------------
@Composable
fun SleepPanel() {
    var remaining by remember { mutableLongStateOf(PlaybackService.instance?.sleepRemainingMs() ?: 0L) }
    LaunchedEffect(Unit) {
        while (true) {
            remaining = PlaybackService.instance?.sleepRemainingMs() ?: 0L
            delay(1000)
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Label("temporizador de apagado")
        Spacer(Modifier.height(10.dp))
        Text(if (remaining > 0) formatTime(remaining) else "APAGADO", style = thin(44.sp, if (remaining > 0) Palette.Accent else Palette.Muted))
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(15, 30, 45, 60, 90).forEach { m ->
                Chip("$m min") {
                    PlaybackService.instance?.setSleepMinutes(m)
                    remaining = PlaybackService.instance?.sleepRemainingMs() ?: 0L
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Chip("Cancelar") {
            PlaybackService.instance?.setSleepMinutes(0)
            remaining = 0L
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Cuando se acabe el tiempo, la música se pausa.",
            style = mono(10.sp),
            textAlign = TextAlign.Center,
        )
    }
}
