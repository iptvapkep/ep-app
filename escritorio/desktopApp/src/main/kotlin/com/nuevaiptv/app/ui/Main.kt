package com.nuevaiptv.app.ui

import androidx.compose.foundation.focusGroup
import kotlinx.coroutines.launch
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.*
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun MediaRow(vm: AppViewModel, title: String, items: List<Media>, count: Int? = items.size, flag: String? = null,
             ranked: Boolean = false, showProgress: Boolean = false, seeAll: Boolean = true, edge: androidx.compose.ui.unit.Dp? = null) {
    val items = remember(items) { items.asSequence().distinctBy { dupKey(it) }.take(42).toList() }
    if (items.isEmpty()) return
    SectionTitle(title, count, flag, edge ?: Dim.pad)
    LazyRow(contentPadding = PaddingValues(horizontal = edge ?: Dim.pad), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(items.take(if (ranked) 10 else 40), key = { i, m -> m.key + i }) { i, m ->
            val pr = if (showProgress) (vm.progress[m.key]?.fraction ?: 0f) else 0f
            if (ranked) RankedPoster(i + 1, m, { vm.push(Route.Detail(m)) }, pr, m.key in vm.watched)
            else Poster(m, { vm.push(Route.Detail(m)) }, progress = pr, watched = m.key in vm.watched)
        }
        if (seeAll && items.size > 12) item {
            Focusable({ vm.push(Route.Grid(title, items)) }, Modifier.width(Dim.posterW).height(Dim.posterH), RoundedCornerShape(8.dp), Pal.surface) { _ ->
                Text(t("Ver todo", "See all") + " →", Modifier.align(Alignment.Center), color = Pal.dim, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun ContinueRow(vm: AppViewModel, kind: Kind? = null) {
    val list = vm.continueWatching(kind).mapNotNull { p -> vm.mediaOf(p) }
    MediaRow(vm, t("Continuar viendo", "Continue watching"), list, null, showProgress = true, seeAll = false)
}

private val dupTags = Regex("\\b(4k|uhd|fhd|hd|sd|1080p|720p|480p|latino|castellano|español|espanol|subtitulado|sub|dual|audio|multi|vose|hdr)\\b")
/** Clave para detectar el mismo título en varias versiones (mismo id TMDB o nombre casi igual). */
private val dupCache = java.util.concurrent.ConcurrentHashMap<String, String>()
fun dupKey(m: Media): String = dupCache.getOrPut(m.key) { dupKeyRaw(m) }
private fun dupKeyRaw(m: Media): String {
    m.tmdb?.takeIf { it.isNotBlank() && it != "0" }?.let { return m.kind.name + it }
    val n = Taxonomy.norm(m.name.replace(Regex("[\\(\\[].*?[\\)\\]]"), " ")).replace(dupTags, " ").replace(Regex("\\b(19|20)\\d\\d\\b"), " ").replace(Regex("\\s+"), " ").trim()
    return m.kind.name + n
}
fun List<Media>.uniq(): List<Media> = distinctBy { dupKey(it) }
/** Toma hasta n títulos nuevos (no vistos en otras filas) y los marca como usados. */
fun takeNew(list: List<Media>, n: Int, seen: MutableSet<String>): List<Media> {
    val out = ArrayList<Media>(n)
    for (m in list) { if (out.size >= n) break; if (seen.add(dupKey(m))) out.add(m) }
    return out
}

fun fmtN(n: Int): String = java.text.NumberFormat.getInstance(java.util.Locale("es", "MX")).format(n)

@Composable
fun Hero(vm: AppViewModel, candidates: List<Media>) {
    if (candidates.isEmpty()) return
    var idx by remember(candidates) { mutableIntStateOf(0) }
    LaunchedEffect(candidates) { while (true) { delay(9000); idx = (idx + 1) % candidates.size } }
    val m = candidates[idx.coerceIn(0, candidates.lastIndex)]
    var info by remember(m.key) { mutableStateOf<MovieInfo?>(null) }
    LaunchedEffect(m.key) { if (m.kind == Kind.MOVIE) info = vm.detailMovie(m) }
    val back = info?.backdrop ?: m.backdrop
    val plot = info?.plot ?: m.plot
    val phone = LocalPhone.current
    val year = info?.year ?: m.year
    val thisYear = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString() }
    // Como f.apk: tarjeta con márgenes laterales y esquinas redondeadas
    val shape = RoundedCornerShape(20.dp)
    // Altura como f.apk: ~55 % de la pantalla (45 % en TV) para que asomen las filas de abajo
    val screenH = LocalConfiguration.current.screenHeightDp
    Box(Modifier.fillMaxWidth().padding(horizontal = if (phone) 12.dp else 48.dp).height((screenH * (if (phone) 0.55f else 0.45f)).dp).clip(shape).background(Pal.bg)) {
        Crossfade(back ?: m.poster, animationSpec = androidx.compose.animation.core.tween(500), label = "hero") { img ->
            Thumb(img, if (back == null) 500 else 1280, if (back == null) 750 else 720, Modifier.fillMaxSize().padding(start = if (back == null && !phone) 380.dp else 0.dp))
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Pal.bg, Pal.bg.copy(alpha = 0.82f), Color.Transparent), endX = if (phone) 800f else 1700f)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x990D0D0F), 0.2f to Color.Transparent, 0.45f to Color.Transparent, 1f to Pal.bg)))
        Column(Modifier.align(Alignment.BottomStart).padding(start = Dim.pad, end = Dim.pad, bottom = if (phone) 30.dp else 38.dp).widthIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(if (phone) 5.dp else 9.dp)) {
            Text(cleanTitle(m.name), fontSize = if (phone) 24.sp else 40.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = if (phone) 28.sp else 46.sp)
            val rating = info?.rating ?: m.rating
            val genreLabel = (info?.genre ?: m.genre)?.split(",", "/")?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            // Meta en texto plano como f: "Serie · Drama · 2005" (un solo género)
            val kindLabel = if (m.kind == Kind.MOVIE) t("Película", "Movie") else t("Serie", "Series")
            val extraMeta = listOfNotNull(kindLabel, genreLabel, year).joinToString("  ·  ")
            Text(extraMeta, color = Pal.text.copy(alpha = 0.9f), fontSize = if (phone) 12.sp else 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!plot.isNullOrBlank()) Text(plot, color = Pal.text.copy(alpha = 0.85f), fontSize = if (phone) 12.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = if (phone) 16.sp else 21.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                Btn("▶  " + t("Ver ahora", "Watch now"), false, { vm.push(Route.Detail(m)) }, light = true)
                Btn("ⓘ  " + t("Más info", "More info"), false, { vm.push(Route.Detail(m)) }, pill = true)
            }
        }
        if (year == thisYear) Text("📅 " + t("Estreno ", "New ") + year, Modifier.align(Alignment.BottomEnd).padding(if (phone) 12.dp else 24.dp).border(1.dp, Pal.dim, RoundedCornerShape(50)).background(Color(0x99000000), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 7.dp),
            fontSize = 13.sp, fontWeight = FontWeight.Bold)
        if (candidates.size > 1) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            candidates.indices.forEach { i -> Box(Modifier.size(width = if (i == idx) 18.dp else 7.dp, height = 7.dp).background(if (i == idx) Pal.accent else Color(0x66FFFFFF), RoundedCornerShape(4.dp))) }
        }
    }
}

@Composable
fun MyChannels(vm: AppViewModel) {
    val list = remember(vm.favorites, vm.recentLive, vm.live) {
        val byId = vm.live.associateBy { it.id }
        (vm.recentLive.mapNotNull { byId[it] } + vm.live.filter { ("L" + it.id) in vm.favorites }).distinctBy { it.id }.take(24)
    }
    if (list.isEmpty()) return
    SectionTitle(t("Mis canales", "My channels"), list.size)
    ChannelStrip(vm, list)
}

@Composable
fun LoadingScreen(vm: AppViewModel) {
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "load")
    val a by inf.animateFloat(0.35f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
    Column(Modifier.fillMaxSize().padding(Dim.pad), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.graphicsLayer { alpha = a; scaleX = 0.9f + 0.1f * a; scaleY = 0.9f + 0.1f * a }) { Logo(if (LocalPhone.current) 40 else 56) }
        Spacer(Modifier.height(18.dp))
        Text(vm.loadMsg.ifBlank { t("Cargando…", "Loading…") }, color = Pal.dim, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(if (LocalPhone.current) 3 else 6) { Box(Modifier.size(width = Dim.posterW * 0.8f, height = Dim.posterH * 0.8f).graphicsLayer { alpha = a * 0.6f }.background(Pal.surface2, RoundedCornerShape(8.dp))) }
        }
    }
}

@Composable
fun RefreshStrip(vm: AppViewModel) {
    val ago = remember(vm.lastSync, vm.refreshing) {
        val d = System.currentTimeMillis() - vm.lastSync
        when { vm.lastSync == 0L -> ""; d < 3_600_000 -> "${(d / 60_000).coerceAtLeast(1)} min"; d < 86_400_000 -> "${d / 3_600_000} h"; else -> "${d / 86_400_000} d" }
    }
    Row(Modifier.padding(horizontal = Dim.pad, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Focusable({ vm.loadCatalog(force = true, silent = true) }, Modifier, RoundedCornerShape(50), Color(0xFF2B2B34), 1.04f, idleBorder = false) { _ ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                if (vm.refreshing) CircularProgressIndicator(Modifier.size(16.dp), color = Pal.text, strokeWidth = 2.dp)
                else androidx.compose.material3.Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp), tint = Pal.text)
                Spacer(Modifier.width(8.dp))
                Text(if (vm.refreshing) t("Actualizando…", "Updating…") else t("Actualizar listas", "Update lists"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        if (ago.isNotEmpty()) Text(t("Actualizado hace $ago", "Updated $ago ago"), color = Pal.dim, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun HomeScreen(vm: AppViewModel) {
    val feat = remember(vm.movies, vm.series) {
        val seen = HashSet<String>()
        val mv = vm.movies.sortedByDescending { it.added }
        val sr = vm.series.sortedByDescending { it.added }
        val heroes = takeNew(mv.filter { !it.poster.isNullOrBlank() }.take(40).sortedByDescending { it.rating }, 4, seen) +
            takeNew(sr.filter { !it.poster.isNullOrBlank() }.take(30).sortedByDescending { it.rating }, 2, seen)
        val top = takeNew(mv.take(80).sortedByDescending { it.rating }, 10, seen)
        val topSeries = takeNew(sr.take(80).sortedByDescending { it.rating }, 10, seen)
        val rm = takeNew(mv, 40, seen)
        val rs = takeNew(sr, 40, seen)
        listOf(heroes, top, topSeries, rm, rs)
    }
    val heroes = feat[0]; val top = feat[1]; val topSeries = feat[2]; val recentMovies = feat[3]; val recentSeries = feat[4]
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item { Hero(vm, heroes) }
        item { RefreshStrip(vm) }
        item { ContinueRow(vm) }
        item { MyChannels(vm) }
        item { MediaRow(vm, t("Mi lista", "My list"), vm.favMedia(), null) }
        if (!vm.kids) item { CollectionsRow(vm) }
        item { MediaRow(vm, t("Mejor valoradas del momento", "Top rated right now"), top, null, ranked = true) }
        item { MediaRow(vm, t("Series mejor valoradas del momento", "Top rated series right now"), topSeries, null, ranked = true) }
        item { MediaRow(vm, t("Películas recién agregadas", "Recently added movies"), recentMovies) }
        item { MediaRow(vm, t("Series recién agregadas", "Recently added series"), recentSeries) }
        items(vm.movieGroups.filter { it.kind == GroupKind.PLATFORM }.take(4)) { g -> MediaRow(vm, g.title, g.items, g.items.size, g.flag) }
        items(vm.movieGroups.filter { it.kind == GroupKind.GENRE }.take(4)) { g -> MediaRow(vm, g.title, g.items, g.items.size, g.flag) }
    }
}

/** Películas y Series: portada, filtros y filas por plataforma, país y género. */
@Composable
fun BrowseScreen(vm: AppViewModel, kind: Kind) {
    val isMovie = kind == Kind.MOVIE
    val all = if (isMovie) vm.movies else vm.series
    val groups = if (isMovie) vm.movieGroups else vm.seriesGroups
    val feat = remember(all) {
        val seen = HashSet<String>()
        val byAdded = all.sortedByDescending { it.added }
        val heroes = takeNew(byAdded.filter { !it.poster.isNullOrBlank() }.take(40).sortedByDescending { it.rating }, 5, seen)
        val topRated = takeNew(byAdded.take(80).sortedByDescending { it.rating }, 10, seen)
        val recent = takeNew(byAdded, 40, seen)
        listOf(heroes, topRated, recent)
    }
    val heroes = feat[0]; val topRated = feat[1]; val recent = feat[2]
    val pf = groups.filter { it.kind == GroupKind.PLATFORM }
    val ct = groups.filter { it.kind == GroupKind.COUNTRY }
    val gn = groups.filter { it.kind == GroupKind.GENRE }
    val unit = if (isMovie) t("películas", "movies") else t("series", "series")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item { Hero(vm, heroes) }
        item {
            Row(Modifier.padding(horizontal = Dim.pad, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Btn("🔍  " + t("Filtros y búsqueda", "Filters & search"), false, { vm.push(Route.Explore(kind)) }, pill = true)
                RefreshMini(vm)
            }
        }
        if (ct.isNotEmpty()) item { GroupTiles(vm, t("Países", "Countries"), ct, unit) }
        if (gn.isNotEmpty()) item { GroupTiles(vm, t("Géneros", "Genres"), gn, unit) }
        item { MediaRow(vm, t("Recién agregadas", "Recently added"), recent) }
        item { MediaRow(vm, t("Lo más visto", "Most watched"), topRated, null, ranked = true) }
        items(pf.take(8)) { g -> MediaRow(vm, g.title, g.items) }
        items(ct.take(5)) { g -> MediaRow(vm, g.title, g.items, g.items.size, g.flag) }
        items(gn.take(14)) { g -> MediaRow(vm, g.title, g.items) }
        if (groups.isEmpty()) item { Text(t("No hay categorías para mostrar.", "No categories to show."), Modifier.padding(Dim.pad), color = Pal.dim) }
    }
}

@Composable
fun RefreshMini(vm: AppViewModel) {
    Focusable({ vm.loadCatalog(force = true, silent = true) }, Modifier, RoundedCornerShape(50), Color(0xFF2B2B34), 1.04f, idleBorder = false) { _ ->
        Row(Modifier.padding(horizontal = 14.dp, vertical = if (LocalPhone.current) 9.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (vm.refreshing) CircularProgressIndicator(Modifier.size(16.dp), color = Pal.text, strokeWidth = 2.dp)
            else androidx.compose.material3.Icon(Icons.Rounded.Refresh, "Actualizar", Modifier.size(18.dp), tint = Pal.text)
            if (!LocalPhone.current) { Spacer(Modifier.width(8.dp)); Text(if (vm.refreshing) t("Actualizando…", "Updating…") else t("Actualizar", "Update"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

private class Brand(val c1: Color, val c2: Color, val fg: Color)
private fun brandOf(g: Group): Brand = when (g.key) {
    "p:netflix" -> Brand(Color.White, Color(0xFFEDEDED), Color(0xFFE50914))
    "p:prime" -> Brand(Color(0xFF1AA7FF), Color(0xFF0A62D6), Color.White)
    "p:max" -> Brand(Color.White, Color(0xFFEDEDED), Color.Black)
    "p:disney" -> Brand(Color(0xFF22C3D8), Color(0xFF0A4FA8), Color.White)
    "p:apple" -> Brand(Color(0xFF2E2E34), Color(0xFF0F0F12), Color.White)
    "p:hulu" -> Brand(Color(0xFF1CE783), Color(0xFF10A55F), Color.White)
    "p:paramount" -> Brand(Color(0xFF0A5BFF), Color(0xFF062463), Color.White)
    "p:crunchy" -> Brand(Color.White, Color(0xFFEDEDED), Color(0xFFF47521))
    "p:star" -> Brand(Color(0xFF3B3FD8), Color(0xFF14164F), Color.White)
    "p:peacock" -> Brand(Color(0xFF111111), Color(0xFF000000), Color.White)
    "p:vix" -> Brand(Color(0xFFFF7A00), Color(0xFFB34700), Color.White)
    else -> Brand(Color(0xFF3A3A46), Color(0xFF16161B), Color.White)
}
private val genrePal = listOf(0xFF4F5B6E to 0xFF1F2530, 0xFF9C5E16 to 0xFF452808, 0xFF8E2C6E to 0xFF3C0F30, 0xFFA52C92 to 0xFF48103F, 0xFF1F928C to 0xFF0A3E40,
    0xFF1D8A86 to 0xFF0A383A, 0xFFB52B3B to 0xFF4A0E16, 0xFF2B5FAE to 0xFF0E2650, 0xFF5E41AE to 0xFF241650, 0xFF3F8C3A to 0xFF163814)
private val genreIdx = mapOf("accion" to 3, "aventura" to 7, "comedia" to 1, "crimen" to 6, "drama" to 0, "fantasia" to 9, "misterio" to 8, "romance" to 4, "suspenso" to 2, "terror" to 5)
private val genreEmoji = mapOf("accion" to "💥", "aventura" to "🧭", "animacion" to "🎨", "comedia" to "🎭", "crimen" to "🕵️", "documental" to "🎥", "drama" to "🎭", "familia" to "👨‍👩‍👧",
    "fantasia" to "✨", "historia" to "📜", "terror" to "👻", "musica" to "🎵", "misterio" to "🔍", "romance" to "💍", "ciencia ficcion" to "🚀", "suspenso" to "🔪",
    "guerra" to "🪖", "western" to "🤠", "novelas" to "💔", "anime" to "🌸", "navidad" to "🎄", "estrenos" to "🆕")

@Composable
fun GroupTiles(vm: AppViewModel, title: String, groups: List<Group>, unit: String) {
    SectionTitle(title, groups.size)
    val phone = LocalPhone.current
    LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad), horizontalArrangement = Arrangement.spacedBy(if (phone) 10.dp else 14.dp)) {
        items(groups, key = { it.key }) { g ->
            val open = { vm.push(Route.Explore(g.items.firstOrNull()?.kind ?: Kind.MOVIE, g)) }
            when (g.kind) {
                GroupKind.PLATFORM -> {
                    val b = brandOf(g)
                    Column(Modifier.width(if (phone) 128.dp else 184.dp)) {
                        Focusable(open, Modifier.fillMaxWidth().height(if (phone) 72.dp else 102.dp), RoundedCornerShape(14.dp), Color.Transparent, 1.05f, idleBorder = false) { _ ->
                            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(b.c1, b.c2))))
                            Text(g.title.substringBefore(" /"), Modifier.align(Alignment.Center).padding(8.dp), color = b.fg, fontWeight = FontWeight.ExtraBold, fontSize = if (phone) 16.sp else 22.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, lineHeight = if (phone) 18.sp else 25.sp)
                        }
                        Row(Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(g.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text(fmtN(g.items.size), color = Pal.dim, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }
                }
                GroupKind.COUNTRY -> {
                    val cover = remember(g.key) { g.items.firstOrNull { !it.backdrop.isNullOrBlank() || !it.poster.isNullOrBlank() }?.let { it.backdrop ?: it.poster } }
                    Column(Modifier.width(if (phone) 144.dp else 196.dp)) {
                        Focusable(open, Modifier.fillMaxWidth().height(if (phone) 80.dp else 108.dp), RoundedCornerShape(14.dp), Pal.surface, 1.05f, idleBorder = false) { _ ->
                            if (cover != null) Thumb(cover, 500, 281, Modifier.fillMaxSize())
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color(0x99000000)))))
                            Text(g.flag ?: "🏳️", Modifier.align(Alignment.TopStart).padding(8.dp).background(Color(0x99000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp), fontSize = if (phone) 16.sp else 20.sp)
                        }
                        Row(Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(g.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Text(fmtN(g.items.size), color = Pal.dim, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }
                }
                GroupKind.GENRE -> {
                    val gk = g.key.removePrefix("g:")
                    val (c1, c2) = genrePal[(genreIdx[gk] ?: (Math.abs(gk.hashCode()) % genrePal.size))]
                    val tint = Color(c1.toInt())
                    val gShape = RoundedCornerShape(16.dp)
                    Focusable(open, Modifier.width(if (phone) 150.dp else 214.dp).height(if (phone) 78.dp else 104.dp), gShape, Color(0xFF15151A), 1.05f, idleBorder = false) { f ->
                        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = if (f) 0.55f else 0.38f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, 0f), radius = 520f)))
                        Box(Modifier.fillMaxSize().border(1.dp, Color(0x1AFFFFFF), gShape))
                        Text(g.title.take(1).uppercase(), Modifier.align(Alignment.BottomEnd).offset(x = 8.dp, y = 14.dp), color = tint.copy(alpha = 0.22f), fontSize = if (phone) 64.sp else 92.sp, fontWeight = FontWeight.Black)
                        Column(Modifier.align(Alignment.CenterStart).padding(horizontal = if (phone) 14.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(g.title, fontWeight = FontWeight.Bold, fontSize = if (phone) 16.sp else 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
                            Text("${fmtN(g.items.size)} $unit".uppercase(), color = Color(0x99FFFFFF), fontSize = if (phone) 10.sp else 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryPicker(vm: AppViewModel, groups: List<Group>, onClose: () -> Unit) {
    val fr = remember { FocusRequester() }
    LaunchedEffect(groups) {
        if (groups.isNotEmpty()) {
            withFrameNanos { }
            runCatching { fr.requestFocus() }
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(Modifier.background(Pal.surface, RoundedCornerShape(16.dp)).border(1.dp, Pal.line, RoundedCornerShape(16.dp)).padding(20.dp).heightIn(max = 420.dp)) {
            Text(t("Categorías", "Categories"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(groups, key = { it.key }) { g ->
                    val mod = if (groups.firstOrNull()?.key == g.key) Modifier.fillMaxWidth().focusRequester(fr) else Modifier.fillMaxWidth()
                    Focusable({ onClose(); vm.push(Route.Explore(g.items.firstOrNull()?.kind ?: Kind.MOVIE, g)) }, mod, RoundedCornerShape(10.dp), Pal.surface2, 1.02f) { _ ->
                        Row(Modifier.padding(12.dp)) {
                            Text((g.flag?.let { "$it " } ?: "") + g.title, Modifier.weight(1f)); Text("${g.items.size}", color = Pal.dim)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GridScreen(vm: AppViewModel, title: String, items0: List<Media>) {
    // se limpia y ordena en segundo plano para no congelar la pantalla con géneros de miles de títulos
    val items by produceState(emptyList<Media>(), items0) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { items0.uniq() } }
    val fr = remember { FocusRequester() }
    LaunchedEffect(items.isNotEmpty()) {
        if (items.isNotEmpty()) {
            withFrameNanos { }
            runCatching { fr.requestFocus() }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = Dim.pad)) {
        val ph = LocalPhone.current
        Spacer(Modifier.height(if (ph) 16.dp else 28.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontSize = if (ph) 22.sp else 32.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(fmtN(items.size), color = Pal.dim, fontSize = if (ph) 13.sp else 17.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(if (ph) 10.dp else 18.dp))
        if (items.isEmpty()) SkeletonGrid(Modifier.weight(1f))
        LazyVerticalGrid(GridCells.Adaptive(if (ph) 108.dp else 150.dp), horizontalArrangement = Arrangement.spacedBy(if (ph) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 16.dp), contentPadding = PaddingValues(bottom = 96.dp, top = 6.dp, start = 4.dp, end = 4.dp)) {
            items(items.size, key = { items[it].key }) { i ->
                val m = items[i]
                Poster(m, { vm.push(Route.Detail(m)) }, modifier = if (i == 0) Modifier.focusRequester(fr) else Modifier, progress = vm.progress[m.key]?.fraction ?: 0f, watched = m.key in vm.watched, fill = true)
            }
        }
    }
}

// ---------- estructura general ----------
@Composable
fun MainShell(vm: AppViewModel) {
    val s = vm.settings
    val classic = s.theme == "classic"
    var exitAsk by remember { mutableStateOf(false) }
    var adultPin by remember { mutableStateOf(false) }
    var adultErr by remember { mutableStateOf<String?>(null) }
    var adultOk by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30 * 60_000L); if (vm.stack.none { it is Route.Player }) vm.loadCatalog(force = true, silent = true, quiet = true) } }
    val pctx = coil3.compose.LocalPlatformContext.current
    LaunchedEffect(vm.ready) {
        if (vm.ready) {
            prefetch(pctx, vm.movies.sortedByDescending { it.added }.take(40).map { it.poster } + vm.series.sortedByDescending { it.added }.take(30).map { it.poster }, 342, 513)
            prefetch(pctx, vm.live.take(60).map { it.icon }, 120, 120)
        }
    }
    LaunchedEffect(vm.toast) { if (vm.toast != null) { kotlinx.coroutines.delay(4500); vm.toast = null } }
    LaunchedEffect(vm.section) { if (vm.section != Section.ADULT) adultOk = false }
    LaunchedEffect(vm.profile?.id, vm.settings.adultEnabled) { if (!vm.adultVisible) adultOk = false }
    val wrongPin = t("PIN incorrecto", "Wrong PIN")

    BackHandler(enabled = vm.stack.isEmpty()) {
        if (vm.section != Section.HOME) { vm.section = Section.HOME; adultOk = false } else exitAsk = true
    }
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    val top = vm.stack.lastOrNull()
    val navScope = rememberCoroutineScope()
    val imeUp = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    Box(Modifier.fillMaxSize().onFocusChanged { FocusNav.anyFocus = it.hasFocus }.focusGroup().onKeyEvent { e: androidx.compose.ui.input.key.KeyEvent ->
        val dir = when (e.key) { androidx.compose.ui.input.key.Key.DirectionUp -> 0; androidx.compose.ui.input.key.Key.DirectionDown -> 1; androidx.compose.ui.input.key.Key.DirectionLeft -> 2; androidx.compose.ui.input.key.Key.DirectionRight -> 3; else -> -1 }
        if (dir < 0) false
        else if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) true
        else {
            val before = FocusNav.anyFocus
            val src = FocusNav.last; val srcFr = FocusNav.lastFr
            fm.moveFocus(when (dir) { 0 -> androidx.compose.ui.focus.FocusDirection.Up; 1 -> androidx.compose.ui.focus.FocusDirection.Down; 2 -> androidx.compose.ui.focus.FocusDirection.Left; else -> androidx.compose.ui.focus.FocusDirection.Right })
            if (before) navScope.launch {
                delay(90)
                if (!FocusNav.anyFocus && !imeUp) FocusNav.pick(dir)?.let { runCatching { it.fr.requestFocus() } }
                else if ((dir == 2 || dir == 3) && top == null && src != null && srcFr != null) {
                    // izquierda/derecha en una fila no debe saltar a la barra superior
                    val dst = FocusNav.last
                    if (dst != null && dst.bottom <= 90f && src.top > 90f) runCatching { srcFr.requestFocus() }
                }
            }
            true
        }
    }) {
        androidx.compose.runtime.CompositionLocalProvider(LocalFocusOk provides (top == null)) { Column(Modifier.fillMaxSize().then(if (top != null) Modifier.focusProperties { canFocus = false } else Modifier)) {
            if (!classic || vm.section != Section.HOME) TopBar(vm, classic, onSection = { sec ->
                if (sec == Section.ADULT && !adultOk) adultPin = true else vm.section = sec
            })
            Box(Modifier.weight(1f)) {
                if (!vm.ready) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (vm.error != null) { Text(vm.error!!, color = Pal.dim); Spacer(Modifier.height(10.dp)); Btn(t("Reintentar", "Retry"), true, { vm.loadCatalog() }) }
                        else LoadingScreen(vm)
                    }
                } else Crossfade(vm.section, animationSpec = androidx.compose.animation.core.tween(220), label = "sec") { sec -> when (sec) {
                    Section.HOME -> if (classic) ClassicHome(vm, onSection = { sec -> if (sec == Section.ADULT && !adultOk) adultPin = true else vm.section = sec }) else HomeScreen(vm)
                    Section.LIVE -> LiveScreen(vm)
                    Section.SPORTS -> SportsScreen(vm)
                    Section.MOVIES -> BrowseScreen(vm, Kind.MOVIE)
                    Section.SERIES -> BrowseScreen(vm, Kind.SERIES)
                    Section.COLLECTIONS -> CollectionsScreen(vm)
                    Section.GAMES -> GamesScreen(vm)
                    Section.ADULT -> AdultScreen(vm)
                } }
            }
        } }
        when (top) {
            is Route.Detail -> Overlay(vm) { DetailScreen(vm, top.media) }
            is Route.Explore -> Overlay(vm) { ExploreScreen(vm, top.kind, top.pre) }
            is Route.Library -> Overlay(vm) { LibraryScreen(vm) }
            is Route.Guide -> Overlay(vm) { GuideScreen(vm) }
            is Route.M3u -> Overlay(vm) { M3uScreen(vm) }
            is Route.Multi -> MultiScreen(vm, top.chs, top.pool)
            is Route.Grid -> Overlay(vm) { GridScreen(vm, top.title, top.items) }
            is Route.Search -> Overlay(vm) { SearchScreen(vm, top.tab, top.q) }
            is Route.Settings -> Overlay(vm) { SettingsScreen(vm) }
            is Route.Collection -> Overlay(vm) { CollectionScreen(vm, top.col) }
            is Route.Game -> GameRoute(vm, top.id)
            is Route.Remote -> Overlay(vm) { RemoteScreen(vm) }
            is Route.Trailer -> Overlay(vm) { TrailerScreen(vm, top.key) }
            is Route.Player -> PlayerScreen(vm, top.req)
            null -> {}
        }
        // En TV/tablet las secciones van en pestañas arriba (como f.apk); el dock flotante queda solo para teléfono.
        if (!classic && LocalPhone.current && vm.ready && top !is Route.Player && top !is Route.Multi && top !is Route.Detail && top !is Route.Guide && top !is Route.Game && top !is Route.Collection && top !is Route.Trailer) {
            FloatingDock(vm, Modifier.align(Alignment.BottomCenter).padding(bottom = if (LocalPhone.current) 10.dp else 16.dp), onSection = { sec ->
                vm.stack.clear()
                if (sec == Section.ADULT && !adultOk) adultPin = true else vm.section = sec
            })
        }
    }
    vm.toast?.let { m -> Box(Modifier.fillMaxSize().padding(bottom = 36.dp), contentAlignment = Alignment.BottomCenter) { Text(m, Modifier.background(Color(0xEE222228), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 10.dp), color = Color.White, fontSize = 13.sp, maxLines = 2) } }
    if (exitAsk) ExitDialog(t("¿Deseas salir de la app?", "Leave the app?"), onStay = { exitAsk = false }, onExit = { vm.stage = Stage.PROFILES; exitAsk = false })
    var gateErr by remember { mutableStateOf<String?>(null) }
    if (vm.pinGate != null) PinDialog(t("PIN parental para abrir Ajustes", "Parental PIN to open Settings"), {
        if (!vm.unlockGate(it)) gateErr = wrongPin else gateErr = null
    }, { vm.pinGate = null; gateErr = null }, gateErr)
    if (adultPin) PinDialog(t("PIN para Adultos", "PIN for Adults"), {
        if (it == vm.settings.adultPin) { adultOk = true; adultPin = false; adultErr = null; vm.section = Section.ADULT } else adultErr = wrongPin
    }, { adultPin = false; adultErr = null }, adultErr)
}

@Composable
fun Overlay(vm: AppViewModel, content: @Composable () -> Unit) {
    BackHandler { vm.pop() }
    val enter = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, androidx.compose.animation.core.tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 36.dp.toPx() }.background(Brush.verticalGradient(listOf(Color(0xFF12141A), Pal.bg, Color(0xFF08090B)))).focusGroup()) { content() }
}

@Composable
fun ExitDialog(msg: String, onStay: () -> Unit, onExit: () -> Unit, stayLabel: String = t("Seguir viendo", "Keep watching"), exitLabel: String = t("Salir", "Exit"), backExits: Boolean = false) {
    androidx.compose.ui.window.Dialog(onDismissRequest = if (backExits) onExit else onStay) {
        val dShape = RoundedCornerShape(24.dp); val bShape = RoundedCornerShape(16.dp)
        Column(Modifier.background(Pal.metal(Color(0xFF181A20)), dShape).border(1.dp, Pal.rim, dShape).padding(horizontal = 40.dp, vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(26.dp)) {
            Text(msg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Focusable(onStay, Modifier.width(250.dp).height(62.dp).border(2.5.dp, Color.White, bShape), bShape, Color(0xFF1C1D21), 1.03f, idleBorder = false) { _ ->
                    Text(stayLabel, Modifier.align(Alignment.Center), fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Focusable(onExit, Modifier.width(250.dp).height(62.dp), bShape, Color(0xFFE02222), 1.03f, idleBorder = false) { _ ->
                    Text(exitLabel, Modifier.align(Alignment.Center), fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun TopTab(label: String, selected: Boolean, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val fok = LocalFocusOk.current
    Column(Modifier.clip(RoundedCornerShape(8.dp)).background(if (f) Color(0x33FFFFFF) else Color.Transparent).onFocusChanged { f = it.isFocused }.trackFocus()
        .focusProperties { canFocus = fok }.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = if (selected || f) Pal.text else Pal.dim, fontWeight = if (selected) FontWeight.Black else FontWeight.Medium, fontSize = 15.sp, maxLines = 1)
        Box(Modifier.padding(top = 3.dp).height(3.dp).width(if (selected) 22.dp else 0.dp).background(Pal.accent, RoundedCornerShape(2.dp)))
    }
}

/** Pestaña en píldora gris azulada (activa) con aro rojo al enfocar, como la barra superior de f.apk en TV. */
@Composable
fun PillTab(label: String, selected: Boolean, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val fok = LocalFocusOk.current
    val shape = RoundedCornerShape(50)
    Box(Modifier.clip(shape).then(if (selected || f) Modifier.background(Pal.steel) else Modifier)
        .border(if (f) 2.dp else 0.dp, if (f) Pal.accent else Color.Transparent, shape)
        .onFocusChanged { f = it.isFocused }.trackFocus().focusProperties { canFocus = fok }.clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)) {
        Text(label, color = if (selected || f) Pal.text else Pal.dim, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 15.sp, maxLines = 1)
    }
}

@Composable
fun IconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Focusable(onClick, Modifier.size(40.dp), RoundedCornerShape(50), Color(0x22FFFFFF), 1.08f, idleBorder = false) { _ ->
        androidx.compose.material3.Icon(icon, desc, Modifier.align(Alignment.Center).size(22.dp), tint = Pal.text)
    }
}

@Composable
fun TopBar(vm: AppViewModel, classic: Boolean, onSection: (Section) -> Unit) {
    val phone = LocalPhone.current
    if (vm.menuOpen) MoreSections(vm, onSection, { vm.menuOpen = false }, profile = true)
    val secs = buildList {
        add(Section.HOME to t("Inicio", "Home")); add(Section.LIVE to t("TV en vivo", "Live TV")); if (!vm.kids) add(Section.SPORTS to t("Deportes", "Sports"))
        add(Section.MOVIES to t("Películas", "Movies")); add(Section.SERIES to t("Series", "Series"))
        if (!vm.kids) add(Section.COLLECTIONS to t("Colecciones", "Collections"))
        if (vm.adultVisible) add(Section.ADULT to "🔒 " + t("Adultos", "Adults"))
    }
    Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF0D0D0F), Color(0x000D0D0F)))).padding(horizontal = if (phone) 12.dp else 32.dp, vertical = if (phone) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (classic) {
            Btn("←", false, { vm.section = Section.HOME })
            Logo(if (phone) 18 else 20)
            Spacer(Modifier.width(if (phone) 2.dp else 12.dp))
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                items(secs) { (sec, label) -> TopTab(label, vm.section == sec, { onSection(sec) }) }
            }
            IconBtn(androidx.compose.material.icons.Icons.Rounded.Search, "Buscar") { vm.push(Route.Search(0)) }
            IconBtn(androidx.compose.material.icons.Icons.Rounded.Favorite, t("Mi lista", "My list")) { vm.push(Route.Library) }
            IconBtn(androidx.compose.material.icons.Icons.Rounded.Settings, "Ajustes") { vm.push(Route.Settings) }
            vm.profile?.let { p -> Focusable({ vm.stage = Stage.PROFILES }, Modifier.size(38.dp), androidx.compose.foundation.shape.CircleShape, Pal.bg, 1.08f, idleBorder = false) { _ -> Avatar(p.name, p.color, 38, p.avatar) } }
        } else {
            vm.profile?.let { p ->
                Focusable({ vm.menuOpen = true }, Modifier, RoundedCornerShape(50), Color(0x22FFFFFF), 1.06f, idleBorder = false) { _ ->
                    Row(Modifier.padding(start = 3.dp, end = 8.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.clip(androidx.compose.foundation.shape.CircleShape)) { Avatar(p.name, p.color, if (phone) 32 else 36, p.avatar) }
                        Text("▾", color = Pal.dim, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (!phone) {
                // TV/tablet: lupa + pestañas en píldora centradas, como f.apk
                IconBtn(androidx.compose.material.icons.Icons.Rounded.Search, "Buscar") { vm.push(Route.Search(0)) }
                secs.forEach { (sec, label) -> PillTab(label, vm.section == sec) { onSection(sec) } }
                PillTab(t("Mi lista", "My list"), vm.stack.lastOrNull() is Route.Library) { vm.push(Route.Library) }
                Spacer(Modifier.weight(1f))
            } else { IconBtn(androidx.compose.material.icons.Icons.Rounded.Search, "Buscar") { vm.push(Route.Search(0)) }; IconBtn(androidx.compose.material.icons.Icons.Rounded.Favorite, t("Mi lista", "My list")) { vm.push(Route.Library) } }
            Logo(if (phone) 20 else 24)
        }
    }
}

@Composable
fun FloatingDock(vm: AppViewModel, modifier: Modifier = Modifier, onSection: (Section) -> Unit) {
    val phone = LocalPhone.current
    var more by remember { mutableStateOf(false) }
    if (more) MoreSections(vm, onSection, { more = false })
    val items = buildList {
        add(Triple(Section.HOME, Icons.Rounded.Home, t("Inicio", "Home")))
        add(Triple(Section.LIVE, Icons.Rounded.LiveTv, t("TV en vivo", "Live TV")))
        if (!vm.kids) add(Triple(Section.SPORTS, Icons.Rounded.SportsSoccer, t("Deportes", "Sports")))
        add(Triple(Section.MOVIES, Icons.Rounded.Movie, t("Películas", "Movies")))
        add(Triple(Section.SERIES, Icons.Rounded.VideoLibrary, "Series"))
        if (vm.adultVisible) add(Triple(Section.ADULT, Icons.Rounded.Lock, t("Adultos", "Adults")))
    }
    LazyRow(
        modifier = modifier.padding(horizontal = 12.dp).background(Brush.verticalGradient(listOf(Color(0xF0232730), Color(0xF010121A))), RoundedCornerShape(50))
            .border(1.dp, Pal.rim, RoundedCornerShape(50))
            .padding(horizontal = if (phone) 6.dp else 10.dp, vertical = if (phone) 5.dp else 6.dp),
        horizontalArrangement = Arrangement.spacedBy(if (phone) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items) { (sec, icon, label) ->
            val on = vm.section == sec && vm.stack.lastOrNull() !is Route.Settings
            Focusable(
                { onSection(sec) },
                Modifier,
                RoundedCornerShape(50),
                if (on) Color(0xCC991B1B) else Color.Transparent,
                1.04f,
                idleBorder = false,
            ) { f ->
                Row(
                    Modifier.then(if (on) Modifier.border(1.5.dp, Pal.accent, RoundedCornerShape(50)) else Modifier)
                        .padding(horizontal = if (phone) 10.dp else 14.dp, vertical = if (phone) 7.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    androidx.compose.material3.Icon(icon, label, tint = if (on || f) Color.White else Pal.dim, modifier = Modifier.size(if (phone) 18.dp else 20.dp))
                    Text(label, color = if (on || f) Color.White else Pal.text, fontSize = if (phone) 12.sp else 13.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
        item {
            val inSettings = vm.stack.lastOrNull() is Route.Settings || vm.section == Section.COLLECTIONS || vm.section == Section.GAMES
            Focusable({ more = true }, Modifier, RoundedCornerShape(50), if (inSettings) Color(0xCC991B1B) else Color.Transparent, 1.04f, idleBorder = false) { f ->
                Row(
                    Modifier.then(if (inSettings) Modifier.border(1.5.dp, Pal.accent, RoundedCornerShape(50)) else Modifier)
                        .padding(horizontal = if (phone) 10.dp else 14.dp, vertical = if (phone) 7.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    androidx.compose.material3.Icon(Icons.Rounded.AddCircle, t("Más", "More"), tint = if (inSettings || f) Color.White else Pal.dim, modifier = Modifier.size(if (phone) 20.dp else 22.dp))
                    Text(t("Más", "More"), color = if (inSettings || f) Color.White else Pal.text, fontSize = if (phone) 12.sp else 13.5.sp, fontWeight = if (inSettings) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun ClassicHome(vm: AppViewModel, onSection: (Section) -> Unit) {
    val now = remember { Date() }
    val tiles = buildList {
        add(Triple(Section.LIVE, "📺  " + t("TV en vivo", "Live TV"), vm.live.size))
        if (!vm.kids) add(Triple(Section.SPORTS, "🏆  " + t("Deportes", "Sports"), vm.sportsLive.size))
        add(Triple(Section.MOVIES, "🎬  " + t("Películas", "Movies"), vm.movies.size))
        add(Triple(Section.SERIES, "🎞  " + t("Series", "Series"), vm.series.size))
        if (vm.adultVisible) add(Triple(Section.ADULT, "🔒  " + t("Adultos", "Adults"), vm.adultMovies.size + vm.adultSeries.size + vm.adultLive.size))
    }
    Column(Modifier.fillMaxSize().padding(Dim.pad2)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), fontSize = if (LocalPhone.current) 30.sp else 44.sp, fontWeight = FontWeight.Black)
                Text(SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(now), color = Pal.dim, fontSize = 16.sp)
            }
            Pill("🔍", false, { vm.push(Route.Search(0)) }); Spacer(Modifier.width(8.dp)); Pill("⚙", false, { vm.push(Route.Settings) })
            Spacer(Modifier.width(8.dp)); Pill(t("Perfiles", "Profiles"), false, { vm.stage = Stage.PROFILES }); if (!LocalPhone.current) { Spacer(Modifier.width(12.dp)); Logo(22) }
        }
        Spacer(Modifier.height(24.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.weight(1f)) {
            items(tiles) { (sec, label, n) ->
                Focusable({ onSection(sec) }, Modifier.width(if (LocalPhone.current) 150.dp else 210.dp).fillMaxHeight(0.7f), RoundedCornerShape(18.dp), Pal.surface2, 1.05f) { _ ->
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(6.dp)); Text("$n", color = Pal.dim, fontSize = 16.sp)
                    }
                }
            }
        }
        val a = vm.account
        Text(listOfNotNull(a?.status?.takeIf { it.isNotBlank() }?.let { t("Cuenta: $it", "Account: $it") },
            a?.expiry?.takeIf { it > 0 }?.let { t("Vence ", "Expires ") + SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(it * 1000)) },
            "v0.3.0").joinToString("  ·  "), color = Pal.dim, fontSize = 13.sp)
        Row(Modifier.padding(top = 8.dp)) { Pill(t("Cambiar a Premium", "Switch to Premium"), false, { vm.updateSettings { it.copy(theme = "premium") } }) }
    }
}

/** "Más secciones": Colecciones, Juegos, Controla tu TV y Ajustes (teléfono, y menú del perfil en TV). */
@Composable
fun MoreSections(vm: AppViewModel, onSection: (Section) -> Unit, onClose: () -> Unit, profile: Boolean = false) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().widthIn(max = 420.dp).background(Color(0xFF14171F), RoundedCornerShape(24.dp)).border(1.dp, Pal.line, RoundedCornerShape(24.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (profile) t("¿Qué quieres hacer?", "What do you want to do?") else t("Más secciones", "More sections"), fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
            val rows = buildList<Pair<String, () -> Unit>> {
                if (profile) add(t("Cambiar de perfil", "Switch profile") to { vm.stage = Stage.PROFILES })
                if (!vm.kids) { add("🗂  " + t("Colecciones", "Collections") to { vm.stack.clear(); onSection(Section.COLLECTIONS) }); }
                add("📡  " + t("Controla tu TV", "Control your TV") to { vm.push(Route.Remote) })
                add("⚙  " + t("Ajustes", "Settings") to { vm.stack.clear(); vm.push(Route.Settings) })
            }
            val fr = remember { androidx.compose.ui.focus.FocusRequester() }
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { fr.requestFocus() } }
            rows.forEachIndexed { i, (label, act) ->
                Focusable({ onClose(); act() }, if (i == 0) Modifier.fillMaxWidth().focusRequester(fr) else Modifier.fillMaxWidth(), RoundedCornerShape(14.dp), Color(0xFF222733), 1.02f) { _ ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold); Text("›", color = Pal.dim, fontSize = 20.sp)
                    }
                }
            }
            Btn(t("Cancelar", "Cancel"), false, onClose, Modifier.align(Alignment.End), pill = true)
        }
    }
}
