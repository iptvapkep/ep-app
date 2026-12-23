@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.nuevaiptv.app.ui

import androidx.compose.foundation.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private fun sportIcon(key: String): ImageVector = sportIconOf(key)

/** Deporte (clave de Sports) al que pertenece una liga de la fuente de marcadores. */
internal fun leagueSport(league: String): String = when (league) {
    "NBA", "WNBA" -> "nba"; "NFL", "NCAA Football" -> "nfl"; "MLB" -> "mlb"; "NHL" -> "hockey"; else -> "soccer"
}

internal fun timeLabel(ms: Long, en: Boolean): String = SimpleDateFormat("EEE HH:mm", if (en) Locale.ENGLISH else Locale("es")).format(java.util.Date(ms))
    .replaceFirstChar { it.uppercase() }

/** Busca entre los canales deportivos uno que mencione a alguno de los equipos. */
internal fun channelFor(vm: AppViewModel, m: Match): Live? {
    val words = (m.home.name + " " + m.away.name).let { Taxonomy.norm(it) }.split(" ").filter { it.length >= 3 }.toSet()
    if (words.isEmpty()) return null
    var best: Live? = null; var bestScore = 0
    for ((ch, _) in vm.sportsLive) {
        val n = Taxonomy.norm(ch.name).split(" ").toSet()
        val sc = words.count { it in n }
        if (sc > bestScore) { bestScore = sc; best = ch }
    }
    return best
}

@Composable
internal fun StateBadge(m: Match, en: Boolean) {
    val live = m.state == "in"
    val label = when (m.state) { "in" -> "● " + t("EN VIVO", "LIVE") + (if (m.detail.isNotBlank()) " · " + m.detail else ""); "post" -> t("FINAL", "FINAL"); else -> timeLabel(m.startMs, en) }
    Text(label, Modifier.background(if (live) Pal.accent else Color(0x33FFFFFF), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TeamCol(team: SideTeam, logo: Int, nameSp: Int, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(logo.dp), contentAlignment = Alignment.Center) { Thumb(team.logo, 200, 200, Modifier.fillMaxSize(), ContentScale.Fit) }
        Text(team.name, Modifier.padding(top = 6.dp), fontSize = nameSp.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, lineHeight = (nameSp + 3).sp)
    }
}

@Composable
private fun MatchCard(m: Match, en: Boolean, onClick: () -> Unit) {
    val ph = LocalPhone.current
    Focusable(onClick, Modifier.width(if (ph) 250.dp else 290.dp).height(if (ph) 140.dp else 148.dp), RoundedCornerShape(10.dp), Color(0xFF181A20), 1.04f) { _ ->
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.league, Modifier.weight(1f), color = Pal.dim, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                StateBadge(m, en)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TeamCol(m.home, if (ph) 44 else 56, 12, Modifier.weight(1f))
                Text(if (m.state == "pre") "VS" else "${m.home.score ?: "-"} – ${m.away.score ?: "-"}", fontSize = if (ph) 22.sp else 28.sp, fontWeight = FontWeight.Black, maxLines = 1)
                TeamCol(m.away, if (ph) 44 else 56, 12, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SportTile(key: String, label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val ph = LocalPhone.current
    val shape = RoundedCornerShape(10.dp)
    val col = sportColor(key)
    val med = if (ph) 46.dp else 40.dp
    Focusable(onClick, Modifier.width(if (ph) 104.dp else 112.dp).height(if (ph) 100.dp else 92.dp), shape, Color.Transparent, 1.06f, idleBorder = false) { _ ->
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(col.copy(alpha = if (selected) 0.62f else 0.30f), Color(0xFF14161B), Color(0xFF0F1115)))).border(if (selected) 1.5.dp else 1.dp, if (selected) Brush.verticalGradient(listOf(Color(0xCCFFFFFF), col)) else Pal.rim, shape))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(med).background(Brush.radialGradient(listOf(col.copy(alpha = 0.95f), col.copy(alpha = 0.35f))), CircleShape).border(1.dp, Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x11FFFFFF))), CircleShape), contentAlignment = Alignment.Center) {
                Icon(sportIcon(key), label, Modifier.size(if (ph) 26.dp else 22.dp), tint = Color.White)
            }
            Text(label, Modifier.padding(top = 5.dp, start = 6.dp, end = 6.dp), fontSize = if (ph) 11.sp else 12.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (selected) Color.White else Color(0xFFD5D9E2))
        }
        if (count > 0) Text("$count", Modifier.align(Alignment.TopEnd).padding(8.dp).background(if (selected) Pal.accent else Color(0x55000000), RoundedCornerShape(50)).padding(horizontal = 7.dp, vertical = 1.dp), color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SportsScreen(vm: AppViewModel) {
    val narrow = LocalNarrow.current
    val ph = LocalPhone.current
    val en = vm.isEn
    var sport by remember { mutableStateOf(vm.settings.sportPref.ifBlank { "all" }) }
    val scroll = rememberScrollState()
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val scrH = LocalConfiguration.current.screenHeightDp
    var chY by remember { mutableIntStateOf(0) }
    var firstSport by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    // Marcadores reales: se refrescan cada 45 s si hay partidos en vivo, o cada 5 min si no.
    val matches by produceState(emptyList<Match>()) {
        var tick = 0
        while (true) {
            if (value.isEmpty() || tick % 7 == 0) {
                val r = SportsFeed.fetch()
                if (r.isNotEmpty()) value = r
            } else {
                // refresco ligero: solo las ligas con partidos en vivo
                val ls = value.filter { it.state == "in" }.map { it.league }.toSet()
                if (ls.isNotEmpty()) { val r = SportsFeed.fetch(ls); if (r.isNotEmpty()) value = value.filterNot { it.league in ls } + r }
            }
            tick++
            delay(if (value.any { it.state == "in" }) 45_000L else 300_000L)
        }
    }
    LaunchedEffect(matches.size, vm.sportsLive.size) {
        if (sport != "all" && matches.isNotEmpty() && vm.sportsLive.isNotEmpty() && vm.sportsLive.none { it.second == sport } && matches.none { leagueSport(it.league) == sport }) sport = "all"
    }
    val filtered = remember(matches, sport) { if (sport == "all") matches else matches.filter { leagueSport(it.league) == sport } }
    val live = remember(filtered) { filtered.filter { it.state == "in" } }
    val soon = remember(filtered) { val now = System.currentTimeMillis(); filtered.filter { it.state == "pre" && it.startMs - now < 36 * 3600_000L }.sortedBy { it.startMs } }
    val done = remember(filtered) { filtered.filter { it.state == "post" }.sortedByDescending { it.startMs }.take(30) }

    val counts = remember(vm.sportsLive) { vm.sportsLive.groupingBy { it.second }.eachCount() }
    val list = remember(sport, vm.sportsLive) { if (sport == "all") vm.sportsLive.map { it.first } else vm.sportsLive.filter { it.second == sport }.map { it.first } }
    val allChannels = remember(vm.sportsLive) { vm.sportsLive.map { it.first } }

    val noCh = t("No hay canales deportivos disponibles ahora.", "No sports channels available right now.")
    var picker by remember { mutableStateOf<Pair<String, List<Live>>?>(null) }
    val play: (Match) -> Unit = { m ->
        val ch = channelFor(vm, m)
        if (ch != null) vm.playLive(ch, allChannels)
        else {
            val sp = leagueSport(m.league)
            val ev = buildEvents(vm.sportsLive, System.currentTimeMillis(), providerOffset(vm.sportsLive, matches)).filter { it.sport == sp }.map { it.ch }
            val sc = vm.sportsLive.filter { it.second == sp }.map { it.first }
            val opts = (ev + sc).distinctBy { it.id }.take(40).ifEmpty { allChannels.take(40) }
            if (opts.isEmpty()) vm.toast = noCh else picker = (m.home.name + " vs " + m.away.name) to opts
        }
    }

    val pad = if (ph) 12.dp else 24.dp
    picker?.let { (ttl, chs) -> ChannelPickerDialog(vm, ttl, chs, allChannels) { picker = null } }
    Row(Modifier.fillMaxSize()) {
    val selFr = remember { androidx.compose.ui.focus.FocusRequester() }
    var full by remember { mutableStateOf(false) }
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(full) { scroll.scrollTo(0) }
    BackHandler(enabled = full && !narrow) { full = false; fm.clearFocus() }
    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).padding(bottom = 96.dp)) {
        if (!full) {
        Row(Modifier.padding(horizontal = pad), verticalAlignment = Alignment.CenterVertically) {
            Text(t("Deportes", "Sports"), fontSize = if (ph) 22.sp else 28.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.weight(1f))
            Pill(t("Buscar", "Search"), false, { vm.push(Route.Search(4)) })
        }

        // Tarjeta destacada con carrusel (partidos en vivo, o los próximos si no hay)
        val heroList = remember(live, soon) { live.take(6).ifEmpty { soon.take(6) } }
        var idx by remember { mutableIntStateOf(0) }
        LaunchedEffect(heroList.size) { idx = 0; while (heroList.size > 1) { delay(9000); idx = (idx + 1) % heroList.size } }
        heroList.getOrNull(idx)?.let { m ->
            val shape = RoundedCornerShape(22.dp)
            Row(Modifier.padding(horizontal = pad, vertical = 12.dp).fillMaxWidth().background(Pal.metal(Color(0xFF181A20)), shape).border(1.dp, Pal.rim, shape).padding(if (ph) 14.dp else 24.dp)) {
                Column(Modifier.weight(if (ph) 1f else 0.62f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(m.league, color = Pal.dim, fontSize = if (ph) 14.sp else 18.sp, fontWeight = FontWeight.Bold)
                        StateBadge(m, en)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TeamCol(m.home, if (ph) 64 else 110, if (ph) 13 else 18, Modifier.weight(1f))
                        Text(if (m.state == "pre") "VS" else "${m.home.score ?: "-"} – ${m.away.score ?: "-"}", fontSize = if (ph) 30.sp else 52.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        TeamCol(m.away, if (ph) 64 else 110, if (ph) 13 else 18, Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Focusable({ play(m) }, Modifier.height(if (ph) 44.dp else 52.dp), RoundedCornerShape(50), Color.White, 1.04f, idleBorder = false) { _ ->
                            Row(Modifier.padding(horizontal = 24.dp).align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.PlayCircleFilled, null, Modifier.size(24.dp), tint = Color.Black)
                                Text(if (m.state == "in") t("Ver en vivo", "Watch live") else t("Ver canales", "Find channels"), color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (heroList.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            heroList.indices.forEach { i -> Box(Modifier.height(8.dp).width(if (i == idx) 24.dp else 8.dp).background(if (i == idx) Color.White else Color(0x66FFFFFF), CircleShape)) }
                        }
                    }
                }
                if (!ph) {
                    Spacer(Modifier.width(24.dp))
                    // Vista previa en vivo (sin sonido) del canal que transmite el partido; se apaga al abrir otra pantalla
                    val heroCh: Live? = null   // sin segundo video en la cabecera: el panel de canales ya tiene vista previa y dos decodificadores traban el Fire Stick
                    if (heroCh != null && vm.stack.isEmpty()) Box(Modifier.weight(0.38f).aspectRatio(16f / 9f).align(Alignment.CenterVertically).background(Color.Black, RoundedCornerShape(16.dp)).border(1.dp, Pal.rim, RoundedCornerShape(16.dp)).padding(4.dp)) {
                        LivePreview(vm, heroCh, Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp))) { play(m) }
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))), RoundedCornerShape(bottomStart = 13.dp, bottomEnd = 13.dp)))
                        if (m.state == "in") Row(Modifier.align(Alignment.TopStart).padding(10.dp).background(Pal.accent, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(6.dp).background(Color.White, CircleShape)); Text(t("EN VIVO", "LIVE"), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        Text(heroCh.name, Modifier.align(Alignment.TopEnd).padding(10.dp).background(Color(0x99000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (m.state != "pre") Text("${m.home.name.substringAfterLast(' ')} ${m.home.score ?: "-"} – ${m.away.score ?: "-"} ${m.away.name.substringAfterLast(' ')}${if (m.detail.isNotBlank() && m.state == "in") " · " + m.detail else ""}", Modifier.align(Alignment.BottomStart).padding(12.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else Column(Modifier.weight(0.38f).background(Color(0x22000000), RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(t("Próximos partidos", "Upcoming matches"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        val upcoming = soon.filter { it.id != m.id }.take(4)
                        if (upcoming.isEmpty()) Text(t("No hay más partidos programados por ahora.", "No more matches scheduled right now."), color = Pal.dim, fontSize = 13.sp)
                        upcoming.forEach { u ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(timeLabel(u.startMs, en), Modifier.width(78.dp), color = Pal.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Column(Modifier.weight(1f)) {
                                    Text(u.home.name + " vs " + u.away.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(u.league, color = Pal.dim, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Categorías con icono y recuento de canales
        if (narrow) LazyRow(contentPadding = PaddingValues(horizontal = pad, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(if (ph) 8.dp else 12.dp)) {
            item { SportTile("all", t("Todos", "All"), vm.sportsLive.size, sport == "all") { sport = "all" } }
            val keys = (Sports.list.map { it.key } + "general").filter { (counts[it] ?: 0) > 0 }
            items(keys) { k -> SportTile(k, Sports.title(k, en), counts[k] ?: 0, sport == k) { sport = k } }
        }

        if (sport != "all") Row(Modifier.padding(horizontal = pad), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val isPref = vm.settings.sportPref == sport
            Pill((if (isPref) "★ " else "☆ ") + (if (isPref) t("Es tu deporte favorito", "Your favorite sport") else t("Fijar como mi deporte", "Set as my sport")), isPref, { vm.updateSettings { it.copy(sportPref = if (isPref) "" else sport) } })
            if (!isPref) Text(t("Deportes abrirá con este deporte", "Sports will open with this sport"), color = Pal.dim, fontSize = 12.sp)
        }
        SportsEventsSection(vm, sport, pad, allChannels, matches)
        if (live.isNotEmpty()) {
            SectionTitle(t("En vivo ahora", "Live now"), live.size, start = pad)
            LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(live, key = { it.league + it.id }) { m -> MatchCard(m, en) { play(m) } } }
        }
        if (soon.isNotEmpty()) {
            SectionTitle(t("Próximos partidos", "Upcoming"), soon.size, start = pad)
            LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(soon, key = { it.league + it.id }) { m -> MatchCard(m, en) { play(m) } } }
        }
        if (done.isNotEmpty()) {
            SectionTitle(t("Resultados recientes", "Recent results"), done.size, start = pad)
            LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(done, key = { it.league + it.id }) { m -> MatchCard(m, en) { play(m) } } }
        }

        }
        // Canales deportivos con botón de vista (lista / mosaico)
        Row(Modifier.padding(start = pad, end = pad, top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t("Canales de deportes", "Sports channels"), fontSize = if (ph) 20.sp else 26.sp, fontWeight = FontWeight.Bold)
                    Text("${list.size}", color = Pal.dim, fontSize = 14.sp, modifier = Modifier.padding(bottom = 3.dp))
                }
                Text(t("Canales en vivo las 24 horas, aparte de los eventos", "24-hour live channels, besides events"), color = Pal.dim, fontSize = 13.sp)
            }
            Pill(t("Buscar", "Search"), false, { vm.push(Route.Search(4)) })
            val grid = vm.settings.liveView == "grid"
            Focusable({ vm.updateSettings { it.copy(liveView = if (it.liveView == "grid") "list" else "grid") } }, Modifier.size(48.dp), CircleShape, Color(0x33FFFFFF), 1.08f) { _ ->
                Icon(if (grid) Icons.Rounded.ViewList else Icons.Rounded.GridView, t("Cambiar vista", "Change view"), Modifier.align(Alignment.Center).size(24.dp), tint = Color.White)
            }
        }
        if (!narrow) Row(Modifier.fillMaxWidth().height((scrH - 92).coerceIn(300, 700).dp).onFocusChanged { if (it.hasFocus) full = true else full = false }) {
            LazyColumn(Modifier.width(190.dp).fillMaxHeight().padding(start = pad).focusProperties { enter = { selFr } }.focusGroup(), contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item { Text(t("CATEGORÍAS", "CATEGORIES"), Modifier.padding(start = 6.dp, bottom = 2.dp), color = Pal.dim, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                item { CatItem(t("Todos", "All"), vm.sportsLive.size, sport == "all", if (sport == "all") selFr else null) { sport = "all" } }
                val keys = (Sports.list.map { it.key } + "general").filter { (counts[it] ?: 0) > 0 }
                items(keys) { k -> CatItem(Sports.title(k, en), counts[k] ?: 0, sport == k, if (sport == k) selFr else null) { sport = k } }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { ChannelPanel(vm, list, bigPreview = true) }
        } else Box(Modifier.fillMaxWidth().height(if (ph) 520.dp else 560.dp)) { ChannelPanel(vm, list, bigPreview = false) }
    } }
}

/** Lista de partidos dentro del reproductor (pestañas En vivo / Resultados). Al elegir uno se cambia a su canal si existe. */
@Composable
fun PlayerMatchList(vm: AppViewModel, results: Boolean, channels: List<Live>, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val en = vm.isEn
    val matches by produceState<List<Match>?>(null) { value = SportsFeed.fetch() }
    val list = remember(matches, results) {
        val all = matches ?: emptyList()
        if (results) all.filter { it.state == "post" }.sortedByDescending { it.startMs }.take(40)
        else all.filter { it.state == "in" } + all.filter { it.state == "pre" }.sortedBy { it.startMs }.take(20)
    }
    when {
        matches == null -> Text(t("Cargando…", "Loading…"), modifier.padding(16.dp), color = Pal.dim, fontSize = 14.sp)
        list.isEmpty() -> Text(if (results) t("Sin resultados recientes.", "No recent results.") else t("No hay partidos en vivo ahora.", "No live matches right now."), modifier.padding(16.dp), color = Pal.dim, fontSize = 14.sp)
        else -> androidx.compose.foundation.lazy.LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(list, key = { it.league + it.id }) { m ->
                val idx = channelFor(vm, m)?.let { c -> channels.indexOfFirst { it.id == c.id } } ?: -1
                Focusable({ if (idx >= 0) onPick(idx) }, Modifier.fillMaxWidth(), RoundedCornerShape(14.dp), Color(0x14FFFFFF), 1.0f, idleBorder = false) { _ ->
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp)) { Thumb(m.home.logo, 100, 100, Modifier.fillMaxSize(), ContentScale.Fit) }
                        Box(Modifier.offset(x = (-8).dp).size(34.dp)) { Thumb(m.away.logo, 100, 100, Modifier.fillMaxSize(), ContentScale.Fit) }
                        Column(Modifier.weight(1f).padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(m.home.name + " vs " + m.away.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StateBadge(m, en)
                                if (idx >= 0) Text(t("Canal disponible", "Channel available"), color = Pal.dim, fontSize = 11.sp, maxLines = 1) else Text(m.league, color = Pal.dim, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                        if (m.state != "pre") Text("${m.home.score ?: "-"}–${m.away.score ?: "-"}", fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
            }
        }
    }
}
