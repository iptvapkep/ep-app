#!/usr/bin/env python3
"""Pasa el código fuente Android de EP (carpeta app/src/main) al módulo de escritorio (Mac/Windows).
Uso: python3 port.py <ruta/app/src/main> <destino/desktopApp/src/main>
El código Android sigue siendo la fuente; este script lo adapta y le superpone los archivos propios de escritorio (overrides/)."""
import re, sys, shutil, pathlib
SRC = pathlib.Path(sys.argv[1]); DST = pathlib.Path(sys.argv[2])
HERE = pathlib.Path(__file__).parent
KT_SRC = SRC / "java/com/nuevaiptv/app"
KT_DST = DST / "kotlin/com/nuevaiptv/app"
if KT_DST.exists(): shutil.rmtree(KT_DST)
shutil.copytree(KT_SRC, KT_DST)
SKIP = ["MainActivity.kt", "NovaApp.kt", "Reminders.kt", "data/Crypto.kt"]
for f in SKIP: (KT_DST / f).unlink(missing_ok=True)
errors = []

def rd(p): return (KT_DST / p).read_text(encoding="utf8")
def wr(p, s): (KT_DST / p).write_text(s, encoding="utf8")
def sub(p, a, b, count=None, regex=False):
    s = rd(p)
    if regex:
        n = len(re.findall(a, s, flags=re.S))
        if n == 0: errors.append(f"{p}: no hay coincidencia: {a[:60]}"); return
        s = re.sub(a, b, s, flags=re.S)
    else:
        if a not in s: errors.append(f"{p}: no encontrado: {a[:60]}"); return
        s = s.replace(a, b)
    wr(p, s)
def cut(p, a, b, repl, keep_end=True):
    """Reemplaza desde el ancla a hasta antes del ancla b."""
    s = rd(p)
    if a not in s: errors.append(f"{p}: ancla inicial no encontrada: {a[:60]}"); return
    i = s.index(a); 
    if b not in s[i:]: errors.append(f"{p}: ancla final no encontrada: {b[:60]}"); return
    j = s.index(b, i)
    wr(p, s[:i] + repl + s[j:])

# ---------- reglas generales ----------
for f in KT_DST.rglob("*.kt"):
    s = f.read_text(encoding="utf8")
    for l in ["import androidx.activity.compose.BackHandler", "import androidx.compose.ui.platform.LocalConfiguration",
              "import androidx.compose.ui.platform.LocalContext", "import androidx.annotation.OptIn", "import androidx.compose.ui.viewinterop.AndroidView"]:
        s = s.replace(l + "\n", "")
    s = re.sub(r"^import androidx\.media3\.[\w.*]+\n", "", s, flags=re.M)
    s = s.replace("androidx.compose.ui.platform.LocalConfiguration.current", "LocalConfiguration.current")
    s = s.replace("import coil.compose.AsyncImage", "import coil3.compose.AsyncImage").replace("import coil.request.ImageRequest", "import coil3.request.ImageRequest\nimport coil3.request.crossfade\nimport coil3.size.Size as CoilSize")
    s = s.replace("com.nuevaiptv.app.R.drawable.", "R_DRAWABLE_")
    f.write_text(s, encoding="utf8")

# ---------- datos ----------
sub("data/XtreamApi.kt", "import android.util.Base64\nimport android.util.JsonReader\nimport android.util.JsonToken\n", "import com.google.gson.stream.JsonReader\nimport com.google.gson.stream.JsonToken\n")
sub("data/XtreamApi.kt", "String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8)", "String(java.util.Base64.getMimeDecoder().decode(s), Charsets.UTF_8)")
sub("data/Tmdb.kt", "import android.content.Context\n", "")
sub("data/Store.kt", "import android.content.Context\n", "")
sub("data/Store.kt", 'class Store(ctx: Context) {\n    private val sp = ctx.getSharedPreferences("nova", Context.MODE_PRIVATE)', "class Store(private val sp: Prefs) {")

# ---------- ViewModel ----------
sub("AppViewModel.kt", "import android.app.Application\n", "")
sub("AppViewModel.kt", "import androidx.lifecycle.AndroidViewModel", "import androidx.lifecycle.ViewModel")
sub("AppViewModel.kt", 'class AppViewModel(app: Application) : AndroidViewModel(app) {\n    val store = Store(app)\n    val api = XtreamApi(java.io.File(app.cacheDir, "catalog"))\n    private val tmdb = Tmdb(api.client, app.cacheDir)',
    'class AppViewModel : ViewModel() {\n    val store = Store(Prefs(java.io.File(AppPaths.dataDir, "nova.json")))\n    val api = XtreamApi(java.io.File(AppPaths.cacheDir, "catalog"))\n    private val tmdb = Tmdb(api.client, AppPaths.cacheDir)')
sub("AppViewModel.kt", "getApplication<Application>().cacheDir", "AppPaths.cacheDir")
sub("AppViewModel.kt", "android.view.KeyEvent.", "AKey.")
sub("AppViewModel.kt", 'val am = getApplication<Application>().getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager', "val am = AudioStub")
sub("AppViewModel.kt", "android.media.AudioManager.", "AudioStub.")
sub("AppViewModel.kt", "        val app = getApplication<Application>()\n", "")
sub("AppViewModel.kt", "Reminders.cancel(app, r)", "Reminders.cancel(r)")
sub("AppViewModel.kt", "Reminders.schedule(app, r)", "Reminders.schedule(r)")

# ---------- pantallas ----------
sub("ui/Img.kt", "val ctx = LocalContext.current", "val ctx = coil3.compose.LocalPlatformContext.current")
sub("ui/Img.kt", "fun prefetch(ctx: android.content.Context,", "fun prefetch(ctx: coil3.PlatformContext,")
sub("ui/Img.kt", "coil.Coil.imageLoader(ctx)", "coil3.SingletonImageLoader.get(ctx)")
sub("ui/Img.kt", ".size(w, h)", ".size(CoilSize(w, h))", regex=False)
sub("ui/Main.kt", "androidx.compose.ui.platform.LocalContext.current", "coil3.compose.LocalPlatformContext.current")
sub("ui/Theme.kt", "ImageRequest.Builder(LocalContext.current).data(src).size(px, px)", "ImageRequest.Builder(coil3.compose.LocalPlatformContext.current).data(src).size(CoilSize(px, px))")
# fuentes y recursos
sub("ui/Theme.kt", r'androidx\.compose\.foundation\.Image\(androidx\.compose\.ui\.res\.painterResource\(R_DRAWABLE_ep_logo_metal\)', 'androidx.compose.foundation.Image(resPainter("drawable/ep_logo_metal.png")', regex=True)
sub("ui/Theme.kt", r'R_DRAWABLE_(av_\w+)', r'"drawable/\1.png"', regex=True)
sub("ui/Theme.kt", r'androidx\.compose\.ui\.res\.painterResource\(rid\)', 'resPainter(rid)', regex=True)
# BuildConfig, voz, archivos, tráiler, permisos
sub("ui/Guide.kt", r'    val ctx = androidx\.compose\.ui\.platform\.LocalContext\.current\n    val askNotif.*?\n    LaunchedEffect\(Unit\) \{ if \(android\.os\.Build.*?\n', "", regex=True)
sub("ui/Detail.kt", r'trailerUrl\?\.let \{ tr -> val ctx = androidx\.compose\.ui\.platform\.LocalContext\.current', "trailerUrl?.let { tr ->", regex=True)
sub("ui/Detail.kt", r'else runCatching \{ ctx\.startActivity\(android\.content\.Intent\(android\.content\.Intent\.ACTION_VIEW, android\.net\.Uri\.parse\(tr\)\)\.addFlags\(android\.content\.Intent\.FLAG_ACTIVITY_NEW_TASK\)\) \}', "else openUrl(tr)", regex=True)
cut("ui/Live.kt", "fun VoiceBtn(vm: AppViewModel, onText: (String) -> Unit) {", "@Composable\nfun ChannelStrip", "fun VoiceBtn(vm: AppViewModel, onText: (String) -> Unit) { /* búsqueda por voz: no disponible en escritorio (se escribe con el teclado) */ }\n\n")
(KT_DST / "ui/TrailerUi.kt").write_text("""package com.nuevaiptv.app.ui

import androidx.compose.runtime.*
import com.nuevaiptv.app.*

/** Id de YouTube a partir de una clave suelta o de un enlace; null si no es de YouTube. */
internal fun ytIdOf(s: String): String? {
    if (!s.startsWith("http")) return s.takeIf { Regex("[A-Za-z0-9_-]{6,20}").matches(it) }
    return Regex("(?:v=|youtu\\\\.be/|embed/)([A-Za-z0-9_-]{6,20})").find(s)?.groupValues?.get(1)
}

/** En escritorio el tráiler se abre en el navegador (YouTube) y se regresa a la pantalla anterior. */
@Composable
fun TrailerScreen(vm: AppViewModel, key: String) {
    LaunchedEffect(key) { openUrl("https://www.youtube.com/watch?v=$key"); vm.pop() }
}
""", encoding="utf8")

# ---- Auth: foto de perfil con selector de archivos de escritorio ----
sub("ui/Auth.kt", r"private fun savePickedAvatar\(ctx: android\.content\.Context, uri: android\.net\.Uri, profileId: String\): String\? = runCatching \{.*?\n\}\.getOrNull\(\)\n",
    lambda m: '''private fun savePickedAvatar(file: java.io.File, profileId: String): String? = runCatching {
    val img = javax.imageio.ImageIO.read(file) ?: return null
    val side = minOf(img.width, img.height)
    val crop = img.getSubimage((img.width - side) / 2, (img.height - side) / 2, side, side)
    val out = java.awt.image.BufferedImage(256, 256, java.awt.image.BufferedImage.TYPE_INT_RGB)
    out.createGraphics().apply { setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR); drawImage(crop, 0, 0, 256, 256, null); dispose() }
    val dir = java.io.File(com.nuevaiptv.app.data.AppPaths.dataDir, "avatars").apply { mkdirs() }
    dir.listFiles()?.filter { it.name.startsWith("${profileId}_") }?.forEach { it.delete() }
    val f = java.io.File(dir, "${profileId}_${System.currentTimeMillis()}.jpg"); javax.imageio.ImageIO.write(out, "jpg", f)
    "file://${f.absolutePath}"
}.getOrNull()
''', regex=True)
sub("ui/Auth.kt", r"        val ctx = LocalContext\.current\n", "", regex=True)
sub("ui/Auth.kt", r"        val imgPick = androidx\.activity\.compose\.rememberLauncherForActivityResult\(.*?\n        \}\n",
    lambda m: '''        val pickTitle = t("Elegir foto", "Choose photo")
        val imgPick = object { fun launch(@Suppress("UNUSED_PARAMETER") types: Array<String>) {
            Thread {
                val fd = java.awt.FileDialog(null as java.awt.Frame?, pickTitle, java.awt.FileDialog.LOAD); fd.isVisible = true
                val file = fd.file?.let { java.io.File(fd.directory, it) }
                if (file != null) scope.launch { val saved = withContext(Dispatchers.IO) { savePickedAvatar(file, p.id) }; if (saved != null) emoji = saved }
            }.start()
        } }
''', regex=True)
# ---- Ajustes: archivo local ----
sub("ui/SettingsUi.kt", r"    val pick = androidx\.activity\.compose\.rememberLauncherForActivityResult\(.*?\n    \}\n",
    lambda m: '''    val pickTitle = t("Elegir archivo", "Choose file")
    val pick = object { fun launch(@Suppress("UNUSED_PARAMETER") types: Array<String>) {
        Thread {
            val fd = java.awt.FileDialog(null as java.awt.Frame?, pickTitle, java.awt.FileDialog.LOAD); fd.isVisible = true
            val f = fd.file?.let { java.io.File(fd.directory, it) }
            if (f != null) javax.swing.SwingUtilities.invokeLater { vm.push(Route.Player(PlayReq("movie", f.name, null, f.toURI().toString(), 0, null))) }
        }.start()
    } }
''', regex=True)

# ---- Extras: multiview y vista previa con VLC ----
X = "ui/Extras.kt"
cut(X, "fun lowBuffer(", "/** Multiview" if "/** Multiview" in rd(X) else "@Composable\nfun MultiScreen", 'fun lowBuffer(vm: AppViewModel): VlcPlayer = VlcPlayer("Mozilla/5.0", 1500)\n\n')
sub(X, "lowBuffer(ctx, vm)", "lowBuffer(vm)")
sub(X, "    val ctx = LocalContext.current\n", "")
sub(X, "        player.setMediaItem(MediaItem.fromUri(u)); player.prepare(); player.playWhenReady = true\n    }\n    LaunchedEffect(hasAudio, ch.id) { player.volume = if (hasAudio) 1f else 0f }",
       "        player.open(u)\n    }\n    LaunchedEffect(hasAudio, ch.id) { player.volume = if (hasAudio) 100 else 0 }")
sub(X, "        AndroidView(factory = { c -> PlayerView(c).apply { this.player = player; useController = false; keepScreenOn = true; isFocusable = false } }, modifier = Modifier.fillMaxSize())", '        VideoSurface(player, "fit")')
sub(X, "lowBuffer(vm).apply { volume = 1f }", "lowBuffer(vm).apply { volume = 100 }")
sub(X, "        player.stop(); player.clearMediaItems()\n", "        player.mp.controls().stop()\n")
sub(X, "        player.setMediaItem(MediaItem.fromUri(u)); player.prepare(); player.playWhenReady = true\n    }\n    DisposableEffect(player, ch.id) {\n        val l = object : androidx.media3.common.Player.Listener { override fun onRenderedFirstFrame() { ready = true } }\n        player.addListener(l); onDispose { player.removeListener(l) }\n    }",
       "        player.open(u)\n    }\n    ready = player.frame != null")
sub(X, "        AndroidView(factory = { c -> PlayerView(c).apply { this.player = player; useController = false; isFocusable = false; isClickable = false } }, modifier = Modifier.fillMaxSize())", '        VideoSurface(player, "fit")')
sub(X, "    var ready by remember(ch.id) { mutableStateOf(false) }\n", "    var ready = false\n")
sub(X, "OK = ", "clic = ")
sub(X, "fun MultiScreen(vm: AppViewModel, init: List<Live>, pool: List<Live>) {\n", "fun MultiScreen(vm: AppViewModel, init: List<Live>, pool: List<Live>) {\n    if (!Vlc.available) { NoVlc { vm.pop() }; return }\n")
sub(X, "import androidx.compose.ui.unit.sp\n", "import androidx.compose.ui.unit.sp\nimport androidx.compose.ui.text.style.TextAlign\n")

# ---- Player: VLC en lugar de Media3 ----
P = "ui/Player.kt"
sub(P, "import android.view.View\n", "")
sub(P, "fun PlayerScreen(vm: AppViewModel, first: PlayReq) {\n    val ctx = LocalContext.current\n", "fun PlayerScreen(vm: AppViewModel, first: PlayReq) {\n    if (!Vlc.available) { NoVlc { vm.pop() }; return }\n")
sub(P, "    val audioMgr = remember { ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }\n", "")
cut(P, "    // Misma pila de red (OkHttp)", "    fun load(r: PlayReq) {", '''    val player = remember {
        val isLive = first.type == "live"
        val cache = if (isLive) (if (s.bufferMode == "max") 4000 else 1500) else (if (s.bufferMode == "max") 6000 else 3000)
        VlcPlayer("VLC/3.0.20 LibVLC/3.0.20", cache)
    }
''')
cut(P, "    fun load(r: PlayReq) {", "    LaunchedEffect(req.url) { cancelNext", '''    fun load(r: PlayReq) {
        errorMsg = null; attempts = 0
        player.open(r.url, r.startMs)
    }
''')
cut(P, "    DisposableEffect(player) {\n        val l = object : Player.Listener", "    // guardar el progreso cada 10 s", '''    DisposableEffect(player) {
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
''')
sub(P, "player.setPlaybackSpeed(speed)", "player.setSpeed(speed)")
cut(P, "        .pointerInput(Unit) {\n            if (!ctxPhone) return@pointerInput", "        .pointerInput(Unit) {\n            detectTapGestures(", "")
cut(P, "        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { key(resize) {", "\n        if (uiVisible)" if "\n        if (uiVisible)" in rd(P) else "\n        if (", "        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { VideoSurface(player, resize) }\n")
cut(P, "                if ((ctx as? MainActivity)?.canPip() == true) {", "            }\n            if (errorMsg == null) {", "")
cut(P, '                val groups = player.currentTracks.groups\n                val params = player.trackSelectionParameters\n                val maxQ', "                Column(Modifier.fillMaxSize().verticalScroll", "")
cut(P, '                    Text(t("CALIDAD", "QUALITY"),', '                    Text(t("OTRAS", "OTHER"),', "")
cut(P, "                        val extFail =", '                    }\n                }\n                Focusable({ menu = "" }, Modifier.align(Alignment.TopEnd)', "")
cut(P, "                val groups = player.currentTracks.groups\n                val params = player.trackSelectionParameters\n                val audioTracks", '                Focusable({ menu = "" }, Modifier.align(Alignment.TopEnd)', '''                val audioTracks = remember { player.audioTracks() }; val textTracks = remember { player.subTracks() }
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
''')
sub(P, "private fun cleanTrackLabel(f: Format,", "private fun cleanTrackLabel(f: TrackInfo,")
sub(P, r"private fun trackTags\(f: Format\): List<String> \{.*?\n\}\n", lambda m: "private fun trackTags(f: TrackInfo): List<String> {\n    val x = f.name.lowercase()\n    return buildList {\n        if (Regex(\"\\\\blat|latino\").containsMatchIn(x)) add(\"LAT\")\n        if (\"dual\" in x) add(\"DUAL\")\n        if (Regex(\"\\\\bsub\").containsMatchIn(x)) add(\"SUB\")\n        if (Regex(\"\\\\bori|original\").containsMatchIn(x)) add(\"Original\")\n    }\n}\n", regex=True)

# ---------- recursos ----------
RES_DST = DST / "resources"
RES_DST.mkdir(parents=True, exist_ok=True)
for d in ["font"]:
    shutil.copytree(SRC / "res" / d, RES_DST / d, dirs_exist_ok=True)
(RES_DST / "drawable").mkdir(exist_ok=True)
for f in (SRC / "res/drawable-nodpi").glob("*.png"): shutil.copy(f, RES_DST / "drawable" / f.name)

# ---------- archivos propios de escritorio ----------
for f in (HERE / "overrides").rglob("*.kt"):
    rel = {"Prefs.kt": "data", "AppPaths.kt": "data", "Crypto.kt": "data", "Platform.kt": "ui", "VlcPlayer.kt": "ui", "Shims.kt": "ui", "BuildConfig.kt": "", "Main.kt": "", "Reminders.kt": ""}[f.name]
    dest = KT_DST / rel / f.name
    shutil.copy(f, dest)
# ---------- segunda tanda de arreglos ----------
sub("AppViewModel.kt", 'android.os.Build.MODEL ?: "TV"', 'System.getProperty("os.name") ?: "PC"')
sub("ui/Theme.kt", "val pngAvatars: Map<String, Int> =", "val pngAvatars: Map<String, String> =")
sub("ui/Detail.kt", "androidx.activity.compose.BackHandler {", "BackHandler {")
sub("ui/SportsUi.kt", "androidx.activity.compose.BackHandler(", "BackHandler(")
sub("ui/Main.kt", "        val ne = e.nativeKeyEvent\n        val dir = when (ne.keyCode) { android.view.KeyEvent.KEYCODE_DPAD_UP -> 0; android.view.KeyEvent.KEYCODE_DPAD_DOWN -> 1; android.view.KeyEvent.KEYCODE_DPAD_LEFT -> 2; android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> 3; else -> -1 }",
    "        val dir = when (e.key) { androidx.compose.ui.input.key.Key.DirectionUp -> 0; androidx.compose.ui.input.key.Key.DirectionDown -> 1; androidx.compose.ui.input.key.Key.DirectionLeft -> 2; androidx.compose.ui.input.key.Key.DirectionRight -> 3; else -> -1 }")
sub("ui/Main.kt", "else if (ne.action != android.view.KeyEvent.ACTION_DOWN) true", "else if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) true")
sub("ui/Games.kt", "android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 70)", "ToneStub()")
sub("ui/Games.kt", "android.media.ToneGenerator.", "ToneStub.")
sub(P, "@OptIn(UnstableApi::class, ", "@OptIn(")
sub(P, "                        httpFactory.setUserAgent(uas[variant % uas.size])\n", "")

sub("ui/Main.kt", "import androidx.compose.ui.input.key.onKeyEvent\n", "import androidx.compose.ui.input.key.onKeyEvent\nimport androidx.compose.ui.input.key.key\nimport androidx.compose.ui.input.key.type\n")

# restos de nombres de recursos sin resolver
for f in KT_DST.rglob("*.kt"):
    t = f.read_text(encoding="utf8")
    if "R_DRAWABLE_" in t: errors.append(f"{f.name}: quedan R_DRAWABLE_ sin resolver")
if errors:
    print("AVISOS DEL PORTE:"); [print(" -", e) for e in errors]
else: print("Porte completo sin avisos")


