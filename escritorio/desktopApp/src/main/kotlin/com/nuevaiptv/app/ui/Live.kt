@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.nuevaiptv.app.ui

import androidx.compose.foundation.*
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Tarjeta con "ahora / después" de un canal (guía que entrega el servicio). */
@Composable
fun EpgCard(vm: AppViewModel, c: Live, epg: List<EpgItem>, compact: Boolean, modifier: Modifier = Modifier, zap: List<Live> = emptyList()) {
    var showPast by remember(c.id) { mutableStateOf(false) }
    Column(if (compact) modifier.background(Pal.surface, RoundedCornerShape(16.dp)).border(1.dp, Pal.line, RoundedCornerShape(16.dp)).padding(12.dp) else modifier.padding(start = 6.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(c.icon, 120, 120, Modifier.size(if (compact) 36.dp else 54.dp), ContentScale.Fit)
            Spacer(Modifier.width(10.dp)); Text(c.name, Modifier.weight(1f), fontSize = if (compact) 16.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
            if (compact) { Btn("▶", true, { vm.playLive(c, zap) }); Spacer(Modifier.width(6.dp)); Btn(if (("L" + c.id) in vm.favorites) "★" else "☆", false, { vm.toggleFav("L" + c.id) }) }
        }
        if (!compact && !LocalNarrow.current) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val w = minOf(maxWidth, (LocalConfiguration.current.screenHeightDp * 0.5f * 16f / 9f).dp)
                LivePreview(vm, c, Modifier.width(w).aspectRatio(16f / 9f)) { vm.playLive(c, zap) }
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(if (compact) 6.dp else 14.dp))
        val now by produceState(System.currentTimeMillis() / 1000) {
            while (true) {
                delay(30_000)
                value = System.currentTimeMillis() / 1000
            }
        }
        val cur = epg.firstOrNull { now in it.start until it.end }
        val upcoming = epg.filter { it.start >= (cur?.end ?: now) }.take(if (compact) 1 else 3)
        if (cur != null) {
            val rem = ((cur.end - now) / 60).coerceAtLeast(1)
            val frac = ((now - cur.start).toFloat() / (cur.end - cur.start).coerceAtLeast(1)).coerceIn(0f, 1f)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("● " + t("EN VIVO", "LIVE"), Modifier.background(Pal.accent, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("${hhmm(cur.start)} – ${hhmm(cur.end)}", Modifier.background(Pal.surface2, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp), color = Pal.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("$rem min", color = Pal.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            Text(cur.title, color = Pal.text, fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.Bold, lineHeight = if (compact) 19.sp else 22.sp, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Pal.line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(Pal.accent, RoundedCornerShape(50)))
            }
            if (!compact && cur.desc.isNotBlank()) Text(cur.desc, color = Pal.text.copy(alpha = 0.78f), fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        } else Text(t("Sin guía disponible", "No guide available"), color = Pal.dim, fontSize = 13.sp)
        if (upcoming.isNotEmpty()) {
            Box(Modifier.padding(top = if (compact) 6.dp else 10.dp, bottom = if (compact) 6.dp else 8.dp).fillMaxWidth().height(1.dp).background(Pal.line))
            if (!compact) Text(t("PRÓXIMOS HORARIOS", "UP NEXT"), color = Pal.dim, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, modifier = Modifier.padding(bottom = 6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                upcoming.forEach { u ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${hhmm(u.start)} – ${hhmm(u.end)}", Modifier.background(Pal.surface2, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp), color = Pal.gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        Text(u.title, Modifier.weight(1f), color = Pal.text.copy(alpha = 0.92f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (!compact) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("▶ " + t("Ver", "Watch"), true, { vm.playLive(c, zap) })
                Btn(if (("L" + c.id) in vm.favorites) "★" else "☆", false, { vm.toggleFav("L" + c.id) })
                if (c.archive) Btn("⏪ " + t("Programas anteriores", "Past programs"), false, { showPast = true })
            }
        }
    }
    if (showPast) PastDialog(vm, c) { showPast = false }
}

@Composable
fun PastDialog(vm: AppViewModel, c: Live, onClose: () -> Unit) {
    var list by remember(c.id) { mutableStateOf<List<EpgItem>?>(null) }
    val fr = remember { FocusRequester() }
    LaunchedEffect(c.id) { list = vm.pastEpg(c) }
    LaunchedEffect(list) {
        if (!list.isNullOrEmpty()) {
            withFrameNanos { }
            runCatching { fr.requestFocus() }
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).background(Pal.surface, RoundedCornerShape(16.dp)).padding(16.dp)) {
            Text(c.name + " · " + t("Programas anteriores", "Past programs"), color = Pal.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val l = list
            when {
                l == null -> Text(t("Cargando…", "Loading…"), color = Pal.dim)
                l.isEmpty() -> Text(t("Este canal no tiene programas anteriores disponibles.", "No past programs available for this channel."), color = Pal.dim)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(l.size) { i ->
                        val p = l[i]
                        val mod = if (i == 0) Modifier.fillMaxWidth().focusRequester(fr) else Modifier.fillMaxWidth()
                        Focusable({ onClose(); vm.playCatchup(c, p) }, mod, RoundedCornerShape(10.dp), Pal.bg, 1.0f) { _ ->
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                val day = java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(java.util.Date(p.start * 1000))
                                Text("$day ${hhmm(p.start)}–${hhmm(p.end)}", Modifier.background(Pal.surface2, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp), color = Pal.gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Spacer(Modifier.width(8.dp))
                                Text(p.title, Modifier.weight(1f), color = Pal.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Lista de canales. En TV/tablet: lista + panel de guía a la derecha. En teléfono: lista y, al tocar "ⓘ", la guía abajo. */
@Composable
fun ChannelPanel(vm: AppViewModel, channels: List<Live>, modifier: Modifier = Modifier, bigPreview: Boolean = false) {
    val narrow = LocalNarrow.current
    var sel by remember(channels) { mutableStateOf<Live?>(null) }
    var epg by remember { mutableStateOf<List<EpgItem>>(emptyList()) }
    val cache = remember { HashMap<String, List<EpgItem>>() }
    LaunchedEffect(sel) {
        val c = sel ?: return@LaunchedEffect
        epg = cache[c.id] ?: emptyList()
        if (cache[c.id] == null) { delay(if (narrow) 0 else 350); val r = vm.epg(c); cache[c.id] = r; epg = r }
    }
    val mosaic = vm.settings.liveView == "grid"
    val list: @Composable (Modifier) -> Unit = { mod ->
        if (mosaic) LazyVerticalGrid(GridCells.Adaptive(if (narrow) 104.dp else 132.dp), mod, contentPadding = PaddingValues(start = if (narrow) 10.dp else 16.dp, end = if (narrow) 10.dp else 12.dp, bottom = 96.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (channels.isEmpty()) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { Text(t("No hay canales aquí.", "No channels here."), color = Pal.dim, modifier = Modifier.padding(20.dp)) }
            items(channels.size, key = { channels[it].id }) { i ->
                val ch = channels[i]
                Focusable({ vm.playLive(ch, channels) }, Modifier.fillMaxWidth(), RoundedCornerShape(14.dp), Pal.surface, 1.05f, onFocus = { if (!narrow) sel = ch }) { _ ->
                    Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f), contentAlignment = Alignment.Center) {
                            Thumb(ch.icon, 200, 125, Modifier.fillMaxSize().padding(8.dp), ContentScale.Fit)
                            if (("L" + ch.id) in vm.favorites) Text("★", Modifier.align(Alignment.TopEnd).padding(4.dp), color = Pal.gold, fontSize = 13.sp)
                        }
                        Text(ch.name, Modifier.padding(top = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else LazyColumn(mod, contentPadding = PaddingValues(start = if (narrow) 10.dp else 16.dp, end = if (narrow) 10.dp else 12.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (channels.isEmpty()) item { Text(t("No hay canales aquí.", "No channels here."), color = Pal.dim, modifier = Modifier.padding(20.dp)) }
            items(channels, key = { it.id }) { ch ->
                Focusable({ vm.playLive(ch, channels) }, Modifier.fillMaxWidth(), RoundedCornerShape(10.dp), Pal.surface, 1.02f, onFocus = { if (!narrow) sel = ch }) { foc ->
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                            Thumb(ch.icon, 120, 120, Modifier.fillMaxSize().padding(2.dp), ContentScale.Fit)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(ch.name, Modifier.weight(1f).then(if (foc) Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 500, velocity = 45.dp) else Modifier), maxLines = 1, overflow = if (foc) TextOverflow.Clip else TextOverflow.Ellipsis, fontSize = 14.sp, lineHeight = 18.sp)
                        if (("L" + ch.id) in vm.favorites) Text("★", color = Pal.gold)
                        if (narrow) Text("ⓘ", Modifier.clickable { sel = ch }.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), color = Pal.dim, fontSize = 20.sp)
                    }
                }
            }
        }
    }
    if (narrow) {
        Column(modifier.fillMaxSize()) {
            list(Modifier.weight(1f).fillMaxWidth())
            sel?.let { EpgCard(vm, it, epg, true, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), channels) }
        }
    } else {
        Row(modifier.fillMaxSize()) {
            list(Modifier.weight(if (bigPreview) 0.5f else 1.4f).fillMaxHeight())
            val c = sel
            if (c == null) Column(Modifier.weight(1f).fillMaxHeight().padding(end = 24.dp, bottom = 96.dp).padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(t("Elige un canal", "Pick a channel"), color = Pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(t("Toca un canal para verlo aquí.", "Select a channel to preview it here."), color = Pal.dim, fontSize = 13.sp)
            } else EpgCard(vm, c, epg, false, Modifier.weight(if (bigPreview) 1f else 1f).fillMaxHeight().padding(end = 24.dp, bottom = 96.dp), channels)
        }
    }
}

private fun hhmm(sec: Long) = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(sec * 1000))

@Composable
private fun LiveCatPill(label: String, selected: Boolean, onClick: () -> Unit) {
    // Seleccionado = píldora gris azulada con aro rojo, como los chips de f.apk
    Focusable(onClick, Modifier, RoundedCornerShape(50), if (selected) Color(0x8C4A5575) else Pal.surface, 1.04f, idleBorder = true) { f ->
        Text(
            label,
            Modifier.then(if (selected) Modifier.border(1.dp, Pal.accent, RoundedCornerShape(50)) else Modifier)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            color = if (selected || f) Color.White else Pal.dim,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun LiveScreen(vm: AppViewModel) {
    var cat by remember { mutableStateOf("all") }
    val selFr = remember { androidx.compose.ui.focus.FocusRequester() }
    val counts = remember(vm.live) { vm.live.groupingBy { it.catId }.eachCount() }
    // "Nuevos": los canales con id más alto (los últimos que el servidor agregó).
    val newest = remember(vm.live) { vm.live.sortedByDescending { it.id.toLongOrNull() ?: 0L }.take(150) }
    // "Países": se detecta el prefijo del nombre del canal ("MX | Canal", "ES: Canal"); solo se muestran los que tienen 20+ canales.
    val byCountry = remember(vm.live) {
        val re = Regex("^\\W*([A-Za-z]{2})\\s*[|:\\-]")
        vm.live.mapNotNull { ch -> re.find(ch.name)?.groupValues?.get(1)?.uppercase()?.let { it to ch } }
            .groupBy({ it.first }, { it.second }).filter { it.value.size >= 20 }.toList().sortedByDescending { it.second.size }.take(10)
    }
    val list = remember(cat, vm.live, vm.favorites, vm.recentLive, vm.liveCounts, newest, byCountry) {
        when {
            cat == "all" -> vm.live
            cat == "fav" -> vm.live.filter { ("L" + it.id) in vm.favorites }
            cat == "recent" -> vm.recentLive.mapNotNull { id -> vm.live.firstOrNull { it.id == id } }
            cat == "top" -> { val lc = vm.liveCounts; val byId = vm.live.associateBy { it.id }; lc.entries.sortedByDescending { it.value }.mapNotNull { byId[it.key] } }
            cat == "new" -> newest
            cat.startsWith("cc:") -> byCountry.firstOrNull { "cc:" + it.first == cat }?.second ?: emptyList()
            else -> vm.live.filter { it.catId == cat }
        }
    }
    val narrow = LocalNarrow.current
    // Orden de categorías: primero las más comunes (México, español, deportes, noticias…), después el resto, y los países sueltos al final.
    val (common, others) = remember(vm.liveCats) {
        val rx = Regex("m[eé]x|\\bmx\\b|latino|espa[nñ]ol|spanish|deport|sport|noticia|news|infantil|kids|cine|pelicul|movie|serie|music|document|entreten|premium|\\bhd\\b|general", RegexOption.IGNORE_CASE)
        val (a, b) = vm.liveCats.partition { rx.containsMatchIn(it.name) }
        a.sortedBy { if (Regex("m[eé]x|\\bmx\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.name)) 0 else 1 } to b
    }
    if (!narrow) {
        // TV / tablet: categorías en una columna vertical a la izquierda (se recorre con arriba/abajo), canales y vista previa a la derecha.
        Row(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.width(200.dp).fillMaxHeight().padding(start = 20.dp).focusProperties { enter = { selFr } }.focusGroup(), contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item { CatItem("🔍  " + t("Buscar canal", "Search channel"), null, false) { vm.push(Route.Search(1)) } }
                item { CatItem("📅  " + t("Guía de programación", "TV guide"), null, false) { vm.push(Route.Guide) } }
                item { val grid = vm.settings.liveView == "grid"; CatItem(if (grid) "☰  " + t("Ver en lista", "List view") else "▦  " + t("Ver en mosaico", "Mosaic view"), null, false) { vm.updateSettings { it.copy(liveView = if (it.liveView == "grid") "list" else "grid") } } }
                item { Text(t("ATAJOS", "SHORTCUTS"), Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp), color = Pal.dim, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                item { CatItem(t("Todos", "All"), vm.live.size, cat == "all", if (cat == "all") selFr else null) { cat = "all" } }
                item { CatItem("★  " + t("Favoritos", "Favorites"), null, cat == "fav", if (cat == "fav") selFr else null) { cat = "fav" } }
                item { CatItem(t("Recién vistos", "Recently watched"), null, cat == "recent", if (cat == "recent") selFr else null) { cat = "recent" } }
                item { CatItem("🔥  " + t("Más vistos", "Most watched"), null, cat == "top", if (cat == "top") selFr else null) { cat = "top" } }
                item { CatItem(t("Nuevos", "New"), null, cat == "new", if (cat == "new") selFr else null) { cat = "new" } }
                item { Text(t("MÁS COMUNES", "MOST COMMON"), Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp), color = Pal.dim, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                items(common, key = { "c" + it.id }) { c -> CatItem(c.name, counts[c.id] ?: 0, cat == c.id, if (cat == c.id) selFr else null) { cat = c.id } }
                if (others.isNotEmpty()) item { Text(t("OTRAS CATEGORÍAS", "OTHER CATEGORIES"), Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp), color = Pal.dim, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                items(others, key = { "c" + it.id }) { c -> CatItem(c.name, counts[c.id] ?: 0, cat == c.id, if (cat == c.id) selFr else null) { cat = c.id } }
                if (byCountry.isNotEmpty()) item { Text(t("POR PAÍS (al final)", "BY COUNTRY (last)"), Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp), color = Pal.dim, fontSize = 11.sp, fontWeight = FontWeight.Black) }
                items(byCountry, key = { "cc" + it.first }) { (cc, l) -> CatItem("🌐  $cc", l.size, cat == "cc:$cc", if (cat == "cc:$cc") selFr else null) { cat = "cc:$cc" } }
            }
            ChannelPanel(vm, list, Modifier.weight(1f), bigPreview = true)
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        LazyRow(contentPadding = PaddingValues(horizontal = if (narrow) 10.dp else 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { LiveCatPill("🔍 " + t("Buscar", "Search"), false) { vm.push(Route.Search(1)) } }
            item { LiveCatPill("📅 " + t("Guía", "Guide"), false) { vm.push(Route.Guide) } }
            item { val grid = vm.settings.liveView == "grid"; LiveCatPill(if (grid) "☰ " + t("Lista", "List") else "▦ " + t("Mosaico", "Mosaic"), false) { vm.updateSettings { it.copy(liveView = if (it.liveView == "grid") "list" else "grid") } } }
            item { LiveCatPill(t("Todos", "All") + if (narrow) "" else " · ${vm.live.size}", cat == "all") { cat = "all" } }
            item { LiveCatPill("★ " + t("Favoritos", "Favorites"), cat == "fav") { cat = "fav" } }
            item { LiveCatPill(t("Recién vistos", "Recently watched"), cat == "recent") { cat = "recent" } }
            item { LiveCatPill("🔥 " + t("Más vistos", "Most watched"), cat == "top") { cat = "top" } }
            item { LiveCatPill(t("Nuevos", "New"), cat == "new") { cat = "new" } }
            items(byCountry, key = { "cc" + it.first }) { (cc, l) -> LiveCatPill("🌐 $cc · ${l.size}", cat == "cc:$cc") { cat = "cc:$cc" } }
            items(vm.liveCats, key = { it.id }) { c ->
                LiveCatPill(c.name + if (narrow) " ${counts[c.id] ?: 0}" else "", cat == c.id) { cat = c.id }
            }
        }
        ChannelPanel(vm, list, Modifier.weight(1f))
    }
}

@Composable
fun CatItem(label: String, count: Int?, selected: Boolean, fr: androidx.compose.ui.focus.FocusRequester? = null, onClick: () -> Unit) {
    Focusable(onClick, Modifier.fillMaxWidth(), RoundedCornerShape(3.dp), if (selected) Color(0x1FFFFFFF) else Color.Transparent, 1.0f, idleBorder = false, extFr = fr) { _ ->
        Row(Modifier.then(if (selected) Modifier.drawBehind { drawRect(Pal.accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)) } else Modifier).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, letterSpacing = 0.3.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            if (count != null) Text("$count", color = Pal.dim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SportCard(icon: String, label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val phone = LocalPhone.current
    Focusable(
        onClick,
        Modifier.width(if (phone) 82.dp else 96.dp).height(if (phone) 68.dp else 76.dp),
        RoundedCornerShape(14.dp),
        if (selected) Pal.surface2 else Pal.surface,
        1.04f,
        idleBorder = true,
    ) { _ ->
        Box(Modifier.fillMaxSize().padding(6.dp)) {
            if (count > 0) {
                Text("$count", Modifier.align(Alignment.TopEnd).background(if (selected) Pal.accent else Pal.bg, RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 1.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.align(Alignment.Center).padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(icon, fontSize = if (phone) 20.sp else 24.sp)
                Spacer(Modifier.height(3.dp))
                Text(label, color = if (selected) Pal.text else Pal.dim, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selected) {
                Box(Modifier.align(Alignment.BottomCenter).width(32.dp).height(3.dp).background(Pal.accent, RoundedCornerShape(2.dp)))
            }
        }
    }
}


@Composable
fun AdultScreen(vm: AppViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    val items = if (tab == 0) vm.adultMovies else vm.adultSeries
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(t("Películas", "Movies") + " ${vm.adultMovies.size}", tab == 0, { tab = 0 }); Pill(t("Series", "Series") + " ${vm.adultSeries.size}", tab == 1, { tab = 1 })
            Pill(t("Canales", "Channels") + " ${vm.adultLive.size}", tab == 2, { tab = 2 })
        }
        if (tab == 2) ChannelPanel(vm, vm.adultLive)
        else LazyVerticalGrid(GridCells.Adaptive(Dim.gridMin), Modifier.padding(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 30.dp)) {
            items(items.size, key = { items[it].key + it }) { i -> Poster(items[i], { vm.push(Route.Detail(items[i])) }) }
        }
    }
}

/** Búsqueda por sección: Todo, TV en vivo, Películas, Series, Deportes (y Adultos si está activado). */
@Composable
fun SearchScreen(vm: AppViewModel, startTab: Int, startQ: String = "") {
    var q by remember { mutableStateOf(startQ) }
    var tab by remember { mutableIntStateOf(startTab) }
    var res by remember { mutableStateOf(AppViewModel.SearchResult(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())) }
    LaunchedEffect(q) { delay(250); res = withContext(Dispatchers.Default) { vm.search(q) } }
    LaunchedEffect(q) { if (q.trim().length >= 3) { delay(1800); vm.rememberSearch(q.trim()) } }
    val colls = remember(q, vm.collections) { val k = q.trim().lowercase(); if (k.length < 3 || vm.kids) emptyList() else vm.collections.filter { it.title.lowercase().contains(k) }.take(10) }
    val tabs = buildList {
        add(0 to t("Todo", "All")); add(1 to t("TV en vivo", "Live TV")); add(2 to t("Películas", "Movies")); add(3 to t("Series", "Series")); add(4 to t("Deportes", "Sports"))
        if (vm.adultVisible) add(5 to t("Adultos", "Adults"))
    }
    fun count(i: Int) = when (i) { 0 -> res.live.size + res.movies.size + res.series.size; 1 -> res.live.size; 2 -> res.movies.size; 3 -> res.series.size; 4 -> res.sports.size; else -> res.adult.size }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val recs = remember(vm.movies, vm.series) {
        val m = vm.movies.take(300).sortedByDescending { it.rating }.take(10); val sr = vm.series.take(300).sortedByDescending { it.rating }.take(10)
        m.zip(sr).flatMap { listOf(it.first, it.second) } + m.drop(sr.size) + sr.drop(m.size)
    }
    val phone = LocalPhone.current
    val fieldRow: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(q, { q = it }, t("Títulos, actores, géneros…", "Titles, actors, genres…"), Modifier.weight(1f).androidx_focus(focus))
            
        }
    }
    val content: @Composable () -> Unit = {
        if (q.trim().length < 2) {
            Column {
                if (vm.recentSearches.isNotEmpty()) {
                    Row(Modifier.padding(start = Dim.pad2, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Búsquedas recientes", "Recent searches"), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, false)); Spacer(Modifier.width(12.dp))
                        Pill(t("Borrar", "Clear"), false, { vm.forgetSearches() })
                    }
                    LazyRow(Modifier.padding(bottom = 14.dp), contentPadding = PaddingValues(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vm.recentSearches.take(12)) { s -> Pill(s, false, { q = s }) }
                    }
                }
                Text(t("Recomendaciones según tus búsquedas", "Recommended for you"), Modifier.padding(start = Dim.pad2, bottom = 12.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.weight(1f)) { ResultGrid(vm, recs) }
            }
        } else when (tab) {
            0 -> LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
                if (res.live.isNotEmpty()) item { SectionTitle(t("TV en vivo", "Live TV"), res.live.size); ChannelStrip(vm, res.live) }
                if (colls.isNotEmpty()) item { SectionTitle(t("Colecciones", "Collections"), colls.size); LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(colls) { c -> Pill(c.title + " · " + c.items.size, false, { vm.push(Route.Collection(c)) }) } } }
                item { MediaRow(vm, t("Películas", "Movies"), res.movies) }
                item { MediaRow(vm, t("Series", "Series"), res.series) }
                if (res.movies.isEmpty() && res.series.isEmpty() && res.live.isEmpty()) item { Text(t("Sin resultados.", "No results."), Modifier.padding(Dim.pad2), color = Pal.dim) }
            }
            1 -> ChannelPanel(vm, res.live)
            4 -> ChannelPanel(vm, res.sports)
            2 -> ResultGrid(vm, res.movies)
            3 -> ResultGrid(vm, res.series)
            else -> ResultGrid(vm, res.adult)
        }
    }
    if (phone) Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        Box(Modifier.padding(horizontal = Dim.pad2)) { fieldRow() }
        LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad2, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs) { (i, label) -> Pill(label + if (q.length >= 2) " ${count(i)}" else "", tab == i, { tab = i }) }
        }
        Box(Modifier.weight(1f)) { content() }
    } else Row(Modifier.fillMaxSize().padding(top = 16.dp, start = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        Column(Modifier.weight(0.3f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            fieldRow()
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEach { (i, label) -> Pill(label + if (q.length >= 2) " ${count(i)}" else "", tab == i, { tab = i }) }
            }
        }
        Box(Modifier.weight(0.7f)) { content() }
    }
}

private fun Modifier.androidx_focus(r: androidx.compose.ui.focus.FocusRequester) = this.then(Modifier.focusRequester(r))

/** Micrófono: búsqueda por voz dentro de la app (ventana "Escuchando…" con el texto en vivo). Si el equipo no tiene reconocimiento propio usa el de Google. Funciona con el OK del control remoto. */
@Composable
fun VoiceBtn(vm: AppViewModel, onText: (String) -> Unit) { /* búsqueda por voz: no disponible en escritorio (se escribe con el teclado) */ }

@Composable
fun ChannelStrip(vm: AppViewModel, list: List<Live>) {
    LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(list.take(40), key = { it.id }) { ch ->
            Focusable({ vm.playLive(ch, list) }, Modifier.width(190.dp), RoundedCornerShape(10.dp), Pal.surface) { _ ->
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumb(ch.icon, 120, 120, Modifier.size(36.dp), ContentScale.Fit)
                    Spacer(Modifier.width(8.dp)); Text(ch.name, maxLines = 2, fontSize = 13.sp, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun ResultGrid(vm: AppViewModel, items: List<Media>) {
    if (items.isEmpty()) { Text(t("Sin resultados.", "No results."), Modifier.padding(Dim.pad2), color = Pal.dim); return }
    LazyVerticalGrid(GridCells.Adaptive(Dim.gridMin), Modifier.padding(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 30.dp)) {
        items(items.size, key = { items[it].key + it }) { i -> Poster(items[i], { vm.push(Route.Detail(items[i])) }, watched = items[i].key in vm.watched) }
    }
}
