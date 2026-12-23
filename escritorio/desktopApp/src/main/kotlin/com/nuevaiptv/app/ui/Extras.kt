package com.nuevaiptv.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*

/** Lista M3U externa: grupos, búsqueda y reproducción. */
@Composable
fun M3uScreen(vm: AppViewModel) {
    var q by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("") }
    val all = vm.m3uList
    val groups = remember(all) { all.map { it.group }.filter { it.isNotBlank() }.distinct() }
    val shown = remember(all, q, group) {
        val w = Taxonomy.norm(q).split(" ").filter { it.isNotBlank() }
        all.filter { (group.isEmpty() || it.group == group) && (w.isEmpty() || Taxonomy.norm(it.name).let { n -> w.all { x -> n.contains(x) } }) }
    }
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        Row(Modifier.padding(horizontal = Dim.pad2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("‹ " + t("Atrás", "Back"), onClick = { vm.pop() })
            Text(t("Mi lista M3U", "My M3U list"), color = Pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("${all.size}", color = Pal.dim, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.padding(horizontal = Dim.pad2).fillMaxWidth().background(Pal.surface, RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 12.dp)) {
            if (q.isEmpty()) Text("🔍  " + t("Buscar canal", "Search channel"), color = Pal.dim, fontSize = 14.sp)
            BasicTextField(q, { q = it }, singleLine = true, textStyle = TextStyle(color = Pal.text, fontSize = 15.sp), cursorBrush = SolidColor(Pal.accent), modifier = Modifier.fillMaxWidth())
        }
        if (groups.isNotEmpty()) LazyRow(Modifier.padding(vertical = 8.dp), contentPadding = PaddingValues(horizontal = Dim.pad2), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Pill(t("Todos", "All"), group.isEmpty(), { group = "" }) }
            items(groups.size) { i -> Pill(groups[i], group == groups[i], { group = groups[i] }) }
        }
        vm.m3uMsg?.let { Text(it, Modifier.padding(Dim.pad2), color = Pal.dim) }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = Dim.pad2, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown.size, key = { shown[it].id }) { i ->
                val ch = shown[i]
                Focusable({ vm.playLive(ch, shown) }, Modifier.fillMaxWidth(), RoundedCornerShape(10.dp), Pal.surface, 1.01f) { _ ->
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Thumb(ch.icon, 120, 120, Modifier.size(36.dp), ContentScale.Fit)
                        Spacer(Modifier.width(12.dp))
                        Text(ch.name, Modifier.weight(1f), color = Pal.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

fun lowBuffer(vm: AppViewModel): VlcPlayer = VlcPlayer("Mozilla/5.0", 1500)

@Composable
fun MultiScreen(vm: AppViewModel, init: List<Live>, pool: List<Live>) {
    if (!Vlc.available) { NoVlc { vm.pop() }; return }
    var n by remember { mutableStateOf(if (init.size >= 4) 4 else 2) }
    val slots = remember { mutableStateListOf<Live>().apply { addAll(init) } }
    var audio by remember { mutableStateOf(0) }
    var changing by remember { mutableStateOf(-1) }
    val candidates = remember(pool) { pool.ifEmpty { vm.live } }
    // completa o recorta las ventanas según el modo elegido (2 o 4)
    LaunchedEffect(n) {
        var i = 0
        while (slots.size < n) { val c = candidates.getOrNull(i++) ?: break; if (slots.none { it.id == c.id }) slots.add(c) }
        while (slots.size > n) slots.removeAt(slots.lastIndex)
        if (audio >= slots.size) audio = 0
    }
    BackHandler { vm.pop() }
    val land = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
    @Composable fun cell(i: Int, m: Modifier) {
        val ch = slots.getOrNull(i) ?: return
        MultiCell(vm, ch, audio == i, m, { audio = i }, { changing = i })
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (n == 2) {
            if (land) Row(Modifier.fillMaxSize()) { cell(0, Modifier.weight(1f).fillMaxHeight()); cell(1, Modifier.weight(1f).fillMaxHeight()) }
            else Column(Modifier.fillMaxSize()) { cell(0, Modifier.weight(1f).fillMaxWidth()); cell(1, Modifier.weight(1f).fillMaxWidth()) }
        } else Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) { cell(0, Modifier.weight(1f).fillMaxHeight()); cell(1, Modifier.weight(1f).fillMaxHeight()) }
            Row(Modifier.weight(1f).fillMaxWidth()) { cell(2, Modifier.weight(1f).fillMaxHeight()); cell(3, Modifier.weight(1f).fillMaxHeight()) }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(if (n == 2) "▦ " + t("4 canales", "4 channels") else "▭ " + t("2 canales", "2 channels"), onClick = { n = if (n == 2) 4 else 2 })
            Pill("✕ " + t("Cerrar", "Close"), onClick = { vm.pop() })
        }
    }
    if (changing >= 0) {
        val idx = changing
        val opts = candidates.filter { c -> slots.none { it.id == c.id } }
        ChoiceDialog(t("Cambiar canal", "Change channel"), opts.map { it.name }, { i -> slots[idx] = opts[i]; changing = -1 }, { changing = -1 })
    }
}

@Composable
private fun MultiCell(vm: AppViewModel, ch: Live, hasAudio: Boolean, modifier: Modifier, onAudio: () -> Unit, onChange: () -> Unit) {
    val player = remember(ch.id) { lowBuffer(vm) }
    LaunchedEffect(ch.id) {
        val u = ch.url ?: vm.account?.liveUrl(ch.id) ?: return@LaunchedEffect
        player.open(u)
    }
    LaunchedEffect(hasAudio, ch.id) { player.volume = if (hasAudio) 100 else 0 }
    DisposableEffect(ch.id) { onDispose { player.release() } }
    Box(modifier.border(BorderStroke(if (hasAudio) 3.dp else 1.dp, if (hasAudio) Pal.accent else Pal.line)).clickable { onAudio() }) {
        VideoSurface(player, "fit")
        Text((if (hasAudio) "🔊 " else "🔈 ") + ch.name, Modifier.align(Alignment.TopStart).padding(8.dp).background(Color(0x99000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp), color = Color.White, fontSize = 12.sp, maxLines = 1)
        Pill("⇄", onClick = onChange, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp))
    }
}

/** Vista previa del canal (con sonido) antes de abrirlo en pantalla completa. */
@Composable
fun LivePreview(vm: AppViewModel, ch: Live, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val player = remember { lowBuffer(vm).apply { volume = 100 } }
    DisposableEffect(Unit) { onDispose { player.release() } }
    var ready = false
    val hidden = vm.stack.isNotEmpty()
    LaunchedEffect(ch.id, hidden) {
        player.mp.controls().stop()
        if (hidden) return@LaunchedEffect
        kotlinx.coroutines.delay(900)   // espera a que el foco se asiente para no pedir video de cada canal que se cruza
        val u = ch.url ?: vm.account?.liveUrl(ch.id) ?: return@LaunchedEffect
        player.open(u)
    }
    ready = player.frame != null
    Box(modifier.background(Color.Black).clickable { onOpen() }) {
        VideoSurface(player, "fit")
        if (!ready) Text(t("Cargando vista previa…", "Loading preview…"), Modifier.align(Alignment.Center), color = Pal.dim, fontSize = 12.sp)
        Text("▶ clic = " + t("pantalla completa", "full screen"), Modifier.align(Alignment.BottomEnd).padding(6.dp).background(Color(0x99000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp), color = Color.White, fontSize = 10.sp)
    }
}
