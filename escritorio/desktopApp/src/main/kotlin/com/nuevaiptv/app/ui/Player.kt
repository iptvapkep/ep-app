package com.nuevaiptv.app.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(vm: AppViewModel, first: PlayReq) {
    if (!Vlc.available) { NoVlc { vm.pop() }; return }
    val s = vm.settings
    var req by remember { mutableStateOf(first) }
    var showUi by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var exitAsk by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf("") }
    var chPanel by remember { mutableStateOf(false) }
    var panelEpg by remember { mutableStateOf<List<EpgItem>>(emptyList()) }
    val ctxPhone = LocalPhone.current
    var hudIcon by remember { mutableStateOf("") }
    var hudVal by remember { mutableStateOf(0f) }
    var hudAt by remember { mutableStateOf(0L) }
    var hudTick by remember { mutableStateOf(0L) }
    LaunchedEffect(hudAt) { if (hudAt > 0) { hudTick = hudAt; kotlinx.coroutines.delay(900); if (hudTick == hudAt) hudIcon = "" } }
    var speed by remember { mutableFloatStateOf(1f) }
    var resize by remember { mutableStateOf(s.resize) }
    val scrMap = mapOf("fill" to t("Estirar", "Stretch"), "zoom" to "Zoom", "16:9" to "16:9", "4:3" to "4:3")
    val scrOrig = t("Original", "Original"); val scrPrefix = t("Pantalla: ", "Screen: ")
    val audioBad = t("Esa pista de audio no es compatible; se usa la original.", "That audio track is not supported; using the default.")
    val scrName = { r: String -> scrMap[r] ?: scrOrig }
    var tick by remember { mutableIntStateOf(0) }
    val failMsg = t("No se pudo reproducir. Revisa tu conexión o intenta otro.", "Could not play. Check your connection or try another.")

    var reconnecting by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var cancelNext by remember { mutableStateOf(false) }
    var prevCh by remember { mutableStateOf<Int?>(null) }
    var sleepMin by remember { mutableIntStateOf(0) }
    var attempts by remember { mutableIntStateOf(0) }
    var altFor by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf("") }
    var variant by remember { mutableIntStateOf(0) }
    val player = remember {
        val isLive = first.type == "live"
        val cache = if (isLive) (if (s.bufferMode == "max") 4000 else 1500) else (if (s.bufferMode == "max") 6000 else 3000)
        VlcPlayer("VLC/3.0.20 LibVLC/3.0.20", cache)
    }
    fun load(r: PlayReq) {
        errorMsg = null; attempts = 0
        player.open(r.url, r.startMs)
    }
    LaunchedEffect(req.url) { cancelNext = false; buffering = true; load(req) }
    DisposableEffect(player) {
        val l = object : PlayerListener {
            override fun onPlayingChanged(isPlaying: Boolean) { playing = isPlaying; if (isPlaying) { attempts = 0; reconnecting = false } }
            override fun onBuffering(b: Boolean) { buffering = b }
            override fun onError() {
                detail = "VLC"
                if (attempts < 4) {
                    attempts++; reconnecting = true
                    scope.launch {
                        delay(700L * attempts)
                        val pos = player.currentPosition
                        val acc = vm.account; val lch = req.live
                        val liveAlt = req.type == "live" && attempts == 2 && acc != null && lch != null && lch.url == null && altFor != lch.id
                        if (liveAlt) {
                            altFor = lch!!.id
                            req = req.copy(url = acc!!.liveUrl(lch.id, if (req.url.endsWith(".m3u8")) "ts" else "m3u8"))
                        } else if (req.type != "live" && attempts == 3 && (req.url.endsWith(".mkv", true) || req.url.endsWith(".mp4", true))) {
                            val alt = if (req.url.endsWith(".mkv", true)) req.url.dropLast(4) + ".mp4" else req.url.dropLast(4) + ".mkv"
                            req = req.copy(url = alt, startMs = pos)
                        } else player.retry(if (req.type == "live") 0 else pos)
                    }
                } else { reconnecting = false; errorMsg = failMsg }
            }
            override fun onEnded() {
                if (req.type == "episode") {
                    vm.report(req, player.duration, player.duration)
                    val n = req.epIndex + 1
                    if (s.autoNext && !cancelNext && n < req.episodes.size) {
                        val e = req.episodes[n]; val a = vm.account!!
                        req = req.copy(subtitle = "T${e.season} · E${e.num}  ${e.title}", url = a.episodeUrl(e.id, e.ext), startMs = 0, epIndex = n)
                    } else vm.pop()
                } else if (req.type == "movie") { vm.report(req, player.duration, player.duration); vm.pop() }
            }
        }
        player.addListener(l)
        onDispose {
            if (req.type != "live") vm.report(req, player.currentPosition, player.duration.takeIf { it > 0 } ?: 0)
            player.removeListener(l); player.release()
        }
    }
    // guardar el progreso cada 10 s
    LaunchedEffect(req.url) {
        while (true) {
            delay(10_000)
            if (req.type != "live" && player.isPlaying) vm.report(req, player.currentPosition, player.duration)
        }
    }
    // ---- controles propios: se muestran con un toque al centro / botón OK del control; flechas cambian canal o saltan 10 s ----
    var interact by remember { mutableIntStateOf(0) }
    var posMs by remember { mutableLongStateOf(0L) }
    var durMs by remember { mutableLongStateOf(0L) }
    var flash by remember { mutableStateOf("") }
    val rootFr = remember { androidx.compose.ui.focus.FocusRequester() }
    val playFr = remember { androidx.compose.ui.focus.FocusRequester() }
    val uiVisible = !vm.inPip && !chPanel && (showUi || !playing || errorMsg != null)
    val isLive = req.type == "live"
    LaunchedEffect(showUi, playing, interact) { if (showUi && playing) { delay(4500); showUi = false } }
    LaunchedEffect(uiVisible, errorMsg) {
        delay(60)
        runCatching { if (uiVisible && errorMsg == null) playFr.requestFocus() else if (!uiVisible && !chPanel) rootFr.requestFocus() }
    }
    LaunchedEffect(chPanel, req.live?.id) {
        if (chPanel) {
            val c = req.live
            panelEpg = if (c == null) emptyList() else runCatching { vm.epg(c) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(uiVisible, req.url) { while (true) { posMs = player.currentPosition; durMs = player.duration.coerceAtLeast(0); delay(if (uiVisible) 500 else 1000) } }
    val sleptMsg = t("Temporizador: reproducción en pausa", "Sleep timer: playback paused")
    LaunchedEffect(sleepMin) { if (sleepMin > 0) { delay(sleepMin * 60_000L); player.pause(); sleepMin = 0; flash = sleptMsg; showUi = true } }
    LaunchedEffect(flash) { if (flash.isNotBlank()) { delay(1000); flash = "" } }

    fun seek(delta: Long) {
        val d = player.duration
        var tt = (player.currentPosition + delta).coerceAtLeast(0)
        if (d > 0) tt = tt.coerceAtMost(d - 1000)
        player.seekTo(tt); flash = if (delta < 0) "⏪ ${-delta / 1000} s" else "${delta / 1000} s ⏩"; interact++
    }
    fun zap(delta: Int) {
        val list = req.channels
        val a = vm.account ?: return
        if (list.size < 2) { flash = "—"; return }
        val n = (req.chIndex + delta).mod(list.size); val ch = list[n]
        vm.markLive(ch.id); prevCh = req.chIndex
        req = req.copy(title = ch.name, url = ch.url ?: a.liveUrl(ch.id), live = ch, chIndex = n)
        flash = ch.name; interact++
    }
    fun playChannel(n: Int) {
        val a = vm.account ?: return
        val ch = req.channels.getOrNull(n) ?: return
        if (n == req.chIndex) return
        vm.markLive(ch.id); prevCh = req.chIndex
        req = req.copy(title = ch.name, url = ch.url ?: a.liveUrl(ch.id), live = ch, chIndex = n)
        flash = ch.name
    }
    fun lastChannel() {
        val list = req.channels; val back = prevCh ?: return; val a = vm.account ?: return
        val ch = list.getOrNull(back) ?: return
        vm.markLive(ch.id); val cur = req.chIndex; prevCh = cur
        req = req.copy(title = ch.name, url = ch.url ?: a.liveUrl(ch.id), live = ch, chIndex = back); flash = ch.name; interact++
    }
    fun goEp(delta: Int) {
        val n = req.epIndex + delta
        val e = req.episodes.getOrNull(n) ?: return
        val a = vm.account ?: return
        if (delta > 0) vm.report(req, player.duration, player.duration)
        req = req.copy(subtitle = "T${e.season} · E${e.num}  ${e.title}", url = a.episodeUrl(e.id, e.ext), startMs = 0, epIndex = n); interact++
    }
    fun togglePlay() { if (player.isPlaying) player.pause() else player.play(); interact++ }

    BackHandler { player.pause(); exitAsk = true }
    BackHandler(enabled = chPanel) { chPanel = false }

    Box(Modifier.fillMaxSize().background(Color.Black)
        .focusRequester(rootFr).focusable()
        .onPreviewKeyEvent { ev ->
            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (ev.key) {
                Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> { togglePlay(); showUi = true; true }
                Key.MediaFastForward -> { if (!isLive) seek(30_000); true }
                Key.MediaRewind -> { if (!isLive) seek(-30_000); true }
                Key.MediaNext -> { if (isLive) zap(1) else goEp(1); true }
                Key.MediaPrevious -> { if (isLive) zap(-1) else goEp(-1); true }
                else -> if (uiVisible || chPanel) false else when (ev.key) {
                    Key.DirectionLeft -> { if (isLive) zap(-1) else seek(-10_000); true }
                    Key.DirectionRight -> { if (isLive) zap(1) else seek(10_000); true }
                    Key.DirectionUp, Key.DirectionDown -> { if (isLive && req.channels.size > 1) { chPanel = true } else { showUi = true; interact++ }; true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { showUi = true; interact++; true }
                    else -> false
                }
            }
        }
        .pointerInput(Unit) {
            detectTapGestures(
                onTap = { showUi = !showUi; interact++ },
                onDoubleTap = { off -> if (!isLive) { if (off.x < size.width / 2) seek(-10_000) else seek(10_000) } },
            )
        }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { VideoSurface(player, resize) }

        if (uiVisible) {
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent))).padding(horizontal = if (LocalPhone.current) 12.dp else 28.dp, vertical = if (LocalPhone.current) 8.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Focusable({ player.pause(); exitAsk = true }, Modifier.height(44.dp), RoundedCornerShape(50), Color(0x8815151A), 1.06f) { _ ->
                    Text("‹  " + t("Atrás", "Back"), Modifier.align(Alignment.Center).padding(horizontal = 18.dp), color = Pal.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Column(Modifier.weight(1f)) {
                    Text(req.title, fontSize = if (LocalPhone.current) 16.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    req.subtitle?.let { Text(it, color = Pal.dim, fontSize = 13.sp, maxLines = 1) }
                }
                if (isLive && req.channels.size > 1) {
                    Focusable({ chPanel = true }, Modifier.size(42.dp), RoundedCornerShape(10.dp), Color(0x6615151A), 1.06f) { _ ->
                        Text("☰", Modifier.align(Alignment.Center), color = Pal.text, fontSize = 20.sp)
                    }
                }
                if (isLive) req.live?.let { liveCh ->
                    val chKey = "L" + liveCh.id
                    Focusable({ vm.toggleFav(chKey); interact++ }, Modifier.size(42.dp), RoundedCornerShape(10.dp), Color(0x6615151A), 1.06f) { _ ->
                        Text(if (vm.isFav(chKey)) "★" else "☆", Modifier.align(Alignment.Center), color = if (vm.isFav(chKey)) Pal.gold else Pal.text, fontSize = 20.sp)
                    }
                }
            }
            if (errorMsg == null) {
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(if (LocalPhone.current) 12.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isLive && prevCh != null) CtrlBtn(Icons.Rounded.SwapHoriz, t("Último canal", "Last channel")) { lastChannel() }
                    if (isLive) CtrlBtn(Icons.Rounded.SkipPrevious, t("Canal anterior", "Previous channel")) { zap(-1) }
                    else if (req.type == "episode" && req.epIndex > 0) CtrlBtn(Icons.Rounded.SkipPrevious, t("Episodio anterior", "Previous episode")) { goEp(-1) }
                    if (!isLive) CtrlBtn(Icons.Rounded.Replay10, "-10 s") { seek(-10_000) }
                    CtrlBtn(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, t("Pausar / Reproducir", "Pause / Play"), big = true, modifier = Modifier.focusRequester(playFr)) { togglePlay() }
                    if (!isLive) CtrlBtn(Icons.Rounded.Forward10, "+10 s") { seek(10_000) }
                    if (isLive) CtrlBtn(Icons.Rounded.SkipNext, t("Canal siguiente", "Next channel")) { zap(1) }
                    else if (req.type == "episode" && req.epIndex + 1 < req.episodes.size) CtrlBtn(Icons.Rounded.SkipNext, t("Siguiente episodio", "Next episode")) { goEp(1) }
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000))))
                    .padding(horizontal = if (LocalPhone.current) 12.dp else 36.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!isLive && durMs > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtTime(posMs / 1000), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        SeekBar((posMs.toFloat() / durMs).coerceIn(0f, 1f), durMs, { posMs = (it.coerceIn(0f, 1f) * durMs).toLong(); interact++ }, { player.seekTo(posMs) }, Modifier.weight(1f).padding(horizontal = 12.dp))
                        Text("-" + fmtTime(((durMs - posMs) / 1000).coerceAtLeast(0)), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    } else if (isLive) Text("● " + t("EN VIVO", "LIVE"), color = Pal.accent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isLive) PlayerChip(t("Desde el inicio", "From start"), Icons.Rounded.Replay) { player.seekTo(0); posMs = 0; player.play(); interact++ }
                        if (isLive && req.channels.size > 1) PlayerChip(t("Canales", "Channels"), Icons.Rounded.LiveTv) { chPanel = true }
                        PlayerChip(t("Audio y subtítulos", "Audio & subtitles"), Icons.Rounded.ChatBubble) { menu = "tracks"; interact++ }
                        if (!isLive) PlayerChip(t("Velocidad", "Speed") + " (${if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()}x)") { speed = next(listOf(0.75f, 1f, 1.25f, 1.5f, 2f), speed); player.setSpeed(speed); interact++ }
                        // Como f: lo demás queda detrás de "Más"
                        if (req.type == "episode" && req.episodes.size > 1) PlayerChip(t("Episodios", "Episodes"), Icons.Rounded.VideoLibrary) { menu = "eps"; interact++ }
                        PlayerChip(t("Más", "More"), Icons.Rounded.Add) { menu = "more"; interact++ }
                    }
                }
            }
        }
        if (chPanel && isLive && !vm.inPip) LiveChannelOverlay(vm, req.channels, req.chIndex, panelEpg, { playChannel(it) }, { chPanel = false }, Modifier.align(Alignment.CenterStart))
        if (hudIcon.isNotEmpty()) Row(Modifier.align(Alignment.Center).background(Color(0xCC000000), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(hudIcon, fontSize = 20.sp); Spacer(Modifier.width(10.dp))
            Box(Modifier.width(110.dp).height(5.dp).background(Color(0x55FFFFFF), RoundedCornerShape(50))) { Box(Modifier.fillMaxWidth(hudVal.coerceIn(0f, 1f)).fillMaxHeight().background(Pal.accent, RoundedCornerShape(50))) }
        }
        if (buffering && errorMsg == null && !reconnecting && !vm.inPip) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(t("Cargando...", "Loading..."), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(Modifier.width(190.dp).height(3.dp).clip(RoundedCornerShape(50)), color = Pal.accent, trackColor = Color(0x44FFFFFF))
            }
        }
        val nextEp = req.episodes.getOrNull(req.epIndex + 1)
        if (!vm.inPip && req.type == "episode" && nextEp != null && s.autoNext && !cancelNext && durMs > 0 && durMs - posMs in 1..20_000) {
            Column(Modifier.align(Alignment.BottomEnd).padding(end = if (LocalPhone.current) 12.dp else 40.dp, bottom = 150.dp).background(Color(0xE6000000), RoundedCornerShape(12.dp)).padding(14.dp)) {
                Text(t("Siguiente episodio en ${((durMs - posMs) / 1000).coerceAtLeast(1)} s", "Next episode in ${((durMs - posMs) / 1000).coerceAtLeast(1)} s"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("T${nextEp.season} · E${nextEp.num}  ${nextEp.title}", color = Pal.dim, fontSize = 12.sp, maxLines = 1)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(t("Ver ahora", "Play now"), true, { goEp(1) }); Btn(t("Cancelar", "Cancel"), false, { cancelNext = true })
                }
            }
        }
        if (!vm.inPip && req.type == "episode" && playing && posMs in 4_000..30_000 && durMs > 600_000 && errorMsg == null) {
            Box(Modifier.align(Alignment.BottomStart).padding(start = if (LocalPhone.current) 12.dp else 40.dp, bottom = 150.dp)) {
                Btn("⏭  " + t("Saltar intro", "Skip intro"), false, { seek(85_000) })
            }
        }
        if (flash.isNotBlank()) Text(flash, Modifier.align(Alignment.Center).background(Color(0xAA000000), RoundedCornerShape(12.dp)).padding(horizontal = 20.dp, vertical = 12.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (!playing && errorMsg == null && !exitAsk && req.media != null) {
            Column(Modifier.align(Alignment.BottomStart).padding(if (LocalPhone.current) 12.dp else 40.dp, 40.dp, if (LocalPhone.current) 12.dp else 40.dp, 190.dp).widthIn(max = 520.dp).background(Color(0xAA000000), RoundedCornerShape(12.dp)).padding(16.dp)) {
                Text(t("Estás viendo", "You're watching"), color = Pal.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(req.title, fontSize = 18.sp, fontWeight = FontWeight.Bold); req.subtitle?.let { Text(it, color = Pal.dim, fontSize = 13.sp) }
                (req.episodes.getOrNull(req.epIndex)?.plot ?: req.media?.plot)?.let { Text(it, fontSize = 12.sp, maxLines = 3, color = Pal.text.copy(alpha = 0.85f)) }
            }
        }
        if (reconnecting && errorMsg == null) Text(t("Reconectando…", "Reconnecting…") + if (detail.isNotBlank()) "  ($detail)" else "", Modifier.align(Alignment.Center).background(Color(0xAA000000), RoundedCornerShape(10.dp)).padding(14.dp), color = Pal.text)
        errorMsg?.let { m ->
            Column(Modifier.align(Alignment.Center).padding(16.dp).background(Color(0xE6000000), RoundedCornerShape(12.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(m, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (detail.isNotBlank()) Text(t("Detalle: ", "Detail: ") + detail, color = Pal.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(t("Reintentar", "Retry"), true, { load(req) })
                    Btn(t("Probar otro método", "Try another way"), false, {
                        variant++
                        val a = vm.account
                        val ch = req.live
                        if (req.type == "live" && a != null && ch != null) {
                            val ext = if (variant % 2 == 1) (if (a.liveUrl(ch.id).endsWith(".m3u8")) "ts" else "m3u8") else null
                            val url = a.liveUrl(ch.id, ext)
                            if (url != req.url) req = req.copy(url = url) else load(req)
                        } else if (req.type != "live" && (req.url.endsWith(".mkv", true) || req.url.endsWith(".mp4", true))) {
                            val alt = if (req.url.endsWith(".mkv", true)) req.url.dropLast(4) + ".mp4" else req.url.dropLast(4) + ".mkv"
                            req = req.copy(url = alt)
                        } else load(req)
                    })
                    Btn(t("Salir", "Exit"), false, { vm.pop() })
                }
            }
        }
    }
    if (exitAsk) ExitDialog(t("¿Deseas salir?", "Do you want to exit?"), onStay = { exitAsk = false; player.play() }, onExit = { exitAsk = false; vm.pop() }, backExits = true)
    if (menu == "multi") {
        val cur = req.live
        val others = req.channels.filter { it.id != cur?.id }
        ChoiceDialog(t("Segundo canal", "Second channel"), others.map { it.name }, { i -> menu = ""; if (cur != null) { player.pause(); vm.replaceTop(Route.Multi(listOf(cur, others[i]), others)) } }, { menu = "" })
    }
    if (menu == "more") {
        val trFr = remember { androidx.compose.ui.focus.FocusRequester() }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(50); runCatching { trFr.requestFocus() } }
        androidx.compose.ui.window.Dialog(onDismissRequest = { menu = "" }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xF0000000))) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (LocalPhone.current) 20.dp else 48.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(t("Más opciones", "More options"), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(t("FORMATO DE IMAGEN", "PICTURE FORMAT"), color = Pal.dim, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("fit", "fill", "zoom", "16:9", "4:3").forEachIndexed { k, r ->
                            Pill((if (r == resize) "✓ " else "") + scrName(r), r == resize, { resize = r; vm.updateSettings { it.copy(resize = r) }; flash = scrPrefix + scrName(r); interact++ }, if (k == 0) Modifier.focusRequester(trFr) else Modifier)
                        }
                    }
                    Text(t("OTRAS", "OTHER"), color = Pal.dim, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isLive && req.channels.size > 1) PlayerChip("Multiview") { menu = "multi"; interact++ }
                        PlayerChip(if (sleepMin > 0) "💤 ${sleepMin}m" else "💤") { sleepMin = next(listOf(0, 15, 30, 60, 90), sleepMin); interact++ }
                    }
                }
                Focusable({ menu = "" }, Modifier.align(Alignment.TopEnd).padding(24.dp).size(48.dp), CircleShape, Color(0x66FFFFFF), 1.06f, idleBorder = false) { _ ->
                    Text("✕", Modifier.align(Alignment.Center), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (menu == "eps") {
        val trFr = remember { androidx.compose.ui.focus.FocusRequester() }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(80); runCatching { trFr.requestFocus() } }
        val cur = req.episodes.getOrNull(req.epIndex)
        var epSeason by remember { mutableIntStateOf(cur?.season ?: 1) }
        val seasons = remember(req.episodes) { req.episodes.map { it.season }.distinct().sorted() }
        androidx.compose.ui.window.Dialog(onDismissRequest = { menu = "" }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xF2000000))) {
                Row(Modifier.fillMaxSize().padding(horizontal = if (LocalPhone.current) 16.dp else 40.dp, vertical = 24.dp), horizontalArrangement = Arrangement.spacedBy(if (LocalPhone.current) 12.dp else 32.dp)) {
                    Column(Modifier.weight(if (LocalPhone.current) 0.38f else 0.28f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(t("Episodios", "Episodes"), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(req.title, color = Pal.dim, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(seasons) { sn ->
                                val sel = sn == epSeason
                                Focusable({ epSeason = sn }, Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), if (sel) Color(0x8C4A5575) else Color.Transparent, 1.02f, idleBorder = false) { _ ->
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(t("Temporada $sn", "Season $sn"), Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        val c = req.episodes.count { it.season == sn }
                                        Text(t("$c episodios", "$c episodes"), color = Pal.dim, fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    LazyColumn(Modifier.weight(if (LocalPhone.current) 0.62f else 0.72f), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(top = 56.dp, bottom = 20.dp)) {
                        itemsIndexed(req.episodes.filter { it.season == epSeason }, key = { _, e -> e.id }) { k, e ->
                            val idx = req.episodes.indexOfFirst { it.id == e.id }
                            val now = idx == req.epIndex
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Focusable({ menu = ""; if (!now) goEp(idx - req.epIndex) }, (if (now || (k == 0 && cur?.season != epSeason)) Modifier.focusRequester(trFr) else Modifier).width(if (LocalPhone.current) 150.dp else 300.dp).height(if (LocalPhone.current) 84.dp else 170.dp), RoundedCornerShape(10.dp), Pal.surface, 1.02f, idleBorder = false) { _ ->
                                    Thumb(e.image?.takeIf { it.isNotBlank() }, 480, 270, Modifier.fillMaxSize())
                                    Text("T${e.season}: E${e.num}" + if (now) "  ·  " + t("Viendo", "Watching") else "", Modifier.align(Alignment.BottomStart).padding(8.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    if (now && durMs > 0) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth((posMs.toFloat() / durMs).coerceIn(0f, 1f)).height(3.dp).background(Pal.accent))
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(epClean(req.title, e.title).ifBlank { t("Episodio ${e.num}", "Episode ${e.num}") }, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = if (LocalPhone.current) 15.sp else 19.sp, fontWeight = FontWeight.Bold)
                                    if (e.durationSecs > 0) Text("(${e.durationSecs / 60} min)", color = Pal.dim, fontSize = 13.sp)
                                    if (!e.plot.isNullOrBlank()) Text(e.plot, color = Pal.text.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Focusable({ menu = "" }, Modifier.align(Alignment.TopEnd).padding(24.dp).size(48.dp), CircleShape, Color(0x66FFFFFF), 1.06f, idleBorder = false) { _ ->
                    Text("✕", Modifier.align(Alignment.Center), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (menu == "tracks") {
        val trFr = remember { androidx.compose.ui.focus.FocusRequester() }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(50); runCatching { trFr.requestFocus() } }
        androidx.compose.ui.window.Dialog(onDismissRequest = { menu = "" }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xF0000000))) {
                val audioTracks = remember { player.audioTracks() }; val textTracks = remember { player.subTracks() }
                val selA = remember { player.selectedAudio() }; val selS = remember { player.selectedSub() }
                val subsOff = selS < 0
                Row(Modifier.fillMaxSize().padding(horizontal = if (LocalPhone.current) 20.dp else 48.dp, vertical = 32.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Text(t("Audio", "Audio"), fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                        item { Text(t("IDIOMA", "LANGUAGE"), color = Pal.dim, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)) }
                        if (audioTracks.isEmpty()) item { Text(t("Solo hay una pista de audio disponible.", "Only one audio track available."), color = Pal.dim, fontSize = 14.sp) }
                        else itemsIndexed(audioTracks) { k, f ->
                            TrackRow(f.id == selA, cleanTrackLabel(f, "Audio ${k + 1}"), trackTags(f), if (k == 0) Modifier.focusRequester(trFr) else Modifier) { player.selectAudio(f.id); menu = "" }
                        }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Text(t("Subtítulos", "Subtitles"), fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                        item { Spacer(Modifier.height(34.dp)) }
                        item { TrackRow(subsOff, t("Desactivados", "Off"), emptyList(), Modifier) { player.selectSub(-1); vm.updateSettings { it.copy(subsOn = false) }; menu = "" } }
                        if (textTracks.isEmpty()) item { Text(t("Este título no incluye subtítulos.", "This title has no subtitles."), color = Pal.dim, fontSize = 14.sp) }
                        else itemsIndexed(textTracks) { k, f ->
                            TrackRow(!subsOff && f.id == selS, cleanTrackLabel(f, t("Subtítulo ${k + 1}", "Subtitle ${k + 1}")), trackTags(f), Modifier) { player.selectSub(f.id); vm.updateSettings { it.copy(subsOn = true) }; menu = "" }
                        }
                    }
                }
                Focusable({ menu = "" }, Modifier.align(Alignment.TopEnd).padding(24.dp).size(48.dp), CircleShape, Color(0x66FFFFFF), 1.06f, idleBorder = false) { _ ->
                    Text("✕", Modifier.align(Alignment.Center), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun <T> next(list: List<T>, cur: T): T = list[(list.indexOf(cur) + 1).mod(list.size)]

private val spamTrackRx = Regex("(@|http|www\\.|t\\.me|telegram|\\.com|\\.net|\\.org|\\.xyz|unete|únete)", RegexOption.IGNORE_CASE)
private val langRules: List<Pair<Regex, String>> = listOf(
    Regex("(^|[^a-z])(lat|latino|latam|latinoam\\w*|es[-_]?(419|mx|us|ar|co|cl|pe))([^a-z]|$)") to "Español latino",
    Regex("(^|[^a-z])(castellano|cas|es[-_]?es|espa[nñ]a|spain)([^a-z]|$)") to "Castellano",
    Regex("(^|[^a-z])(espa[nñ]ol|spanish|spa|esp|esl|es)([^a-z]|$)") to "Español",
    Regex("(^|[^a-z])(ingl[eé]s|english|eng|ing|en)([^a-z]|$)") to "Inglés",
    Regex("(^|[^a-z])(portugu[eê]s|portuguese|por|pob|pt)([^a-z]|$)") to "Portugués",
    Regex("(^|[^a-z])(fran[cç][eé]s|french|fra|fre|fr)([^a-z]|$)") to "Francés",
    Regex("(^|[^a-z])(alem[aá]n|german|deu|ger|de)([^a-z]|$)") to "Alemán",
    Regex("(^|[^a-z])(italiano|italian|ita|it)([^a-z]|$)") to "Italiano",
    Regex("(^|[^a-z])(japon[eé]s|japanese|jpn|ja)([^a-z]|$)") to "Japonés",
    Regex("(^|[^a-z])(coreano|korean|kor|ko)([^a-z]|$)") to "Coreano",
    Regex("(^|[^a-z])(chino|chinese|zho|chi|zh)([^a-z]|$)") to "Chino",
    Regex("(^|[^a-z])(ruso|russian|rus|ru)([^a-z]|$)") to "Ruso",
    Regex("(^|[^a-z])(\u00e1rabe|arabe|arabic|ara|ar)([^a-z]|$)") to "Árabe",
    Regex("(^|[^a-z])(hindi|hin|hi)([^a-z]|$)") to "Hindi",
)
private fun langFrom(s: String?): String? {
    val x = s?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "und" } ?: return null
    return langRules.firstOrNull { it.first.containsMatchIn(x) }?.second
}
private fun cleanTrackLabel(f: TrackInfo, fallback: String): String {
    val raw = f.label?.trim()?.takeIf { it.isNotBlank() && !spamTrackRx.containsMatchIn(it) }
    // La etiqueta que pone el proveedor suele ser más fiable que el código de idioma (que a veces dice "eng" en audio en español).
    val lang = langFrom(raw) ?: langFrom(f.language)
        ?: f.language?.takeIf { it.isNotBlank() && it != "und" }?.let { java.util.Locale(it).getDisplayLanguage(java.util.Locale.getDefault()).replaceFirstChar { c -> c.uppercase() } }
    return when {
        lang != null && raw != null && !raw.equals(lang, true) && !raw.lowercase().contains(lang.lowercase()) -> "$lang · $raw"
        lang != null -> lang
        raw != null -> raw
        else -> fallback
    }
}

private fun clock(sec: Long): String = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(sec * 1000))

/** Lista de canales dentro del reproductor en vivo (como en f.apk): canal actual resaltado + guía ahora/sigue abajo. */
@Composable
private fun LiveChannelOverlay(vm: AppViewModel, channels: List<Live>, curIndex: Int, epg: List<EpgItem>, onPick: (Int) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val phone = LocalPhone.current
    val listState = rememberLazyListState()
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        listState.scrollToItem((curIndex - 2).coerceAtLeast(0))
        delay(150)
        runCatching { fr.requestFocus() }
    }
    val cur = channels.getOrNull(curIndex)
    val isSports = remember(cur?.id, vm.sportsLive) { cur != null && vm.sportsLive.any { it.first.id == cur.id } }
    var tab by remember { mutableIntStateOf(1) }   // 0 en vivo · 1 canales · 2 resultados (solo canales deportivos)
    val now = System.currentTimeMillis() / 1000
    val now0 = epg.firstOrNull { now in it.start until it.end }
    val next0 = epg.firstOrNull { it.start >= (now0?.end ?: now) }
    Column(modifier.fillMaxHeight().width(if (phone) 290.dp else 390.dp).padding(start = if (phone) 8.dp else 20.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().background(Color(0xE60E1016), RoundedCornerShape(18.dp)).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp)).padding(10.dp)) {
            Focusable(onClose, Modifier.fillMaxWidth(), RoundedCornerShape(12.dp), Color(0x22FFFFFF), 1.0f, idleBorder = false) { _ ->
                Text("‹  " + t("Cerrar lista", "Close list"), Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = Pal.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(Modifier.padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (isSports) t("Deportes", "Sports") else t("Canales", "Channels"), Modifier.weight(1f), color = Pal.text, fontSize = if (isSports) 22.sp else 17.sp, fontWeight = FontWeight.Bold)
                if (!isSports) Text("${channels.size}", color = Pal.dim, fontSize = 13.sp)
            }
            if (isSports) {
                Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(t("En vivo", "Live"), tab == 0, { tab = 0 })
                    Pill(t("Canales", "Channels"), tab == 1, { tab = 1 })
                    Pill(t("Resultados", "Results"), tab == 2, { tab = 2 })
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x22FFFFFF)))
                Spacer(Modifier.height(8.dp))
            }
            if (isSports && tab != 1) PlayerMatchList(vm, tab == 2, channels, onPick, Modifier.weight(1f)) else LazyColumn(state = listState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(channels) { i, ch ->
                    val on = i == curIndex
                    val rowMod = if (on) Modifier.fillMaxWidth().focusRequester(fr) else Modifier.fillMaxWidth()
                    Focusable({ onPick(i) }, rowMod, RoundedCornerShape(12.dp), if (on) Color(0x66991B1B) else Color.Transparent, 1.0f, idleBorder = false) { _ ->
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).background(Color(0xFFF3F4F6), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                                Thumb(ch.icon, 120, 120, Modifier.fillMaxSize().padding(4.dp), ContentScale.Fit)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(ch.name, Modifier.weight(1f), color = Pal.text, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            if (("L" + ch.id) in vm.favorites) Text("★", color = Pal.gold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        if (cur != null) Row(Modifier.fillMaxWidth().background(Color(0xE60E1016), RoundedCornerShape(16.dp)).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(Color(0xFFF3F4F6), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Thumb(cur.icon, 120, 120, Modifier.fillMaxSize().padding(4.dp), ContentScale.Fit)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(cur.name, color = Pal.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (now0 != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t("AHORA", "NOW"), color = Pal.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(clock(now0.start), color = Pal.dim, fontSize = 12.sp)
                    Text(now0.title, Modifier.weight(1f), color = Pal.text, fontSize = 12.5.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                } else Text(t("Sin información de programación", "No schedule info"), color = Pal.dim, fontSize = 12.sp)
                if (next0 != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t("SIGUE", "NEXT"), color = Pal.dim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(clock(next0.start), color = Pal.dim, fontSize = 12.sp)
                    Text(next0.title, Modifier.weight(1f), color = Pal.dim, fontSize = 12.5.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PlayerChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    Focusable(onClick, Modifier, RoundedCornerShape(50), Color.Transparent, 1.04f, idleBorder = false) { f ->
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (icon != null) Icon(icon, null, Modifier.size(26.dp), tint = if (f) Color.White else Pal.text.copy(alpha = 0.85f))
            Text(label, color = if (f) Color.White else Pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Barra de progreso fina con punto rojo, como f.apk. frac 0..1; con mando: izquierda/derecha saltan 10 s. */
@Composable
private fun SeekBar(frac: Float, durMs: Long, onSeek: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier) {
    var f by remember { mutableStateOf(false) }
    var w by remember { mutableIntStateOf(1) }
    Box(modifier.height(30.dp).onSizeChanged { w = it.width.coerceAtLeast(1) }.onFocusChanged { f = it.isFocused }.focusable()
        .onKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown || durMs <= 0) false
            else when (e.key) {
                Key.DirectionLeft -> { onSeek(frac - 10_000f / durMs); onDone(); true }
                Key.DirectionRight -> { onSeek(frac + 10_000f / durMs); onDone(); true }
                else -> false
            }
        }
        .pointerInput(Unit) { detectTapGestures { o -> onSeek(o.x / w); onDone() } }
        .pointerInput(Unit) { detectHorizontalDragGestures(onDragEnd = { onDone() }) { c, _ -> onSeek(c.position.x / w) } },
        contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0x55FFFFFF), RoundedCornerShape(2.dp)))
        Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).height(3.dp).background(Pal.accent, RoundedCornerShape(2.dp)))
        val r = if (f) 9.dp else 6.dp
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((w * frac.coerceIn(0f, 1f) - r.roundToPx()).toInt(), 0) }.size(r * 2).background(Pal.accent, CircleShape)
            .then(if (f) Modifier.border(2.dp, Color.White, CircleShape) else Modifier))
    }
}

@Composable
private fun CtrlBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, big: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // Como f.apk: iconos blancos sueltos, sin círculo de fondo; la pausa/play un poco más grande
    Focusable(onClick, modifier.size(if (LocalPhone.current) (if (big) 56.dp else 44.dp) else if (big) 72.dp else 54.dp), CircleShape, Color.Transparent, 1.1f, idleBorder = false) { _ ->
        Icon(icon, desc, Modifier.align(Alignment.Center).size(if (LocalPhone.current) (if (big) 40.dp else 28.dp) else if (big) 52.dp else 34.dp), tint = Color.White)
    }
}

private fun epClean(show: String, title: String): String {
    val s = cleanTitle(show)
    return title.replace(Regex("^\\s*\\d+\\.\\s*"), "").replace(Regex("\\s*S\\d{1,2}E\\d{1,3}\\s*$"), "")
        .replace(Regex("^" + Regex.escape(s) + "\\s*(\\((?:19|20)\\d{2}\\))?\\s*[-–:]?\\s*", RegexOption.IGNORE_CASE), "").trim()
}

private fun trackTags(f: TrackInfo): List<String> {
    val x = f.name.lowercase()
    return buildList {
        if (Regex("\\blat|latino").containsMatchIn(x)) add("LAT")
        if ("dual" in x) add("DUAL")
        if (Regex("\\bsub").containsMatchIn(x)) add("SUB")
        if (Regex("\\bori|original").containsMatchIn(x)) add("Original")
    }
}

@Composable
private fun TrackRow(selected: Boolean, label: String, tags: List<String>, modifier: Modifier, onClick: () -> Unit) {
    Focusable(onClick, modifier.fillMaxWidth(), RoundedCornerShape(50), Color.Transparent, 1.02f, idleBorder = false) { f ->
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (selected) "✓" else "", Modifier.width(22.dp), color = if (f) Color.Black else Pal.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, color = if (f) Color.Black else Pal.text, fontSize = 20.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            tags.forEach { tg -> Text(tg, color = if (f) Color.Black else Pal.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.border(1.dp, if (f) Color.Black else Pal.dim, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) }
        }
    }
}
