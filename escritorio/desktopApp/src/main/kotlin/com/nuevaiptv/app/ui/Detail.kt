package com.nuevaiptv.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.ui.text.withStyle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(vm: AppViewModel, m0: Media) {
    val phone = LocalPhone.current
    var m by remember(m0.key) { mutableStateOf(m0) }
    var movieInfo by remember(m0.key) { mutableStateOf<MovieInfo?>(null) }
    var detail by remember(m0.key) { mutableStateOf<SeriesDetail?>(null) }
    var failed by remember(m0.key) { mutableStateOf(false) }
    var season by remember(m0.key) { mutableIntStateOf(1) }
    var showEps by remember(m0.key) { mutableStateOf(false) }
    var showInfo by remember(m0.key) { mutableStateOf(false) }
    var showVer by remember(m0.key) { mutableStateOf(false) }
    var tm by remember(m0.key) { mutableStateOf<TmdbInfo?>(null) }
    LaunchedEffect(m0.key) { tm = runCatching { vm.tmdbInfo(m0) }.getOrNull() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()   // como f: los episodios van detrás de "Más episodios"
    LaunchedEffect(m0.key) {
        try {
            if (m0.kind == Kind.MOVIE) movieInfo = vm.detailMovie(m0)
            else { val d = vm.detailSeries(m0); detail = d; m = d.media
                val pr = vm.progress[m0.key]; season = pr?.season?.takeIf { it > 0 && d.seasons.containsKey(it) } ?: d.seasons.keys.firstOrNull() ?: 1 }
        } catch (e: Exception) { failed = true }
    }
    val back = movieInfo?.backdrop ?: m.backdrop ?: tm?.backdrop
    val plot = movieInfo?.plot ?: m.plot
    val pr = vm.progress[m0.key]
    val flat = remember(detail) { detail?.seasons?.toSortedMap()?.values?.flatten() ?: emptyList() }
    val padH = if (phone) 14.dp else 48.dp
    val versions = remember(m0.key) { (if (m0.kind == Kind.MOVIE) vm.movies else vm.series).filter { dupKey(it) == dupKey(m0) }.distinctBy { it.key }.sortedBy { versionLabel(it) } }
    val similar0 = remember(m0.key) { if (m0.kind == Kind.MOVIE) vm.movies.filter { it.catId == m0.catId && it.id != m0.id && dupKey(it) != dupKey(m0) }.shuffled().uniq().take(20) else emptyList() }
    val similar = remember(tm, similar0) { tm?.let { vm.recommendedFrom(m0, it.recommended) }?.takeIf { it.size >= 3 }?.take(20) ?: similar0 }
    Box(Modifier.fillMaxSize()) {
        Thumb(back ?: m.poster, if (back == null) 500 else 1280, if (back == null) 750 else 720, Modifier.fillMaxSize().padding(start = if (back == null && !phone) 520.dp else 0.dp), alpha = 0.95f)
        // Fondo brillante como f.apk: degradado suave solo a la izquierda y abajo
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Pal.bg.copy(alpha = 0.9f), Pal.bg.copy(alpha = if (phone) 0.55f else 0.35f), Color.Transparent))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Pal.bg.copy(alpha = 0.85f))))
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(start = padH, end = padH, top = if (phone) 14.dp else 28.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Focusable({ vm.pop() }, Modifier.size(56.dp), CircleShape, Color(0x6615151A), 1.06f) { _ ->
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.ArrowBackIosNew, t("Atrás", "Back"), Modifier.align(Alignment.Center).size(22.dp), tint = Color.White)
                    }
                    Spacer(Modifier.height(2.dp))
                    if (tm?.logo != null) AsyncImage(tm!!.logo, cleanTitle(m.name), Modifier.heightIn(max = if (phone) 80.dp else 130.dp).widthIn(max = 420.dp), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart) else Text(cleanTitle(m.name), fontSize = if (phone) 28.sp else 44.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, letterSpacing = (-0.5).sp, lineHeight = if (phone) 32.sp else 48.sp)
                    // Línea de datos en texto plano y negrita como f: "2026 · Drama · 20 episodios"
                    val meta = listOfNotNull(movieInfo?.year ?: m.year, (movieInfo?.genre ?: m.genre)?.split(",", "/")?.take(1)?.joinToString(", ") { it.trim() }?.takeIf { it.isNotBlank() },
                        movieInfo?.durationMin?.takeIf { it > 0 }?.let { if (it >= 60) "${it / 60} h ${it % 60} min" else "$it min" },
                        if (m.kind == Kind.SERIES && flat.isNotEmpty()) t("${flat.size} episodios", "${flat.size} episodes") else null)
                    if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), color = Pal.text, fontSize = if (phone) 15.sp else 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { tm?.cert?.let { c -> Text(c, Modifier.background(Color(0xFF16A34A), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    (tm?.score?.takeIf { it > 0 } ?: (movieInfo?.rating ?: m.rating).takeIf { it > 0 }?.let { if (it > 5) it else it * 2 })?.let { r ->
                        Row(Modifier.border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("★", color = Color(0xFF29B6F6), fontSize = 12.sp); Text("TMDB", color = Color(0xFF29B6F6), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(String.format("%.1f", r), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    }
                    if (!plot.isNullOrBlank()) Text(plot, fontSize = if (phone) 14.sp else 17.sp, color = Pal.text.copy(alpha = 0.92f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val dimC = Pal.dim
                    movieInfo?.cast?.takeIf { it.isNotBlank() }?.let { c -> Text(androidx.compose.ui.text.buildAnnotatedString { withStyle(androidx.compose.ui.text.SpanStyle(color = dimC)) { append(t("Elenco: ", "Cast: ")) }; append(c.split(",").map { x -> x.trim() }.filter { x -> x.isNotEmpty() }.take(3).joinToString(", ")) }, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    movieInfo?.director?.takeIf { it.isNotBlank() }?.let { d -> Text(androidx.compose.ui.text.buildAnnotatedString { withStyle(androidx.compose.ui.text.SpanStyle(color = dimC)) { append(t("Dirección: ", "Director: ")) }; append(d) }, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (failed) Text(t("No se pudo cargar toda la información.", "Could not load all details."), color = Pal.dim, fontSize = 12.sp)
                    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
                    LaunchedEffect(detail != null) { kotlinx.coroutines.delay(120); runCatching { fr.requestFocus() }; kotlinx.coroutines.delay(60); listState.scrollToItem(0); kotlinx.coroutines.delay(200); listState.scrollToItem(0) }
                    val actionMod = Modifier.widthIn(max = 320.dp).fillMaxWidth()
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (m.kind == Kind.MOVIE) {
                            val resume = pr != null && pr.fraction in 0.02f..0.95f
                            val left = if (resume) ((pr!!.dur - pr.pos) / 60_000).toInt().coerceAtLeast(1) else 0
                            PlayBtn(if (resume) t("Continuar", "Resume") + " ${(pr!!.fraction * 100).toInt()}% · " + t("quedan $left min", "$left min left") else t("Ver", "Watch"), actionMod.focusRequester(fr)) { vm.playMovie(m) }
                            if (resume) Focusable({ vm.playMovie(m, true) }, actionMod, RoundedCornerShape(10.dp), Color.Transparent, 1.02f, idleBorder = false) { _ ->
                                Text("↺  " + t("Desde el inicio", "From start"), Modifier.padding(horizontal = 12.dp, vertical = 10.dp), color = Pal.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            val d = detail
                            val idx = if (d == null) -1 else {
                                val byProg = flat.indexOfFirst { it.id == pr?.epId }
                                if (byProg >= 0) byProg else flat.indexOfFirst { ("E" + it.id) !in vm.watched }.let { if (it >= 0) it else 0 }
                            }
                            if (d != null && flat.isNotEmpty()) {
                                val e = flat[idx]
                                PlayBtn((if (pr != null) t("Continuar", "Resume") else t("Ver", "Watch")) + " T${e.season}: E${e.num}", actionMod.focusRequester(fr)) { vm.playEpisodes(d, flat, idx) }
                            } else Text(t("Cargando episodios…", "Loading episodes…"), color = Pal.dim, modifier = Modifier.focusRequester(fr).focusable())
                        }
                        val removedMsg = t("Quitado de Continuar viendo", "Removed from Continue watching")
                        if (pr != null) ActionRow(androidx.compose.material.icons.Icons.Rounded.Close, t("Quitar de seguir viendo", "Remove from continue watching"), actionMod) { vm.removeProgress(m.key); vm.toast = removedMsg }
                        if (m.kind == Kind.SERIES && detail != null) ActionRow(androidx.compose.material.icons.Icons.Rounded.VideoLibrary, t("Más episodios", "More episodes"), actionMod) { showEps = !showEps }
                        if (similar.isNotEmpty()) ActionRow(androidx.compose.material.icons.Icons.Rounded.Layers, t("Más títulos similares", "More like this"), actionMod) { scope.launch { listState.animateScrollToItem(1) } }
                        if (versions.size > 1) ActionRow(androidx.compose.material.icons.Icons.Rounded.Layers, t("Calidad y audio", "Quality & audio"), actionMod) { showVer = true }
                        ActionRow(androidx.compose.material.icons.Icons.Rounded.Info, t("Créditos e info", "Credits & info"), actionMod) { showInfo = true }
                        vm.tv?.let { tvi -> val sent = t("Enviado a ", "Sent to ") + tvi.name; ActionRow(androidx.compose.material.icons.Icons.Rounded.VideoLibrary, t("Ver en la TV · ", "Watch on TV · ") + tvi.name, actionMod) { vm.sendTv("play ${m.key}"); vm.toast = sent } }
                        ActionRow(androidx.compose.material.icons.Icons.Rounded.Star, if (vm.isFav(m.key)) t("En mi lista", "In my list") else t("Favorito", "Favorite"), actionMod) { vm.toggleFav(m.key) }
                        val trailerUrl = (tm?.trailerKey ?: movieInfo?.trailer ?: detail?.trailer)?.takeIf { it.isNotBlank() }
                        trailerUrl?.let { tr ->
                            ActionRow(androidx.compose.material.icons.Icons.Rounded.Videocam, t("Tráiler", "Trailer"), actionMod) { val ytId = ytIdOf(tr); if (ytId != null) vm.push(Route.Trailer(ytId)) else openUrl(tr) }
                        }
                    }
                }
            }
            if (true) {
                if (similar.isNotEmpty()) item { Spacer(Modifier.height(8.dp)); MediaRow(vm, t("Más como esto", "More like this"), similar, null, seeAll = false, edge = 0.dp) }
            }
            tm?.cast?.takeIf { it.isNotEmpty() }?.let { cast ->
                item {
                    Spacer(Modifier.height(14.dp))
                    Text(t("Reparto", "Cast"), fontSize = if (phone) 17.sp else 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(cast.size) { i ->
                            val c = cast[i]
                            Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(84.dp).clip(CircleShape).background(Pal.surface)) {
                                    if (c.photo != null) Thumb(c.photo, 185, 185, Modifier.fillMaxSize())
                                    else Text(c.name.take(1), Modifier.align(Alignment.Center), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Pal.dim)
                                }
                                Text(c.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                                if (c.role.isNotBlank()) Text(c.role, fontSize = 11.sp, color = Pal.dim, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
            val d = detail
        }
        if (showVer) androidx.compose.ui.window.Dialog(onDismissRequest = { showVer = false }) {
            Column(Modifier.background(Pal.surface, RoundedCornerShape(16.dp)).padding(20.dp).heightIn(max = 460.dp).widthIn(min = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("Calidad y audio", "Quality & audio"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                versions.forEach { v ->
                    val cur = v.key == m0.key
                    Focusable({ showVer = false; if (!cur) vm.replaceTop(Route.Detail(v)) }, Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), if (cur) Color(0x8C4A5575) else Pal.bg, 1.02f) { _ ->
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(versionLabel(v), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(versionHint(v), fontSize = 12.sp, color = Pal.dim)
                            }
                            versionQuality(v)?.let { q -> Text(q, Modifier.border(1.dp, Color(0x88FFFFFF), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            if (cur) Text("✓", color = Pal.ok, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Btn(t("Cerrar", "Close"), false, { showVer = false })
            }
        }
        if (showInfo) androidx.compose.ui.window.Dialog(onDismissRequest = { showInfo = false }) {
            Column(Modifier.background(Pal.surface, RoundedCornerShape(16.dp)).padding(20.dp).heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(cleanTitle(m.name), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                movieInfo?.director?.takeIf { it.isNotBlank() }?.let { Text(t("Dirección: ", "Director: ") + it, color = Pal.dim, fontSize = 14.sp) }
                movieInfo?.cast?.takeIf { it.isNotBlank() }?.let { Text(t("Elenco: ", "Cast: ") + it.split(",").joinToString(", ") { c -> c.trim() }, color = Pal.dim, fontSize = 14.sp) }
                if (!plot.isNullOrBlank()) Text(plot, fontSize = if (phone) 14.sp else 17.sp)
                Btn(t("Cerrar", "Close"), true, { showInfo = false })
            }
        }
        // Pantalla de episodios como f: temporadas a la izquierda, episodios a la derecha
        if (m.kind == Kind.SERIES && detail != null && showEps) {
            val d = detail!!
            BackHandler { showEps = false }
            val epFr = remember { androidx.compose.ui.focus.FocusRequester() }
            val firstEp = d.seasons[season].orEmpty().firstOrNull()?.id
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { epFr.requestFocus() } }
            Box(Modifier.fillMaxSize().background(Pal.bg.copy(alpha = 0.94f))) {
                Row(Modifier.fillMaxSize().padding(horizontal = padH, vertical = if (phone) 12.dp else 24.dp), horizontalArrangement = Arrangement.spacedBy(if (phone) 12.dp else 32.dp)) {
                    Column(Modifier.weight(if (phone) 0.38f else 0.34f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("‹  " + t("Atrás", "Back"), true, { showEps = false })
                        Text(cleanTitle(m.name), fontSize = if (phone) 18.sp else 26.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(m.year, t("${d.seasons.size} temporadas", "${d.seasons.size} seasons")).joinToString("  ·  "), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(d.seasons.keys.toList()) { s ->
                                val sel = s == season
                                Focusable({ season = s }, Modifier.fillMaxWidth(), RoundedCornerShape(10.dp), if (sel) Color(0x8C4A5575) else Color.Transparent, 1.02f, idleBorder = false) { _ ->
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(t("Temporada $s", "Season $s"), Modifier.weight(1f), fontSize = 15.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
                                        Text(t("${d.seasons[s]?.size ?: 0} episodios", "${d.seasons[s]?.size ?: 0} episodes"), color = Pal.dim, fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    LazyColumn(Modifier.weight(if (phone) 0.62f else 0.66f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(d.seasons[season].orEmpty(), key = { it.id }) { e ->
                            val idx = flat.indexOfFirst { it.id == e.id }
                            val frac = if (pr?.epId == e.id) pr.fraction else 0f
                            val showName = cleanTitle(m.name)
                            val epTitle = e.title.replace(Regex("^\\s*\\d+\\.\\s*"), "").replace(Regex("\\s*S\\d{1,2}E\\d{1,3}\\s*$"), "")
                                .replace(Regex("^" + Regex.escape(showName) + "\\s*(\\((?:19|20)\\d{2}\\))?\\s*[-–:]?\\s*", RegexOption.IGNORE_CASE), "").trim().ifBlank { t("Episodio ${e.num}", "Episode ${e.num}") }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Focusable({ vm.playEpisodes(d, flat, idx) }, Modifier.width(if (phone) 150.dp else 300.dp).height(if (phone) 84.dp else 170.dp).then(if (e.id == firstEp) Modifier.focusRequester(epFr) else Modifier), RoundedCornerShape(10.dp), Pal.surface, 1.02f, idleBorder = false) { _ ->
                                    Thumb(e.image?.takeIf { it.isNotBlank() } ?: back ?: m.poster, 480, 270, Modifier.fillMaxSize())
                                    Text("T${e.season}: E${e.num}", Modifier.align(Alignment.BottomStart).padding(8.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    if (frac > 0f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(frac).height(3.dp).background(Pal.accent))
                                    if (("E" + e.id) in vm.watched) Text("✓", Modifier.align(Alignment.TopEnd).padding(6.dp), color = Pal.ok, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(epTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = if (phone) 14.sp else 18.sp, fontWeight = FontWeight.Bold)
                                    if (e.durationSecs > 0) Text("(${e.durationSecs / 60} min)", color = Pal.dim, fontSize = 13.sp)
                                    if (!e.plot.isNullOrBlank()) Text(e.plot, color = Pal.text.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Focusable(onClick, modifier, RoundedCornerShape(10.dp), Color.Transparent, 1.02f, idleBorder = false) { _ ->
        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            androidx.compose.material3.Icon(icon, label, Modifier.size(22.dp), tint = Color.White)
            Text(label, color = Pal.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun PlayBtn(label: String, modifier: Modifier, onClick: () -> Unit) {
    Focusable(onClick, modifier.height(56.dp), RoundedCornerShape(50), Color.White, 1.03f, idleBorder = false) { _ ->
        Row(Modifier.align(Alignment.CenterStart).padding(start = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.PlayCircleFilled, label, Modifier.size(26.dp), tint = Color.Black)
            Text(label, color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

private fun upper(m: Media) = m.name.uppercase()
/** Idioma/audio de una versión, según cómo la nombre el servidor. */
fun versionLabel(m: Media): String {
    val n = upper(m)
    return when {
        Regex("\\bLAT(INO)?\\b|\\[LAT\\]|\\(LAT\\)|ESP LAT|LATAM").containsMatchIn(n) -> "LATINO"
        Regex("\\bCAST(ELLANO)?\\b|ESPAÑA|\\bES-ES\\b").containsMatchIn(n) -> "CASTELLANO"
        Regex("\\bSUB(S|TITULAD[OA])?\\b|\\[SUB\\]|\\(SUB\\)").containsMatchIn(n) -> "SUBTITULADO"
        Regex("\\bORIG(INAL)?\\b|\\bENG(LISH)?\\b|\\bVOSE\\b|\\bVO\\b").containsMatchIn(n) -> "ORIGINAL"
        else -> "ESTÁNDAR"
    }
}
fun versionQuality(m: Media): String? {
    val n = upper(m)
    return when {
        Regex("4K|UHD|2160").containsMatchIn(n) -> "4K"
        Regex("FHD|1080").containsMatchIn(n) -> "FHD"
        Regex("\\bHD\\b|720").containsMatchIn(n) -> "HD"
        Regex("\\bSD\\b|480").containsMatchIn(n) -> "SD"
        else -> null
    }
}
fun versionHint(m: Media): String = when (versionQuality(m)) {
    "4K" -> "Requiere internet rápido"
    "FHD", "HD" -> "Requiere internet moderado"
    "SD" -> "Consume pocos datos"
    else -> cleanTitle(m.name)
}
