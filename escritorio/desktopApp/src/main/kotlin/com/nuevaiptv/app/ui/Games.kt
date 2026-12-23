package com.nuevaiptv.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

/** Juegos de la casa: dos juegos propios, hechos para jugar con el control remoto (flechas + OK), con el dedo o con teclado. */
private class GameDef(val id: String, val title: String, val tag: String, val es: String, val en: String)

private val GAMES = listOf(
    GameDef("firefly", "Luciérnaga", "Arcade · Flechas o dedo", "Guía a la luciérnaga: junta destellos y esquiva las espinas de la tormenta.", "Guide the firefly: gather sparks and dodge the storm thorns."),
    GameDef("echo", "Eco Neón", "Memoria · Flechas o toques", "Mira la secuencia de luces y sonidos y repítela sin fallar. Cada ronda suma una más.", "Watch the light-and-sound sequence and repeat it. Each round adds one more."),
)

// ------------------------------------------------------------------ pantalla de juegos
@Composable
fun GamesScreen(vm: AppViewModel) {
    val ph = LocalPhone.current
    var feat by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(7000); feat = (feat + 1) % GAMES.size } }
    val first = remember { FocusRequester() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            val g = GAMES[feat]
            Box(Modifier.fillMaxWidth().padding(horizontal = if (ph) 12.dp else 48.dp).height(if (ph) 250.dp else 330.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0C0D12)).border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(20.dp))) {
                Crossfade(feat, label = "gfeat") { i -> GameArt(GAMES[i].id, Modifier.fillMaxSize().then(if (ph) Modifier else Modifier.padding(start = 360.dp)), 0f) }
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xF00C0D12), Color(0xB00C0D12), Color.Transparent), endX = if (ph) 900f else 1500f)))
                Column(Modifier.align(Alignment.CenterStart).padding(horizontal = if (ph) 18.dp else 36.dp).widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(if (ph) 6.dp else 10.dp)) {
                    Text(t("JUEGO DESTACADO", "FEATURED GAME"), color = Color(0xFFFF5B5B), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    Text(g.title, fontSize = if (ph) 30.sp else 48.sp, fontWeight = FontWeight.Black)
                    Text(g.tag, color = Pal.text, fontSize = if (ph) 13.sp else 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(t(g.es, g.en), color = Pal.dim, fontSize = if (ph) 12.sp else 15.sp, maxLines = 2)
                    Btn("▶  " + t("Jugar", "Play"), false, { vm.push(Route.Game(g.id)) }, Modifier.padding(top = 4.dp).focusRequester(first), light = true)
                }
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    GAMES.indices.forEach { i -> Box(Modifier.size(width = if (i == feat) 18.dp else 7.dp, height = 7.dp).background(if (i == feat) Pal.accent else Color(0x66FFFFFF), RoundedCornerShape(4.dp))) }
                }
            }
        }
        item {
            Text(t("Juegos de la casa", "House games"), Modifier.padding(start = Dim.pad, top = 22.dp), fontSize = if (ph) 22.sp else 30.sp, fontWeight = FontWeight.Black)
            Text(t("Listos para jugar cuando quieras, también sin internet.", "Ready to play any time, even offline."), Modifier.padding(start = Dim.pad, top = 2.dp, bottom = 12.dp), color = Pal.dim, fontSize = if (ph) 13.sp else 16.sp)
            LazyRow(contentPadding = PaddingValues(horizontal = Dim.pad), horizontalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 20.dp)) {
                items(GAMES) { g ->
                    Column(Modifier.width(if (ph) 230.dp else 360.dp)) {
                        Focusable({ vm.push(Route.Game(g.id)) }, Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(16.dp), Color(0xFF0C0D12), 1.05f, idleBorder = false) { _ ->
                            GameArt(g.id, Modifier.fillMaxSize(), 0f)
                            Text(g.title.uppercase(), Modifier.align(Alignment.TopCenter).padding(top = if (ph) 12.dp else 18.dp), fontSize = if (ph) 20.sp else 30.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 1.sp)
                        }
                        Text(g.title, Modifier.padding(top = 8.dp), fontSize = if (ph) 15.sp else 19.sp, fontWeight = FontWeight.Bold)
                        val best = vm.store.gameBest(g.id)
                        Text(g.tag + if (best > 0) "  ·  " + t("Récord", "Best") + " $best" else "", color = Pal.dim, fontSize = if (ph) 11.sp else 13.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun GameRoute(vm: AppViewModel, id: String) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (id) { "echo" -> EchoGame(vm); else -> FireflyGame(vm) }
    }
}

// ------------------------------------------------------------------ arte (portadas y fondos)
/** Portada del juego dibujada con vectores propios (sirve también como fondo de la tarjeta destacada). */
@Composable
fun GameArt(id: String, modifier: Modifier = Modifier, t: Float = 0f) {
    Canvas(modifier) { if (id == "echo") drawEchoCover(size) else { drawFireflyScene(size, t); drawFirefly(Offset(size.width * 0.62f, size.height * 0.52f), size.minDimension * 0.045f, t, 1f) } }
}

private fun DrawScope.drawEchoCover(s: Size) {
    drawRect(Brush.radialGradient(listOf(Color(0xFF2A1458), Color(0xFF0B0820)), center = Offset(s.width * 0.5f, s.height * 0.55f), radius = s.maxDimension * 0.75f))
    val c = Offset(s.width * 0.5f, s.height * 0.62f); val R = s.minDimension * 0.46f
    echoPads(c, R, -1, 0f)
}

// ------------------------------------------------------------------ LUCIÉRNAGA
private class Orb(var x: Float, var y: Float, var life: Float, val ph: Float)
private class Thorn(var x: Float, var y: Float, var vx: Float, var vy: Float, val r: Float, var rot: Float)
private class Spark(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val c: Color)

private val starPts = run { val r = Random(7); List(70) { Triple(r.nextFloat(), r.nextFloat() * 0.8f, r.nextFloat()) } }

private fun DrawScope.drawFireflyScene(s: Size, t: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF050B1C), Color(0xFF0A2236), Color(0xFF0D3B3A)), 0f, s.height))
    starPts.forEach { (x, y, p) -> drawCircle(Color.White.copy(alpha = 0.35f + 0.45f * (0.5f + 0.5f * sin(t * 1.6f + p * 20f))), s.minDimension * (0.0025f + 0.003f * p), Offset(x * s.width, y * s.height)) }
    // luna
    val m = Offset(s.width * 0.84f, s.height * 0.2f); val mr = s.minDimension * 0.07f
    drawCircle(Brush.radialGradient(listOf(Color(0x44FFF3C4), Color.Transparent), m, mr * 3.2f), mr * 3.2f, m)
    drawCircle(Color(0xFFFFF1BA), mr, m); drawCircle(Color(0xFF0A2236), mr * 0.86f, m + Offset(mr * 0.42f, -mr * 0.12f))
    // pasto en siluetas
    val g = Path().apply {
        moveTo(0f, s.height); lineTo(0f, s.height * 0.9f)
        var x = 0f; var k = 0
        while (x < s.width + 40f) { val hh = s.height * (0.84f + 0.07f * ((k * 37) % 7) / 7f); lineTo(x + s.width * 0.012f, hh); lineTo(x + s.width * 0.028f, s.height * 0.92f); x += s.width * 0.034f; k++ }
        lineTo(s.width, s.height); close()
    }
    drawPath(g, Color(0xFF04110F))
}

private fun DrawScope.drawFirefly(p: Offset, r: Float, t: Float, alpha: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0xAAF6FF7A), Color(0x33B8F25A), Color.Transparent), p, r * 6f), r * 6f, p, alpha = alpha)
    val flap = 0.55f + 0.45f * sin(t * 28f)
    val wing = Color(0x99CFF3FF)
    drawOval(wing.copy(alpha = wing.alpha * alpha), Offset(p.x - r * 1.9f, p.y - r * (1.9f * flap) - r * 0.6f), Size(r * 1.7f, r * 1.9f * flap))
    drawOval(wing.copy(alpha = wing.alpha * alpha), Offset(p.x + r * 0.2f, p.y - r * (1.9f * flap) - r * 0.6f), Size(r * 1.7f, r * 1.9f * flap))
    drawOval(Color(0xFF2B2A33).copy(alpha = alpha), Offset(p.x - r * 0.75f, p.y - r * 1.05f), Size(r * 1.5f, r * 1.5f))               // cabeza + tórax
    drawOval(Color(0xFFFFF27A).copy(alpha = alpha), Offset(p.x - r * 0.62f, p.y + r * 0.15f), Size(r * 1.24f, r * 1.7f))             // farolito
    drawCircle(Color.White.copy(alpha = 0.9f * alpha), r * 0.28f, Offset(p.x, p.y + r * 0.8f))
}

private class FireflyWorld(val best0: Int) {
    var w = 1f; var h = 1f
    var px = 0f; var py = 0f
    var lives by mutableIntStateOf(3); var score by mutableIntStateOf(0); var combo by mutableIntStateOf(0)
    var comboT = 0f; var inv = 0f; var t = 0f; var acc = 0f
    var state by mutableIntStateOf(0)   // 0 listo · 1 jugando · 2 pausa · 3 fin
    var best by mutableIntStateOf(best0); var newBest by mutableStateOf(false)
    val orbs = ArrayList<Orb>(); val thorns = ArrayList<Thorn>(); val sparks = ArrayList<Spark>()
    val key = BooleanArray(4)          // izq, der, arriba, abajo
    var touch: Offset? = null
    private var vx = 0f; private var vy = 0f
    private val rnd = Random(System.nanoTime())
    val u: Float get() = min(w, h) / 100f

    fun reset() {
        lives = 3; score = 0; combo = 0; comboT = 0f; inv = 0f; t = 0f; acc = 0f; newBest = false
        px = w / 2; py = h * 0.62f; vx = 0f; vy = 0f
        orbs.clear(); thorns.clear(); sparks.clear(); touch = null
        repeat(3) { spawnOrb() }
        state = 1
    }
    private fun spawnOrb() { orbs.add(Orb(u * 8 + rnd.nextFloat() * (w - u * 16), u * 14 + rnd.nextFloat() * (h * 0.72f - u * 14), 6.5f + rnd.nextFloat() * 2f, rnd.nextFloat() * 6f)) }
    private fun spawnThorn() {
        val side = rnd.nextInt(4); val r = u * (2.8f + rnd.nextFloat() * 2.2f)
        val tx = w * (0.2f + 0.6f * rnd.nextFloat()); val ty = h * (0.2f + 0.5f * rnd.nextFloat())
        val sx: Float; val sy: Float
        when (side) { 0 -> { sx = -r * 2; sy = rnd.nextFloat() * h }; 1 -> { sx = w + r * 2; sy = rnd.nextFloat() * h }; 2 -> { sx = rnd.nextFloat() * w; sy = -r * 2 }; else -> { sx = rnd.nextFloat() * w; sy = h + r * 2 } }
        val sp = u * (9f + min(t * 0.28f, 17f) + rnd.nextFloat() * 5f); val d = hypot(tx - sx, ty - sy).coerceAtLeast(1f)
        thorns.add(Thorn(sx, sy, (tx - sx) / d * sp, (ty - sy) / d * sp, r, rnd.nextFloat() * 6f))
    }
    private fun burst(x: Float, y: Float, c: Color, n: Int) { repeat(n) { val a = rnd.nextFloat() * 6.283f; val s = u * (6f + rnd.nextFloat() * 18f); sparks.add(Spark(x, y, cos(a) * s, sin(a) * s, 0.5f + rnd.nextFloat() * 0.5f, c)) } }

    fun step(dtRaw: Float, onOver: (Int) -> Unit) {
        val dt = dtRaw.coerceAtMost(0.05f)
        // las partículas siguen vivas aunque el juego esté en pausa o terminado
        sparks.removeAll { it.life <= 0f }
        sparks.forEach { it.life -= dt; it.x += it.vx * dt; it.y += it.vy * dt }
        if (state != 1) return
        t += dt; acc += dt * 2f; if (acc >= 1f) { score += acc.toInt(); acc -= acc.toInt() }
        if (inv > 0f) inv -= dt
        if (comboT > 0f) { comboT -= dt; if (comboT <= 0f) combo = 0 }
        // movimiento: dedo (sigue el toque) o flechas (con inercia suave)
        val tp = touch
        if (tp != null) { val k = min(1f, dt * 9f); px += (tp.x - px) * k; py += (tp.y - py) * k }
        else {
            val dx = (if (key[1]) 1f else 0f) - (if (key[0]) 1f else 0f); val dy = (if (key[3]) 1f else 0f) - (if (key[2]) 1f else 0f)
            val n = hypot(dx, dy).coerceAtLeast(1f); val sp = u * 46f
            vx += (dx / n * sp - vx) * min(1f, dt * 10f); vy += (dy / n * sp - vy) * min(1f, dt * 10f)
            px += vx * dt; py += vy * dt
        }
        px = px.coerceIn(u * 3f, w - u * 3f); py = py.coerceIn(u * 3f, h - u * 3f)
        // destellos
        val it = orbs.iterator()
        while (it.hasNext()) {
            val o = it.next(); o.life -= dt
            if (hypot(o.x - px, o.y - py) < u * 5.6f) { combo = (if (comboT > 0f) combo + 1 else 1).coerceAtMost(5); comboT = 2.4f; score += 10 * combo; burst(o.x, o.y, Color(0xFFF6FF7A), 14); it.remove(); spawnOrb() }
            else if (o.life <= 0f) { it.remove(); spawnOrb() }
        }
        // espinas
        val want = (3 + (t / 9f).toInt()).coerceAtMost(13)
        while (thorns.size < want) spawnThorn()
        val ti = thorns.iterator()
        while (ti.hasNext()) {
            val th = ti.next(); th.x += th.vx * dt; th.y += th.vy * dt; th.rot += dt * 2.4f
            if (th.x < -th.r * 4 || th.x > w + th.r * 4 || th.y < -th.r * 4 || th.y > h + th.r * 4) { ti.remove(); continue }
            if (inv <= 0f && hypot(th.x - px, th.y - py) < u * 2.6f + th.r * 0.82f) {
                lives--; inv = 1.7f; combo = 0; comboT = 0f; burst(px, py, Color(0xFFFF5A6E), 22); ti.remove()
                if (lives <= 0) { state = 3; if (score > best) { best = score; newBest = true }; onOver(score); return }
            }
        }
    }
}

@Composable
private fun FireflyGame(vm: AppViewModel) {
    val g = remember { FireflyWorld(vm.store.gameBest("firefly")) }
    var frame by remember { mutableIntStateOf(0) }
    val fr = remember { FocusRequester() }
    val ph = LocalPhone.current
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) { withFrameNanos { now -> val dt = if (last == 0L) 0f else (now - last) / 1e9f; last = now; g.step(dt) { s -> if (s >= vm.store.gameBest("firefly")) vm.store.setGameBest("firefly", s) }; frame++ } }
    }
    fun start() { g.reset(); runCatching { fr.requestFocus() } }
    Box(Modifier.fillMaxSize()
        .onKeyEvent { e ->
            val down = e.type == KeyEventType.KeyDown
            val idx = when (e.key) { Key.DirectionLeft, Key.A -> 0; Key.DirectionRight, Key.D -> 1; Key.DirectionUp, Key.W -> 2; Key.DirectionDown, Key.S -> 3; else -> -1 }
            if (idx >= 0) { g.key[idx] = down; if (down) g.touch = null; true }
            else if (down && (e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.Spacebar)) {
                when (g.state) { 0, 3 -> start(); 1 -> g.state = 2; 2 -> g.state = 1 }; true
            } else false
        }.focusRequester(fr).focusable()
        .pointerInput(Unit) {
            detectDragGestures(onDragStart = { if (g.state == 1) g.touch = it }, onDragEnd = { g.touch = null }, onDragCancel = { g.touch = null }, onDrag = { c, _ -> if (g.state == 1) g.touch = c.position })
        }
        .pointerInput(Unit) { detectTapGestures(onTap = { when (g.state) { 0, 3 -> start(); 2 -> g.state = 1 } }) }) {
        Canvas(Modifier.fillMaxSize()) {
            frame.let { }
            if (g.w != size.width || g.h != size.height) { g.w = size.width; g.h = size.height; if (g.state == 0) { g.px = g.w / 2; g.py = g.h * 0.62f } }
            drawFireflyScene(size, g.t + 0.0f)
            val u = g.u
            g.orbs.forEach { o ->
                val a = if (o.life < 1.5f) (o.life / 1.5f).coerceIn(0f, 1f) else 1f
                val pulse = 1f + 0.18f * sin(g.t * 4f + o.ph)
                drawCircle(Brush.radialGradient(listOf(Color(0xCCF6FF7A), Color(0x44B8F25A), Color.Transparent), Offset(o.x, o.y), u * 7f * pulse), u * 7f * pulse, Offset(o.x, o.y), alpha = a)
                drawCircle(Color(0xFFFDFFD0), u * 1.7f, Offset(o.x, o.y), alpha = a)
            }
            g.thorns.forEach { th ->
                val c = Offset(th.x, th.y)
                drawCircle(Brush.radialGradient(listOf(Color(0x55FF3D6E), Color.Transparent), c, th.r * 2.1f), th.r * 2.1f, c)
                for (k in 0 until 9) { val a = th.rot + k * 0.698f; val tip = Offset(c.x + cos(a) * th.r * 1.45f, c.y + sin(a) * th.r * 1.45f)
                    drawLine(Color(0xFFB4163A), c, tip, strokeWidth = th.r * 0.38f, cap = StrokeCap.Round) }
                drawCircle(Color(0xFF2A0B18), th.r * 0.95f, c); drawCircle(Color(0xFFFF4D6D), th.r * 0.34f, c)
            }
            g.sparks.forEach { s -> drawCircle(s.c.copy(alpha = (s.life * 1.6f).coerceIn(0f, 1f)), u * 0.9f, Offset(s.x, s.y)) }
            if (g.state != 3 || g.lives > 0) {
                val blink = g.inv > 0f && ((g.inv * 12f).toInt() % 2 == 0)
                drawFirefly(Offset(g.px, g.py), u * 2.5f, g.t, if (blink) 0.35f else 1f)
            }
        }
        // marcador
        Row(Modifier.align(Alignment.TopStart).padding(if (ph) 12.dp else 28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            frame.let { }
            Text("✦ ${g.score}", fontSize = if (ph) 20.sp else 30.sp, fontWeight = FontWeight.Black, color = Color(0xFFF6FF7A))
            Text(t("Récord", "Best") + " ${g.best}", color = Pal.dim, fontSize = if (ph) 12.sp else 15.sp)
            if (g.combo > 1) Text("x${g.combo}", fontSize = if (ph) 18.sp else 26.sp, fontWeight = FontWeight.Black, color = Color(0xFF7CF3FF))
        }
        Row(Modifier.align(Alignment.TopEnd).padding(if (ph) 12.dp else 28.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            frame.let { }
            repeat(3) { i -> Text("●", fontSize = if (ph) 18.sp else 26.sp, color = if (i < g.lives) Color(0xFFFF5A6E) else Color(0x33FFFFFF)) }
        }
        frame.let { }
        when (g.state) {
            0 -> GameOverlay("LUCIÉRNAGA", t("Mueve con las flechas o arrastra el dedo.\nJunta los destellos y esquiva las espinas.", "Move with the arrows or drag your finger.\nCollect sparks and dodge the thorns."), t("Presiona OK para jugar", "Press OK to play"), t("Jugar", "Play")) { start() }
            2 -> GameOverlay(t("PAUSA", "PAUSED"), "", t("OK para seguir", "OK to resume"), t("Seguir", "Resume")) { g.state = 1; runCatching { fr.requestFocus() } }
            3 -> GameOverlay(t("¡SE APAGÓ LA LUZ!", "LIGHTS OUT!"), t("Puntos: ", "Score: ") + g.score + (if (g.newBest) "  ·  " + t("¡Nuevo récord!", "New best!") else "  ·  " + t("Récord ", "Best ") + g.best), t("Presiona OK para jugar otra vez", "Press OK to play again"), t("Otra vez", "Again")) { start() }
        }
    }
}

// ------------------------------------------------------------------ ECO NEÓN
private val echoCol = listOf(Color(0xFF22D3EE), Color(0xFFE879F9), Color(0xFFFACC15), Color(0xFF4ADE80))   // arriba, derecha, abajo, izquierda
private val echoMid = floatArrayOf(270f, 0f, 90f, 180f)

private fun DrawScope.echoPads(c: Offset, R: Float, lit: Int, pulse: Float) {
    val ring = R * 0.74f; val stroke = R * 0.46f
    for (i in 0 until 4) {
        val on = i == lit
        val col = echoCol[i]
        val start = echoMid[i] - 41f
        if (on) drawArc(col.copy(alpha = 0.35f), start - 3f, 88f, false, Offset(c.x - ring - stroke * 0.18f, c.y - ring - stroke * 0.18f), Size((ring + stroke * 0.18f) * 2, (ring + stroke * 0.18f) * 2), style = Stroke(stroke * 1.5f))
        drawArc(if (on) col else Color(col.red * 0.32f, col.green * 0.32f, col.blue * 0.32f, 1f), start, 82f, false, Offset(c.x - ring, c.y - ring), Size(ring * 2, ring * 2), style = Stroke(stroke))
        drawArc(Color.White.copy(alpha = if (on) 0.55f else 0.10f), start, 82f, false, Offset(c.x - ring - stroke * 0.40f, c.y - ring - stroke * 0.40f), Size((ring + stroke * 0.40f) * 2, (ring + stroke * 0.40f) * 2), style = Stroke(stroke * 0.08f))
    }
    drawCircle(Brush.radialGradient(listOf(Color(0xFF241648), Color(0xFF0E0A22)), c, R * 0.46f), R * 0.46f, c)
    drawCircle(Color(0x55FFFFFF), R * 0.46f, c, style = Stroke(R * 0.012f))
}

private const val E_READY = 0; private const val E_WATCH = 1; private const val E_INPUT = 2; private const val E_DONE = 3; private const val E_OVER = 4

@Composable
private fun EchoGame(vm: AppViewModel) {
    val seq = remember { mutableStateListOf<Int>() }
    var phase by remember { mutableIntStateOf(E_READY) }
    var lit by remember { mutableIntStateOf(-1) }
    var gen by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var best by remember { mutableIntStateOf(vm.store.gameBest("echo")) }
    var newBest by remember { mutableStateOf(false) }
    val round = seq.size
    val fr = remember { FocusRequester() }
    val ph = LocalPhone.current
    val tone = remember { runCatching { ToneStub() }.getOrNull() }
    DisposableEffect(Unit) { onDispose { runCatching { tone?.release() } } }
    val tones = intArrayOf(ToneStub.TONE_DTMF_1, ToneStub.TONE_DTMF_5, ToneStub.TONE_DTMF_9, ToneStub.TONE_DTMF_D)
    fun beep(p: Int, ms: Int) { runCatching { tone?.startTone(tones[p], ms) } }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    val scope = rememberCoroutineScope()

    LaunchedEffect(gen) {
        if (gen == 0) return@LaunchedEffect
        seq.clear(); newBest = false
        while (true) {
            seq.add(Random.nextInt(4))
            phase = E_WATCH; idx = 0; delay(750)
            val on = (460 - seq.size * 18).coerceAtLeast(190).toLong(); val gap = (220 - seq.size * 7).coerceAtLeast(90).toLong()
            for (p in seq.toList()) { lit = p; beep(p, on.toInt()); delay(on); lit = -1; delay(gap) }
            phase = E_INPUT
            snapshotFlow { phase }.first { it != E_INPUT }
            if (phase == E_OVER) break
            delay(650)
        }
    }
    fun press(p: Int) {
        if (phase != E_INPUT) return
        scope.launch { lit = p; beep(p, 160); delay(190); if (lit == p) lit = -1 }
        if (p == seq[idx]) { idx++; if (idx >= seq.size) phase = E_DONE }
        else {
            val score = seq.size - 1
            if (score > best) { best = score; newBest = true; vm.store.setGameBest("echo", score) }
            runCatching { tone?.startTone(ToneStub.TONE_CDMA_ABBR_ALERT, 400) }
            phase = E_OVER
        }
    }
    fun start() { gen++; runCatching { fr.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF2A1458), Color(0xFF0B0820)), radius = 1600f))
        .onKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
            val pad = when (e.key) { Key.DirectionUp, Key.W -> 0; Key.DirectionRight, Key.D -> 1; Key.DirectionDown, Key.S -> 2; Key.DirectionLeft, Key.A -> 3; else -> -1 }
            if (pad >= 0) { press(pad); true }
            else if (e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.Spacebar) { if (phase == E_READY || phase == E_OVER) start(); true }
            else false
        }.focusRequester(fr).focusable()) {
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures { o ->
                val c = Offset(size.width / 2f, size.height * 0.52f); val d = o - c
                val r = hypot(d.x, d.y); val R = min(size.width, size.height) * 0.43f
                if (r > R * 0.46f && r < R * 1.05f) {
                    val ang = (Math.toDegrees(atan2(d.y.toDouble(), d.x.toDouble())).toFloat() + 360f) % 360f
                    val pad = when { ang in 225f..315f -> 0; ang >= 315f || ang < 45f -> 1; ang in 45f..135f -> 2; else -> 3 }
                    press(pad)
                } else if (phase == E_READY || phase == E_OVER) start()
            }
        }) {
            val c = Offset(size.width / 2f, size.height * 0.52f); val R = min(size.width, size.height) * 0.43f
            echoPads(c, R, lit, 0f)
        }
        // centro: ronda y mensaje
        Column(Modifier.align(Alignment.Center).offset(y = (if (ph) 14 else 24).dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (phase != E_READY) {
                Text("${round.coerceAtLeast(1)}", fontSize = if (ph) 40.sp else 64.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text(when (phase) { E_WATCH -> t("Mira…", "Watch…"); E_INPUT -> t("¡Tu turno!", "Your turn!"); E_DONE -> t("¡Bien!", "Nice!"); else -> "" }, fontSize = if (ph) 13.sp else 18.sp, color = Color(0xFFB9A8FF), fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.align(Alignment.TopStart).padding(if (ph) 12.dp else 28.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("◈ ${if (phase == E_DONE) round else (round - 1).coerceAtLeast(0)}", fontSize = if (ph) 20.sp else 30.sp, fontWeight = FontWeight.Black, color = Color(0xFF7CF3FF))
            Text(t("Récord", "Best") + " $best", color = Pal.dim, fontSize = if (ph) 12.sp else 15.sp)
        }
        when (phase) {
            E_READY -> GameOverlay("ECO NEÓN", t("Mira la secuencia de luces y sonidos y repítela\ncon las flechas o tocando los colores.", "Watch the lights and sounds, then repeat them\nwith the arrows or by tapping the colors."), t("Presiona OK para jugar", "Press OK to play"), t("Jugar", "Play")) { start() }
            E_OVER -> GameOverlay(t("¡FALLASTE!", "MISSED!"), t("Rondas: ", "Rounds: ") + (round - 1).coerceAtLeast(0) + (if (newBest) "  ·  " + t("¡Nuevo récord!", "New best!") else "  ·  " + t("Récord ", "Best ") + best), t("Presiona OK para jugar otra vez", "Press OK to play again"), t("Otra vez", "Again")) { start() }
        }
    }
}

// ------------------------------------------------------------------ tarjeta de inicio / fin
@Composable
private fun BoxScope.GameOverlay(title: String, body: String, hint: String, button: String, onGo: () -> Unit) {
    val ph = LocalPhone.current
    Box(Modifier.matchParentSize().background(Color(0xB3050810)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(24.dp)) {
            Text(title, fontSize = if (ph) 30.sp else 48.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp, textAlign = TextAlign.Center)
            if (body.isNotBlank()) Text(body, color = Pal.text, fontSize = if (ph) 14.sp else 18.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Btn("▶  $button", false, onGo, light = true)
            Text(hint, color = Pal.dim, fontSize = if (ph) 12.sp else 15.sp)
        }
    }
}
