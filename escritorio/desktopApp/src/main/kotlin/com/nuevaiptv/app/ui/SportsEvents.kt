package com.nuevaiptv.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.delay
import java.util.Calendar

/** Canal de evento deportivo cuyo nombre trae la hora ("... - 7:05PM - Canal"). Hora = la del dispositivo. */
data class EventCh(val ch: Live, val sport: String, val title: String, val channel: String, val startMs: Long, val live: Boolean)

private val timeRe = Regex("(\\d{1,2}):(\\d{2})\\s*([AaPp])\\.?[Mm]\\.?")
private const val EVENT_LEN = 3 * 3600_000L
private val dateRe = Regex("(?:^|\\s)(\\d{1,2})/(\\d{1,2})(?:\\s|$)")
private val leadDate = Regex("^\\W*\\d{1,2}/\\d{1,2}\\s*")
private val leadNum = Regex("^\\W*\\d{1,4}\\s+")
private val leadCode = Regex("^[A-Za-z]{2,3}\\s*[:|]\\s*")

/** Extrae los eventos con hora de los canales deportivos y los clasifica respecto a `now`. */
internal fun buildEvents(chs: List<Pair<Live, String>>, now: Long, offset: Long = 0L): List<EventCh> {
    val out = ArrayList<EventCh>()
    for ((ch, sp) in chs) {
        val m = timeRe.find(ch.name) ?: continue
        var h = m.groupValues[1].toInt() % 12; val mi = m.groupValues[2].toInt()
        if (m.groupValues[3].lowercase() == "p") h += 12
        if (h > 23 || mi > 59) continue
        // ayer / hoy / mañana: se elige la ocurrencia que esté en vivo, o si no la más próxima por delante
        val dm = dateRe.find(ch.name.substring(0, m.range.first))
        val base = Calendar.getInstance().apply { timeInMillis = now; if (dm != null) { set(Calendar.MONTH, dm.groupValues[1].toInt() - 1); set(Calendar.DAY_OF_MONTH, dm.groupValues[2].toInt()) }; set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, mi); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val cands = (if (dm != null) listOf(base) else listOf(base - 86_400_000L, base, base + 86_400_000L)).map { it - offset }
        val liveStart = cands.firstOrNull { now >= it && now < it + EVENT_LEN }
        val start = liveStart ?: cands.filter { it > now }.minOrNull() ?: continue
        if (liveStart == null && start - now > 14 * 3600_000L) continue
        var rest = ch.name.substring(0, m.range.first).trim().trimEnd('-', '–', ' ')
        val tail = ch.name.substring(m.range.last + 1).trim().trimStart('-', '–', ' ')
        rest = rest.replace(leadDate, "").replace(leadNum, "").replace(leadCode, "").trim()
        val eq = tail.indexOf(" = ")
        val title = if (eq > 0) tail.substring(0, eq).trim() else rest.ifBlank { ch.name }
        val sub = (if (eq > 0) listOf(rest, tail.substring(eq + 3).trim()) else listOf(rest.takeIf { false }, tail)).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
        out.add(EventCh(ch, sp, title, sub, start, liveStart != null))
    }
    return out.sortedBy { it.startMs }
}

private fun hhmm(ms: Long): String {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return String.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

/** Evento en vivo / próximos, filtrado por el deporte elegido; el reloj y la lista se actualizan solos. */
@Composable
fun SportsEventsSection(vm: AppViewModel, sport: String, pad: androidx.compose.ui.unit.Dp, allChannels: List<Live>, matches: List<Match>) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val tz = java.util.TimeZone.getDefault().id
    val dead = remember { mutableStateMapOf<String, Long>() }
    // El cálculo pesado (1600+ canales) va fuera del hilo principal para que el control no se trabe
    val offset by produceState<Long?>(null, vm.sportsLive, matches, tz) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { providerOffset(vm.sportsLive, matches) } }
    val events by produceState(emptyList<EventCh>(), vm.sportsLive, offset, now / 60_000) { val o = offset; if (o != null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { buildEvents(vm.sportsLive, now, o) } }
    val all = remember(events, dead.size) { events.filter { dead[it.ch.id] == null } }
    val list = remember(all, sport) { if (sport == "all") all else all.filter { it.sport == sport } }
    val liveNow = list.filter { it.live }
    val later = list.filter { !it.live }.take(24)
    // Detector de canales caídos: solo los que se ven en pantalla, de uno en uno, al abrir y cada 10 min mientras Deportes está abierto
    val toCheck = remember(liveNow.map { it.ch.id }, later.map { it.ch.id }) { (liveNow + later.take(12)).map { it.ch } }
    LaunchedEffect(toCheck.map { it.id }) {
        val a = vm.account ?: return@LaunchedEffect
        while (true) {
            for (c in toCheck.take(10)) {
                val ok = ChannelProbe.alive(c.url ?: a.liveUrl(c.id))
                if (ok == false) dead[c.id] = System.currentTimeMillis() else if (ok == true) dead.remove(c.id)
                delay(1500)
            }
            delay(10 * 60_000L)
        }
    }
    SectionTitle(t("Eventos en vivo ahora", "Live events right now"), liveNow.size, start = pad)
    if (liveNow.isEmpty() && later.isEmpty()) {
        Text(t("Ahora mismo no hay eventos con horario en este deporte. Se actualiza solo.", "No scheduled events for this sport right now. Updates by itself."), Modifier.padding(horizontal = pad, vertical = 6.dp), color = Pal.dim, fontSize = 14.sp)
        return
    }
    if (liveNow.isEmpty()) Text(t("Aún no empieza ninguno; estos son los próximos.", "None started yet; here are the next ones."), Modifier.padding(horizontal = pad, vertical = 2.dp), color = Pal.dim, fontSize = 13.sp)
    LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(liveNow, key = { "l" + it.ch.id }) { e -> EventCard(e, now) { vm.playLive(e.ch, allChannels) } }
    }
    if (later.isNotEmpty()) {
        SectionTitle(t("Más tarde hoy", "Later today"), later.size, start = pad)
        LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(later, key = { "n" + it.ch.id }) { e -> EventCard(e, now) { vm.playLive(e.ch, allChannels) } }
        }
    }
}

@Composable
internal fun EventCard(e: EventCh, now: Long, dateLabel: Boolean = false, onClick: () -> Unit) {
    val ph = LocalPhone.current
    val col = sportColor(e.sport)
    val shape = RoundedCornerShape(10.dp)
    Focusable(onClick, Modifier.width(if (ph) 250.dp else 280.dp).height(if (ph) 124.dp else 122.dp), shape, Color.Transparent, 1.04f, idleBorder = false) { _ ->
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(col.copy(alpha = 0.55f), Color(0xFF14161B), Color(0xFF14161B)))).border(1.dp, Pal.rim, shape))
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (dateLabel) java.text.SimpleDateFormat("EEE d MMM · HH:mm", java.util.Locale.getDefault()).format(java.util.Date(e.startMs)) else hhmm(e.startMs), Modifier.background(if (e.live) Pal.accent else Color(0x33FFFFFF), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                if (e.live) Text("● " + t("EN VIVO", "LIVE"), color = Pal.accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                else { val mins = ((e.startMs - now) / 60_000).toInt(); Text(if (mins >= 60) t("en ${mins / 60} h ${mins % 60} min", "in ${mins / 60} h ${mins % 60} min") else t("en $mins min", "in $mins min"), color = Pal.dim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.weight(1f))
                Icon(sportIconOf(e.sport), null, Modifier.size(20.dp), tint = Color(0xCCFFFFFF))
            }
            Text(e.title.filter { it.isLetterOrDigit() || it.isWhitespace() || it in ".,:;-–|/()+'&!?#@%·" }.replace(Regex("\\s+"), " ").trim(), color = Color.White, fontSize = if (ph) 14.sp else 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
            Text(e.channel.ifBlank { e.ch.name }, color = Pal.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Selector de canales para un partido cuando no se encontró un canal exacto (antes "Ver canales" no hacía nada visible). */
@Composable
fun ChannelPickerDialog(vm: AppViewModel, title: String, channels: List<Live>, all: List<Live>, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().widthIn(max = 560.dp).heightIn(max = 520.dp).background(Color(0xFF14171F), RoundedCornerShape(24.dp)).border(1.dp, Pal.line, RoundedCornerShape(24.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(t("Elige un canal para verlo", "Pick a channel to watch"), color = Pal.dim, fontSize = 13.sp)
            val fr = remember { androidx.compose.ui.focus.FocusRequester() }
            LaunchedEffect(Unit) { delay(150); runCatching { fr.requestFocus() } }
            LazyColumn(Modifier.weight(1f, false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(channels.size) { i ->
                    val c = channels[i]
                    Focusable({ onClose(); vm.playLive(c, all) }, if (i == 0) Modifier.fillMaxWidth().focusRequester(fr) else Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), Color(0xFF222733), 1.02f) { _ ->
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Rounded.PlayCircleFilled, null, Modifier.size(22.dp), tint = Color.White)
                        }
                    }
                }
            }
            Btn(t("Cerrar", "Close"), false, onClose, Modifier.align(Alignment.End), pill = true)
        }
    }
}

internal fun sportColor(key: String): Color = when (key) {
    "nfl" -> Color(0xFF8A4B1F); "soccer" -> Color(0xFF1F8A4B); "mlb" -> Color(0xFF1F4F9A); "nba" -> Color(0xFFD9641E)
    "wrestling" -> Color(0xFFB3202A); "golf" -> Color(0xFF3E8E3E); "hockey" -> Color(0xFF2B8FC4); "motor" -> Color(0xFFC8272D)
    "tennis" -> Color(0xFF9AAE22); else -> Color(0xFF6B4FD1)
}

internal fun sportIconOf(key: String): ImageVector = when (key) {
    "nfl" -> Icons.Rounded.SportsFootball; "soccer" -> Icons.Rounded.SportsSoccer; "mlb" -> Icons.Rounded.SportsBaseball
    "nba" -> Icons.Rounded.SportsBasketball; "wrestling" -> Icons.Rounded.SportsMma; "golf" -> Icons.Rounded.SportsGolf
    "hockey" -> Icons.Rounded.SportsHockey; "motor" -> Icons.Rounded.SportsMotorsports; "tennis" -> Icons.Rounded.SportsTennis
    else -> Icons.Rounded.EmojiEvents
}

private fun todMs(ms: Long): Long { val c = Calendar.getInstance().apply { timeInMillis = ms }; return ((c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)) * 60_000L) }

/**
 * Diferencia entre la hora que trae el nombre del canal y la hora local del dispositivo.
 * Se calibra comparando canales de partidos reales (marcadores con hora exacta); si no hay muestras se asume hora del este de EE.UU.
 */
internal fun providerOffset(chs: List<Pair<Live, String>>, matches: List<Match>): Long {
    val diffs = HashMap<Long, Int>()
    val day = 86_400_000L
    for (m in matches) {
        if (m.state == "post") continue
        val h = Taxonomy.norm(m.home.name).split(" ").filter { it.length >= 4 }.toSet(); val a = Taxonomy.norm(m.away.name).split(" ").filter { it.length >= 4 }.toSet()
        if (h.isEmpty() || a.isEmpty()) continue
        for ((ch, _) in chs) {
            val mt = timeRe.find(ch.name) ?: continue
            val n = Taxonomy.norm(ch.name).split(" ").toSet()
            if (h.none { it in n } || a.none { it in n }) continue
            var hh = mt.groupValues[1].toInt() % 12; if (mt.groupValues[3].lowercase() == "p") hh += 12
            val chTod = (hh * 60 + mt.groupValues[2].toInt()) * 60_000L
            var d = ((chTod - todMs(m.startMs)) % day + day) % day
            if (d >= day / 2) d -= day
            d = Math.round(d / 900_000.0) * 900_000L
            diffs[d] = (diffs[d] ?: 0) + 1
        }
    }
    diffs.maxByOrNull { it.value }?.let { return it.key }
    val now = System.currentTimeMillis()
    return java.util.TimeZone.getTimeZone("America/New_York").getOffset(now).toLong() - java.util.TimeZone.getDefault().getOffset(now).toLong()
}
