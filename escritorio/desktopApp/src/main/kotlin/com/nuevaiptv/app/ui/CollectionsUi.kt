package com.nuevaiptv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.delay

@Composable
fun Coll.statsText(): String {
    val parts = listOfNotNull(
        if (movies > 0) "$movies " + (if (movies == 1) t("película", "movie") else t("películas", "movies")) else null,
        if (shows > 0) "$shows " + (if (shows == 1) t("serie", "series") else t("series", "series")) else null,
        years?.let { if (it.first == it.second) "${it.first}" else "${it.first}–${it.second}" })
    return parts.joinToString("  ·  ")
}

/** Fila "Colecciones" del Inicio: una carátula por saga o universo. */
@Composable
fun CollectionsRow(vm: AppViewModel) {
    val list = remember(vm.collections, vm.favorites) { vm.collections.sortedByDescending { ("K" + it.key) in vm.favorites }.take(24) }
    if (list.isEmpty()) return
    SectionTitle(t("Colecciones", "Collections"), vm.collections.size)
    LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(list.size, key = { list[it].key }) { i ->
            val c = list[i]
            Column(Modifier.width(Dim.posterW)) {
                Focusable({ vm.push(Route.Collection(c)) }, Modifier.fillMaxWidth().height(Dim.posterH), RoundedCornerShape(10.dp), Pal.surface, 1.06f, idleBorder = false) { _ ->
                    val m = remember(c.key) { c.items.firstOrNull { !it.poster.isNullOrBlank() } ?: c.items.first() }
                    Thumb(m.poster, 342, 513, Modifier.fillMaxSize())
                    if (m.poster.isNullOrBlank()) NoCover(m)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color(0xEE000000))))
                    Text(c.items.size.toString(), Modifier.align(Alignment.TopEnd).padding(6.dp).background(Color(0xCC000000), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(c.title, Modifier.align(Alignment.BottomStart).padding(10.dp), fontSize = if (LocalPhone.current) 13.sp else 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
                }
            }
        }
        item { Focusable({ vm.section = Section.COLLECTIONS }, Modifier.width(Dim.posterW).height(Dim.posterH), RoundedCornerShape(8.dp), Pal.surface) { _ ->
            Text(t("Ver todo", "See all") + " →", Modifier.align(Alignment.Center), color = Pal.dim, fontSize = 15.sp) } }
    }
}

/** Sección Colecciones: tarjetas grandes con la saga, sus carátulas y cuántos títulos tiene. */
@Composable
fun CollectionsScreen(vm: AppViewModel) {
    val ph = LocalPhone.current
    var onlyFav by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(2500); waiting = false }
    val all = vm.collections
    val shown = remember(all, onlyFav, vm.favorites) {
        val l = if (onlyFav) all.filter { ("K" + it.key) in vm.favorites } else all
        l.sortedByDescending { ("K" + it.key) in vm.favorites }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = Dim.pad, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(t("Colecciones", "Collections"), fontSize = if (ph) 24.sp else 32.sp, fontWeight = FontWeight.Black)
            Text("${all.size}", color = Pal.dim, fontSize = if (ph) 14.sp else 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Pill(t("Todas", "All"), !onlyFav, { onlyFav = false })
            Pill("★ " + t("Favoritas", "Favorites"), onlyFav, { onlyFav = true })
        }
        if (shown.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 70.dp, start = Dim.pad, end = Dim.pad), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when { onlyFav -> t("Aún no tienes colecciones favoritas", "No favorite collections yet"); waiting && vm.ready -> t("Armando tus colecciones…", "Building your collections…"); else -> t("No encontré sagas en tu catálogo", "No sagas found in your catalog") }, fontSize = if (ph) 18.sp else 22.sp, fontWeight = FontWeight.Bold)
                if (onlyFav) Text(t("Abre una colección y toca \"Favorito\".", "Open a collection and tap \"Favorite\"."), color = Pal.dim, fontSize = 15.sp)
            }
        } else LazyVerticalGrid(GridCells.Adaptive(if (ph) 300.dp else 400.dp), Modifier.weight(1f), contentPadding = PaddingValues(start = Dim.pad, end = Dim.pad, top = 6.dp, bottom = 110.dp),
            horizontalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 18.dp)) {
            items(shown.size, key = { shown[it].key }) { i -> CollectionCard(vm, shown[i]) }
        }
    }
}

@Composable
private fun CollectionCard(vm: AppViewModel, c: Coll) {
    val ph = LocalPhone.current
    val h = if (ph) 128.dp else 190.dp
    val posters = remember(c.key) { c.items.filter { !it.poster.isNullOrBlank() }.take(3) }
    val bg = remember(c.key) { posters.firstOrNull()?.poster }
    val fav = ("K" + c.key) in vm.favorites
    Focusable({ vm.push(Route.Collection(c)) }, Modifier.fillMaxWidth().height(h), RoundedCornerShape(16.dp), Color(0xFF14161B), 1.03f, idleBorder = false) { _ ->
        if (bg != null) Thumb(bg, 342, 513, Modifier.fillMaxSize(), alpha = 0.5f)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xE6101116), Color(0x99101116), Color(0x66101116)))))
        Row(Modifier.fillMaxSize().padding(if (ph) 12.dp else 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text((if (fav) "★ " else "") + c.title, fontSize = if (ph) 17.sp else 23.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = if (ph) 21.sp else 28.sp)
                Text(c.statsText(), color = Pal.text.copy(alpha = 0.78f), fontSize = if (ph) 12.sp else 14.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            // carátulas encimadas, la primera al frente
            val pw = if (ph) 62.dp else 92.dp; val step = if (ph) 38.dp else 56.dp
            Box(Modifier.width(pw + step * (posters.size - 1).coerceAtLeast(0)).fillMaxHeight()) {
                posters.forEachIndexed { i, m ->
                    Box(Modifier.align(Alignment.CenterStart).offset(x = step * (posters.size - 1 - i)).width(pw).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)).background(Pal.surface)) {
                        Thumb(m.poster, 185, 278, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

/** Una saga: fondo grande, datos, "Ver la primera", "Favorito" y los títulos en orden de estreno con su número. */
@Composable
fun CollectionScreen(vm: AppViewModel, c: Coll) {
    val ph = LocalPhone.current
    val fav = ("K" + c.key) in vm.favorites
    val cover = remember(c.key) { c.cover }
    var back by remember(c.key) { mutableStateOf<String?>(null) }
    LaunchedEffect(c.key) {
        back = c.items.firstOrNull { !it.backdrop.isNullOrBlank() }?.backdrop
        if (back == null) for (m in c.items.take(6)) { val b = runCatching { vm.tmdbInfo(m)?.backdrop }.getOrNull(); if (b != null) { back = b; break } }
    }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; runCatching { fr.requestFocus() } }
    val kind = when { c.movies > 0 && c.shows > 0 -> t("PELÍCULAS Y SERIES", "MOVIES & SERIES"); c.shows > 0 -> t("SERIES", "SERIES"); else -> t("PELÍCULAS", "MOVIES") }
    val noun = if (c.movies > 0 && c.shows > 0) t("películas y series", "movies and series") else if (c.shows > 0) t("series", "series") else t("películas", "movies")
    Box(Modifier.fillMaxSize()) {
        val img = back ?: cover?.poster
        Thumb(img, if (back != null) 1280 else 500, if (back != null) 720 else 750, Modifier.fillMaxSize().then(if (back == null && !ph) Modifier.padding(start = 420.dp) else Modifier), alpha = 0.95f)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xE6090A0D), Color(0x99090A0D), Color.Transparent))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 0.75f to Color(0xCC090A0D), 1f to Color(0xFF090A0D))))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = if (ph) 14.dp else 40.dp, end = 0.dp, top = if (ph) 14.dp else 28.dp, bottom = 40.dp)) {
            item {
                Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(if (ph) 6.dp else 10.dp)) {
                    Focusable({ vm.pop() }, Modifier.size(if (ph) 44.dp else 56.dp), CircleShape, Color(0x6615151A), 1.06f) { _ ->
                        Icon(Icons.Rounded.ArrowBackIosNew, t("Atrás", "Back"), Modifier.align(Alignment.Center).size(22.dp), tint = Color.White)
                    }
                    Spacer(Modifier.height(if (ph) 14.dp else 40.dp))
                    Text(kind, color = Color(0xFFFF5B5B), fontSize = if (ph) 12.sp else 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    Text(c.title, fontSize = if (ph) 28.sp else 52.sp, fontWeight = FontWeight.Black, lineHeight = if (ph) 32.sp else 58.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(c.statsText(), fontSize = if (ph) 15.sp else 20.sp, fontWeight = FontWeight.Bold)
                    Text(c.blurb ?: t("Todas las $noun que tenemos, en orden de estreno.", "All the $noun we have, in release order."), color = Pal.text.copy(alpha = 0.85f), fontSize = if (ph) 13.sp else 18.sp)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Btn("▶  " + t("Ver la primera", "Watch the first"), false, {
                            val f = c.items.first(); if (f.kind == Kind.MOVIE) vm.playMovie(f) else vm.push(Route.Detail(f))
                        }, Modifier.focusRequester(fr), light = true)
                        Btn((if (fav) "♥  " + t("En favoritos", "In favorites") else "♡  " + t("Favorito", "Favorite")), false, { vm.toggleFavColl(c) }, pill = true)
                    }
                    Spacer(Modifier.height(if (ph) 10.dp else 24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Películas y series en orden", "In release order"), fontSize = if (ph) 17.sp else 22.sp, fontWeight = FontWeight.Bold)
                        Text("  ·  ${c.items.size}", color = Pal.dim, fontSize = if (ph) 15.sp else 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                LazyRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(if (ph) 6.dp else 10.dp), contentPadding = PaddingValues(end = 40.dp)) {
                    itemsIndexed(c.items, key = { i, m -> m.key + i }) { i, m -> OrderedPoster(vm, i + 1, m) }
                }
            }
        }
    }
}

/** Número grande con contorno al lado de la carátula, con título y datos debajo (orden de la saga). */
@Composable
private fun OrderedPoster(vm: AppViewModel, rank: Int, m: Media) {
    val fs = if (LocalPhone.current) 110.sp else 150.sp
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.height(Dim.posterH), contentAlignment = Alignment.BottomCenter) {
            Text("$rank", style = androidx.compose.ui.text.TextStyle(fontSize = fs, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp,
                brush = Brush.verticalGradient(listOf(Color(0xFF3A3A42), Color(0xFF111114), Color(0xFF050506)))))
            Text("$rank", style = androidx.compose.ui.text.TextStyle(fontSize = fs, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp,
                brush = Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x66FFFFFF), Color(0x11FFFFFF))), drawStyle = Stroke(width = 5f, join = androidx.compose.ui.graphics.StrokeJoin.Round, cap = androidx.compose.ui.graphics.StrokeCap.Round)))
        }
        Poster(m, { vm.push(Route.Detail(m)) }, Modifier.offset(x = (-20).dp), progress = vm.progress[m.key]?.fraction ?: 0f, watched = m.key in vm.watched, showMeta = true)
    }
}
