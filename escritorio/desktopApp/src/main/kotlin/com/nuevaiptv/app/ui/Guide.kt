package com.nuevaiptv.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val gate = Semaphore(4)   // no se piden más de 4 canales a la vez al servidor
private val hm = SimpleDateFormat("HH:mm", Locale.getDefault())

/** Guía de programación en cuadrícula: canales a la izquierda, horas arriba, programas como bloques. Un programa futuro se puede marcar con recordatorio. */
@Composable
fun GuideScreen(vm: AppViewModel) {
    val phone = LocalPhone.current
    var cat by remember { mutableStateOf(if (vm.live.any { ("L" + it.id) in vm.favorites }) "fav" else "recent") }
    val channels = remember(cat, vm.live, vm.favorites, vm.recentLive) {
        when (cat) {
            "fav" -> vm.live.filter { ("L" + it.id) in vm.favorites }
            "recent" -> vm.recentLive.mapNotNull { id -> vm.live.firstOrNull { it.id == id } }
            else -> vm.live.filter { it.catId == cat }
        }.take(60)
    }
    val epg = remember { mutableStateMapOf<String, List<EpgItem>>() }
    var picked by remember { mutableStateOf<Pair<Live, EpgItem>?>(null) }
    val slotW = if (phone) 120.dp else 170.dp        // ancho de 30 minutos
    val nameW = if (phone) 96.dp else 190.dp
    val rowH = if (phone) 56.dp else 72.dp
    val slots = 8                                    // 4 horas
    val now = System.currentTimeMillis() / 1000
    val t0 = now - now % 1800                        // inicio de la ventana: la media hora actual
    val h = rememberScrollState(); val v = rememberScrollState()
    BackHandler { vm.pop() }
    Column(Modifier.fillMaxSize().background(Pal.bg).padding(top = if (phone) 8.dp else 20.dp)) {
        Row(Modifier.padding(horizontal = if (phone) 10.dp else 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("‹ " + t("Atrás", "Back"), onClick = { vm.pop() })
            Text(t("Guía de programación", "TV guide"), fontSize = if (phone) 18.sp else 26.sp, fontWeight = FontWeight.Black)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = if (phone) 10.dp else 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Pill("★ " + t("Favoritos", "Favorites"), cat == "fav", { cat = "fav" }) }
            item { Pill(t("Recién vistos", "Recent"), cat == "recent", { cat = "recent" }) }
            items(vm.liveCats, key = { it.id }) { c -> Pill(c.name, cat == c.id, { cat = c.id }) }
        }
        if (channels.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(t("Marca canales como favoritos o elige una categoría para ver su programación.", "Favorite some channels or pick a category to see their schedule."), color = Pal.dim, fontSize = 16.sp)
            }
        } else Column(Modifier.fillMaxSize().verticalScroll(v).padding(bottom = 24.dp)) {
            Row {
                // columna fija de canales
                Column(Modifier.width(nameW)) {
                    Spacer(Modifier.height(32.dp))
                    channels.forEach { ch ->
                        Focusable({ vm.playLive(ch, channels) }, Modifier.width(nameW).height(rowH).padding(2.dp), RoundedCornerShape(8.dp), Pal.surface, 1.0f, idleBorder = false) { _ ->
                            Text(ch.name, Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp), fontSize = if (phone) 11.sp else 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Box(Modifier.horizontalScroll(h)) {
                    Column {
                        Row(Modifier.height(32.dp)) {
                            for (i in 0 until slots) Text(hm.format(Date((t0 + i * 1800L) * 1000)), Modifier.width(slotW).padding(start = 8.dp, top = 6.dp), fontSize = 13.sp, color = Pal.dim, fontWeight = FontWeight.Bold)
                        }
                        channels.forEach { ch ->
                            val list = epg[ch.id]
                            LaunchedEffect(ch.id) { if (epg[ch.id] == null) epg[ch.id] = runCatching { gate.withPermit { vm.guideEpg(ch) } }.getOrDefault(emptyList()) }
                            Box(Modifier.height(rowH).width(slotW * slots)) {
                                if (list == null) Text(t("Cargando…", "Loading…"), Modifier.align(Alignment.CenterStart).padding(8.dp), color = Pal.dim, fontSize = 12.sp)
                                else if (list.isEmpty()) Text(t("Sin información de programación", "No schedule info"), Modifier.align(Alignment.CenterStart).padding(8.dp), color = Pal.dim, fontSize = 12.sp)
                                list?.filter { it.end > t0 && it.start < t0 + slots * 1800L }?.forEach { p ->
                                    val s = maxOf(p.start, t0); val e = minOf(p.end, t0 + slots * 1800L)
                                    val x = slotW * ((s - t0) / 1800f); val w = slotW * ((e - s) / 1800f)
                                    val live = p.start <= now && p.end > now
                                    val rem = vm.hasReminder(ch, p)
                                    Focusable({ picked = ch to p }, Modifier.offset(x = x).width(w).height(rowH).padding(2.dp), RoundedCornerShape(8.dp), if (live) Color(0xFF3A1216) else Pal.surface, 1.0f, idleBorder = false) { _ ->
                                        Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 8.dp)) {
                                            Text((if (rem) "⏰ " else "") + p.title, fontSize = if (phone) 12.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(hm.format(Date(p.start * 1000)) + " – " + hm.format(Date(p.end * 1000)), fontSize = 11.sp, color = Pal.dim, maxLines = 1)
                                        }
                                        if (live) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(((now - p.start).toFloat() / (p.end - p.start)).coerceIn(0f, 1f)).height(3.dp).background(Pal.accent))
                                    }
                                }
                            }
                        }
                    }
                    // línea roja de "ahora"
                    Box(Modifier.offset(x = slotW * ((now - t0) / 1800f)).width(2.dp).height(rowH * channels.size + 32.dp).background(Pal.accent.copy(alpha = 0.8f)))
                }
            }
        }
    }
    picked?.let { (ch, p) ->
        val live = p.start <= now && p.end > now
        val past = p.end <= now
        androidx.compose.ui.window.Dialog(onDismissRequest = { picked = null }) {
            Column(Modifier.background(Pal.surface, RoundedCornerShape(16.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(p.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(ch.name + " · " + hm.format(Date(p.start * 1000)) + " – " + hm.format(Date(p.end * 1000)), color = Pal.dim, fontSize = 13.sp)
                if (p.desc.isNotBlank()) Text(p.desc, fontSize = 14.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (live) Btn("▶ " + t("Ver ahora", "Watch now"), true, { picked = null; vm.playLive(ch, vm.live.filter { it.catId == ch.catId }.take(60).ifEmpty { listOf(ch) }) })
                    if (!live && !past) Btn(if (vm.hasReminder(ch, p)) "⏰ " + t("Quitar recordatorio", "Remove reminder") else "⏰ " + t("Recordarme", "Remind me"), true, { vm.toggleReminder(ch, p); picked = null })
                    Btn(t("Cerrar", "Close"), false, { picked = null })
                }
            }
        }
    }
}
