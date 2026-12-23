package com.nuevaiptv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.delay

private val panelShape = RoundedCornerShape(28.dp)

/** "Controla tu TV": en la TV muestra el código y los teléfonos conectados; en el teléfono conecta con la TV y se vuelve control remoto. */
@Composable
fun RemoteScreen(vm: AppViewModel) {
    val ph = LocalPhone.current
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1A1620), Color(0xFF08090C)), radius = 1800f)), contentAlignment = Alignment.Center) {
        Column(Modifier.then(if (ph) Modifier.fillMaxSize() else Modifier.widthIn(max = 880.dp).fillMaxWidth(0.82f).heightIn(max = 640.dp))
            .background(Color(0xFF111620), if (ph) RoundedCornerShape(0.dp) else panelShape).border(1.dp, Pal.line, if (ph) RoundedCornerShape(0.dp) else panelShape)
            .verticalScroll(rememberScrollState()).padding(if (ph) 18.dp else 34.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (vm.isTv) TvSide(vm) else PhoneSide(vm)
        }
    }
}

@Composable
private fun PanelHeader(title: String, onClose: () -> Unit, close: FocusRequester? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = if (LocalPhone.current) 22.sp else 30.sp, fontWeight = FontWeight.Black)
        Focusable(onClick = onClose, modifier = (if (close != null) Modifier.focusRequester(close) else Modifier).size(if (LocalPhone.current) 44.dp else 54.dp), shape = CircleShape, bg = Color(0x22FFFFFF), grow = 1.08f, idleBorder = false) { _ ->
            Text("✕", Modifier.align(Alignment.Center), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ----------------------------------------------------------------- lado TV
@Composable
private fun TvSide(vm: AppViewModel) {
    val close = remember { FocusRequester() }
    LaunchedEffect(Unit) { vm.newPairCode(); withFrameNanos { }; runCatching { close.requestFocus() } }
    DisposableEffect(Unit) { onDispose { vm.clearPairCode() } }
    var phones by remember { mutableIntStateOf(vm.pairedPhones) }
    var joined by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { delay(1000); if (vm.consumePaired()) { joined = true; phones = vm.pairedPhones; vm.newPairCode() } } }
    PanelHeader(t("Controla tu TV", "Control your TV"), { vm.pop() }, close)
    Text(t("Abre la app en tu teléfono con esta misma cuenta y esta TV aparece sola. Si usas otra cuenta, escribe este código en el teléfono:", "Open the app on your phone with this same account and this TV shows up by itself. With another account, type this code on your phone:"), color = Pal.dim, fontSize = 17.sp)
    if (!vm.hostRunning) {
        Text(t("El control desde el teléfono está apagado en esta TV.", "Phone control is turned off on this TV."), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Btn(t("Activar", "Turn on"), true, { vm.updateSettings { it.copy(remoteMode = 1) }; vm.newPairCode() })
    } else {
        val c = vm.hostCode
        Box(Modifier.fillMaxWidth().background(Color(0xFF0A0D13), RoundedCornerShape(20.dp)).border(1.dp, Pal.line, RoundedCornerShape(20.dp)).padding(vertical = 22.dp), contentAlignment = Alignment.Center) {
            Text(if (c.length == 6) c.substring(0, 3) + " " + c.substring(3) else "···", fontSize = 56.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp, color = Color.White)
        }
        Text(t("Esta TV: ", "This TV: ") + vm.tvName + (if (joined) "   ✓ " + t("Teléfono conectado", "Phone connected") else ""), color = if (joined) Pal.ok else Pal.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Btn(t("Nuevo código", "New code"), false, { vm.newPairCode() }, pill = true)
            if (phones > 0) Btn(t("Olvidar teléfonos", "Forget phones") + " ($phones)", false, { vm.forgetPhones(); phones = 0 }, pill = true)
            Btn(t("Apagar control remoto", "Turn off remote control"), false, { vm.updateSettings { it.copy(remoteMode = 0) } }, pill = true)
        }
        Text(t("Solo funciona dentro de tu red Wi-Fi. El código vale una vez y se cambia solo.", "Works only inside your Wi-Fi network. The code works once and changes by itself."), color = Pal.dim, fontSize = 13.sp)
    }
}

// ----------------------------------------------------------------- lado teléfono
@Composable
private fun PhoneSide(vm: AppViewModel) {
    val tv = vm.tv
    LaunchedEffect(Unit) { if (tv == null) vm.refreshTvs() }
    PanelHeader(if (tv == null) t("Conectar a la TV", "Connect to the TV") else t("Control remoto", "Remote control"), { vm.pop() })
    if (tv == null) Connect(vm) else Pad(vm, tv)
}

@Composable
private fun Connect(vm: AppViewModel) {
    var code by remember { mutableStateOf("") }
    val ph = LocalPhone.current
    Text(t("Abre la app en tu TV con esta misma cuenta y aparece abajo. Si no, escribe el código que te muestra.", "Open the app on your TV with this same account and it shows up below. If not, type the code it shows."), color = Pal.dim, fontSize = if (ph) 15.sp else 17.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Field(code, { code = it.filter { c -> c.isDigit() }.take(6) }, t("Código", "Code"), numeric = true, ime = androidx.compose.ui.text.input.ImeAction.Go, onGo = { vm.connectWithCode(code) }) }
        Btn(t("Conectar", "Connect"), true, { vm.connectWithCode(code) })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t("Tus TVs", "Your TVs"), Modifier.weight(1f), color = Pal.dim, fontSize = if (ph) 16.sp else 18.sp)
        Btn(if (vm.discovering) t("Buscando…", "Searching…") else t("Actualizar", "Refresh"), false, { vm.refreshTvs() }, pill = true)
    }
    val mine = vm.myFingerprint
    val list = vm.foundTvs
    if (list.isEmpty()) Text(if (vm.discovering) t("Buscando en tu red Wi-Fi…", "Looking on your Wi-Fi…") else t("Ninguna por ahora. Abre la app en tu TV con esta cuenta o escribe su código.", "None for now. Open the app on your TV with this account or type its code."), color = Pal.dim, fontSize = if (ph) 14.sp else 16.sp)
    val otherAcc = t("Esa TV usa otra cuenta. Escribe el código que muestra.", "That TV uses another account. Type the code it shows.")
    list.forEach { tvi ->
        val same = tvi.fp == mine
        Focusable({ if (same) vm.connectTv(tvi) else vm.remoteMsg = otherAcc }, Modifier.fillMaxWidth(), RoundedCornerShape(16.dp), Color(0xFF1B2130), 1.02f) { _ ->
            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("📺", fontSize = 26.sp); Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) { Text(tvi.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1); Text(tvi.ip + if (same) "  ·  " + t("tu cuenta", "your account") else "", color = Pal.dim, fontSize = 13.sp) }
                Text(if (same) t("Conectar", "Connect") else t("Con código", "With code"), color = if (same) Pal.ok else Pal.dim, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
    vm.remoteMsg?.let { Text(it, color = Color(0xFFF9A8A8), fontSize = 15.sp) }
}

@Composable
private fun Pad(vm: AppViewModel, tv: TvInfo) {
    val ph = LocalPhone.current
    LaunchedEffect(tv.ip) { while (true) { vm.sendTv("ping"); delay(5000) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("📺 " + tv.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(if (vm.tvOnline) "● " + t("Conectada", "Connected") + (if (vm.tvTitle.isNotBlank()) "  ·  " + vm.tvTitle else "") else "● " + t("Sin conexión", "Offline"), color = if (vm.tvOnline) Pal.ok else Color(0xFFF9A8A8), fontSize = 13.sp, maxLines = 1)
        }
        Btn(t("Desconectar", "Disconnect"), false, { vm.disconnectTv() }, pill = true)
    }
    val k = { c: String -> vm.sendTv("key $c") }
    val s = if (ph) 62.dp else 74.dp
    @Composable fun round(label: String, c: String, big: Boolean = false, tint: Color = Color(0xFF1F2638)) {
        Focusable({ k(c) }, Modifier.size(if (big) s + 14.dp else s), CircleShape, tint, 1.08f) { _ -> Text(label, Modifier.align(Alignment.Center), fontSize = if (big) 22.sp else 26.sp, fontWeight = FontWeight.Black) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        round("←", "back"); round("⌂", "home"); round("🔇", "mute"); round("−", "voldown"); round("+", "volup")
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        round("▲", "up")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { round("◀", "left"); round("OK", "ok", big = true, tint = Pal.accent); round("▶", "right") }
        round("▼", "down")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        round("⏮", "prev"); round("⏪", "rw"); round("⏯", "playpause"); round("⏩", "ff"); round("⏭", "next")
    }
    var q by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Field(q, { q = it }, t("Buscar en la TV", "Search on the TV"), ime = androidx.compose.ui.text.input.ImeAction.Search, onGo = { if (q.isNotBlank()) vm.sendTv("text $q") }) }
        Btn(t("Buscar", "Search"), true, { if (q.isNotBlank()) vm.sendTv("text $q") })
    }
    vm.remoteMsg?.let { Text(it, color = Color(0xFFF9A8A8), fontSize = 14.sp, textAlign = TextAlign.Start) }
}

/** Botón "Ver en la TV" de la ficha: solo aparece si el teléfono ya está conectado a una TV. */
@Composable
fun SendToTvButton(vm: AppViewModel, key: String, modifier: Modifier = Modifier) {
    val tv = vm.tv ?: return
    val sent = t("Enviado a ", "Sent to ") + tv.name
    Btn(t("Ver en la TV · ", "Watch on TV · ") + tv.name, false, { vm.sendTv("play $key"); vm.toast = sent }, modifier)
}
