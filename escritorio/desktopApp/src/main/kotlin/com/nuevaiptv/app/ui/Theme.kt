package com.nuevaiptv.app.ui

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import com.nuevaiptv.app.PosterResolver
import com.nuevaiptv.app.data.Kind
import com.nuevaiptv.app.data.cleanTitle
import com.nuevaiptv.app.data.Media

object Pal {
    // Gris casi negro neutro, como f.apk
    // Grafito frío con brillo metálico sutil: superficies con degradado vertical y filo de luz arriba
    val bg = Color(0xFF0B0C0F)
    val surface = Color(0xFF16181D)
    val surface2 = Color(0xFF1F2229)
    val line = Color(0xFF2A2E36)
    val accent = Color(0xFFFF1E1E)
    val text = Color(0xFFEDF0F5)
    val dim = Color(0xFF9AA2AF)
    /** Degradado metálico sutil sobre un color base (más claro arriba, más oscuro abajo). */
    fun metal(c: Color): Brush = Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(c, Color.White, if (c.luminance() > 0.6f) 0f else 0.10f), c, androidx.compose.ui.graphics.lerp(c, Color.Black, 0.20f)))
    /** Filo de luz: más brillante arriba, casi invisible abajo. */
    val rim: Brush = Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x14FFFFFF), Color(0x08FFFFFF)))
    val steel: Brush = Brush.verticalGradient(listOf(Color(0xFF555B69), Color(0xFF3A3F4B), Color(0xFF2A2E38)))
    val ok = Color(0xFF34D399)
    val gold = Color(0xFFFBBF24)
}

/** Tipografía: Lato para texto normal y Poppins para títulos y botones (licencia OFL). */
// f.apk usa la fuente del sistema (Roboto), con títulos en negrita.
val AppFont = androidx.compose.ui.text.font.FontFamily.Default

private fun appTypography(): Typography {
    val b = Typography()
    fun f(s: androidx.compose.ui.text.TextStyle) = s.copy(fontFamily = AppFont)
    return Typography(b.displayLarge.let(::f), b.displayMedium.let(::f), b.displaySmall.let(::f), b.headlineLarge.let(::f), b.headlineMedium.let(::f), b.headlineSmall.let(::f),
        b.titleLarge.let(::f), b.titleMedium.let(::f), b.titleSmall.let(::f), b.bodyLarge.let(::f), b.bodyMedium.let(::f), b.bodySmall.let(::f),
        b.labelLarge.let(::f), b.labelMedium.let(::f), b.labelSmall.let(::f))
}

val LocalEn = compositionLocalOf { false }
val LocalPhone = compositionLocalOf { false }   // pantalla pequeña (teléfono)
val LocalNarrow = compositionLocalOf { false }  // ancho menor a 720 dp (teléfono en vertical)

/** Medidas que se adaptan: teléfono = más compacto; TV/tablet = como el diseño original. */
object Dim {
    val pad: androidx.compose.ui.unit.Dp @Composable get() = if (LocalPhone.current) 14.dp else 48.dp
    val pad2: androidx.compose.ui.unit.Dp @Composable get() = if (LocalPhone.current) 14.dp else 40.dp
    val posterW: androidx.compose.ui.unit.Dp @Composable get() = if (LocalPhone.current) 112.dp else 138.dp
    val posterH: androidx.compose.ui.unit.Dp @Composable get() = if (LocalPhone.current) 166.dp else 205.dp
    val gridMin: androidx.compose.ui.unit.Dp @Composable get() = if (LocalPhone.current) 108.dp else 134.dp
}
@Composable fun t(es: String, en: String) = if (LocalEn.current) en else es

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    val cs = darkColorScheme(
        primary = Pal.accent, background = Pal.bg, surface = Pal.surface, onPrimary = Color.White,
        onBackground = Pal.text, onSurface = Pal.text, secondary = Pal.accent,
    )
    MaterialTheme(colorScheme = cs, typography = appTypography()) {
        Surface(color = Color.Transparent, contentColor = Pal.text,
            modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF151518), Pal.bg, Color(0xFF060607))))) {
            ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = AppFont)) { content() }
        }
    }
}

/** Contenedor que se puede enfocar con el control remoto y tocar con el dedo. Foco = borde rojo. */
@Composable
fun Focusable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    bg: Color = Pal.surface,
    grow: Float = 1.08f,
    onFocus: (() -> Unit)? = null,
    idleBorder: Boolean = true,
    extFr: androidx.compose.ui.focus.FocusRequester? = null,
    content: @Composable BoxScope.(Boolean) -> Unit,
) {
    val fr = extFr ?: remember { androidx.compose.ui.focus.FocusRequester() }
    val entry = remember { FocusNav.Entry(fr) }
    val focusOk = LocalFocusOk.current
    DisposableEffect(focusOk) { if (focusOk) FocusNav.entries.add(entry); onDispose { FocusNav.entries.remove(entry); if (entry.has) { entry.has = false; FocusNav.focused-- } } }
    var f by remember { mutableStateOf(false) }
    val sc = animateFloatAsState(if (f) grow else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 520f), label = "s")
    val ring = animateFloatAsState(if (f) 1f else 0f, androidx.compose.animation.core.tween(140), label = "r")
    Box(
        modifier
            .graphicsLayer { val v = sc.value; scaleX = v; scaleY = v }
            .then(if (ring.value > 0.02f) Modifier.shadow((18 * ring.value).dp, shape, ambientColor = Pal.accent.copy(alpha = 0.55f), spotColor = Pal.accent.copy(alpha = 0.75f)) else Modifier)
            .clip(shape)
            .then(if (bg.alpha > 0.05f) Modifier.background(Pal.metal(bg)) else Modifier)
            // border(0.dp) dibuja una línea finísima en Compose: solo se pone borde cuando hace falta
            .then(if (ring.value > 0.02f) Modifier.border(2.5.dp, Pal.accent.copy(alpha = ring.value), shape) else if (idleBorder) Modifier.border(1.dp, Pal.rim, shape) else Modifier)
            .onGloballyPositioned { entry.rect = it.boundsInWindow() }
            .onFocusChanged { val now = it.isFocused; if (now != entry.has) { entry.has = now; if (now) { FocusNav.focused++; FocusNav.last = entry.rect; FocusNav.lastFr = fr } else FocusNav.focused-- }; f = now; if (now) onFocus?.invoke() }
            .focusRequester(fr)
            .focusProperties { canFocus = focusOk }.clickable(onClick = onClick)
    ) { content(f) }
}

@Composable
fun Pill(text: String, selected: Boolean = false, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ph = LocalPhone.current
    Focusable(onClick, modifier, RoundedCornerShape(50), if (selected) Color(0xFF2E2E37) else Color(0x33FFFFFF).compositeOver(Pal.bg), 1.04f) { f ->
        Text(text, Modifier.padding(horizontal = if (ph) 16.dp else 20.dp, vertical = if (ph) 8.dp else 12.dp), color = Pal.text,
            fontSize = if (ph) 13.sp else 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Botón redondeado. primary = rojo; si no, gris translúcido. wide = ocupa todo el ancho. */
@Composable
fun Btn(text: String, primary: Boolean = false, onClick: () -> Unit, modifier: Modifier = Modifier, wide: Boolean = false, light: Boolean = false, pill: Boolean = false) {
    Focusable(onClick, modifier, RoundedCornerShape(if (light || pill) 50 else 10), if (light) Color.White else if (primary) Pal.accent else Color(0xFF2B2B34), 1.04f, idleBorder = false) { _ ->
        Text(text, (if (wide) Modifier.fillMaxWidth() else Modifier).padding(horizontal = if (LocalPhone.current) 16.dp else 22.dp, vertical = if (LocalPhone.current) 9.dp else 12.dp), color = if (light) Color.Black else Color.White, fontSize = if (LocalPhone.current) 14.sp else 15.sp, overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Bold, maxLines = 1, textAlign = if (wide) androidx.compose.ui.text.style.TextAlign.Center else null)
    }
}

/** Póster con título y año debajo (se lee bien sin control remoto). */
@Composable
fun Poster(m: Media, onClick: () -> Unit, modifier: Modifier = Modifier, progress: Float = 0f, rank: Int? = null, watched: Boolean = false, showMeta: Boolean = false, wide: Boolean = false, fill: Boolean = false) {
    Column(if (fill) modifier.fillMaxWidth() else modifier.width(if (wide) Dim.posterW * 2.1f else Dim.posterW)) {
        Focusable(onClick, if (fill) Modifier.fillMaxWidth().aspectRatio(2f / 3f) else Modifier.fillMaxWidth().height(Dim.posterH), RoundedCornerShape(10.dp), Pal.surface, 1.06f, idleBorder = false) { _ ->
            var alt by remember(m.key) { mutableStateOf<String?>(null) }
            var broken by remember(m.key) { mutableStateOf(false) }
            val needAlt = m.poster.isNullOrBlank() || broken
            LaunchedEffect(m.key, needAlt) { if (needAlt && alt == null) alt = PosterResolver.fn?.invoke(m) }
            val shown = if (needAlt) alt else m.poster
            Thumb(shown, 342, 513, Modifier.fillMaxSize(), desc = if (needAlt) null else m.name, onGiveUp = { broken = true })
            if (shown.isNullOrBlank()) NoCover(m)
            // f.apk no muestra la nota sobre el póster; y "Recién agregado" solo en lo de los últimos 3 días
            if (wide) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color(0xDD000000))))
                if (rank != null) Text("TOP\n$rank", Modifier.align(Alignment.TopStart).padding(10.dp).background(Pal.accent, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 4.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(cleanTitle(m.name), Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (!wide && m.kind == Kind.MOVIE && m.added > 0 && System.currentTimeMillis() / 1000 - m.added < 3 * 86400 && !watched)
                Text(t("Recién agregado", "Recently added"), Modifier.align(Alignment.TopCenter).padding(top = 6.dp).background(Pal.accent, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp), color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (watched) Text("✓", Modifier.align(Alignment.BottomEnd).padding(5.dp).background(Pal.ok, CircleShape).padding(horizontal = 5.dp), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            if (progress > 0f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x66FFFFFF))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(Pal.accent))
            }
        }
        if (fill) {
            Text(cleanTitle(m.name), Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val r = m.rating
            Row(Modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                val meta = listOfNotNull(m.year?.take(4), if (m.kind == Kind.SERIES) t("Serie", "Series") else null).joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, Modifier.weight(1f, false), color = Pal.dim, fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                if (r > 0) { Text("★", color = Color(0xFF29B6F6), fontSize = 12.sp, maxLines = 1, softWrap = false); Text(String.format("%.1f", if (r > 5) r else r * 2), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
            }
        } else if (showMeta) {
            Text(m.name, Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp), color = Pal.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(m.year?.take(4), if (m.kind == Kind.SERIES) t("Serie", "Series") else null).joinToString(" · ")
            if (meta.isNotBlank()) Text(meta, Modifier.padding(horizontal = 2.dp), color = Pal.dim, fontSize = 10.5.sp, maxLines = 1)
        }
    }
}

/** Fila "Top": número grande con contorno junto al póster, como Netflix / Future. */
@Composable
fun RankedPoster(rank: Int, m: Media, onClick: () -> Unit, progress: Float = 0f, watched: Boolean = false) {
    val fs = if (LocalPhone.current) 128.sp else 160.sp
    var focused by remember { mutableStateOf(false) }
    Row(Modifier.padding(end = 8.dp).onFocusChanged { focused = it.hasFocus }, verticalAlignment = Alignment.Bottom) {
        if (!(focused && !LocalPhone.current)) Box(Modifier.offset(x = 0.dp), contentAlignment = Alignment.BottomCenter) {
            // Número con relleno degradado y contorno que se desvanece hacia abajo, como f.apk
            Text("$rank", style = androidx.compose.ui.text.TextStyle(fontSize = fs, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp,
                brush = Brush.verticalGradient(listOf(Color(0xFF3A3A42), Color(0xFF111114), Color(0xFF050506)))))
            Text("$rank", style = androidx.compose.ui.text.TextStyle(fontSize = fs, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp,
                brush = Brush.verticalGradient(listOf(Color(0xCCFFFFFF), Color(0x66FFFFFF), Color(0x11FFFFFF))), drawStyle = Stroke(width = 5f, join = androidx.compose.ui.graphics.StrokeJoin.Round, cap = androidx.compose.ui.graphics.StrokeCap.Round)))
        }
        Poster(m, onClick, Modifier.offset(x = if (focused && !LocalPhone.current) 0.dp else (-22).dp), progress = progress, watched = watched, showMeta = false, rank = rank, wide = focused && !LocalPhone.current)
    }
}

@Composable
fun SectionTitle(title: String, count: Int? = null, flag: String? = null, start: androidx.compose.ui.unit.Dp = Dim.pad) {
    Row(Modifier.padding(start = start, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (flag != null) Text("$flag ", fontSize = 20.sp)
        Text(title, color = Pal.text, fontSize = if (LocalPhone.current) 20.sp else 26.sp, fontWeight = FontWeight.Bold)
        if (count != null) Text("  $count", color = Pal.dim, fontSize = 13.sp)
    }
}

/** Marca EP (E volteada + P compartiendo el palo). size = alto aproximado. */
@Composable
fun Logo(size: Int = 28) {
    // Logo metálico con delineado de acero (PNG transparente con margen; el factor compensa ese margen)
    val h = size * 1.3f * 1.4f
    androidx.compose.foundation.Image(resPainter("drawable/ep_logo_metal.png"), "EP",
        Modifier.size(width = (h * 1.25f).dp, height = h.dp))
}

private val avatarPairs = mapOf(
    0xFFE5202BL to 0xFF7A0F17L, 0xFF2563EBL to 0xFF12307DL, 0xFF059669L to 0xFF03422EL,
    0xFFD97706L to 0xFF73400AL, 0xFF7C3AEDL to 0xFF3E1D7EL, 0xFFDB2777L to 0xFF6F1239L,
    0xFF0891B2L to 0xFF0A4354L, 0xFF4F46E5L to 0xFF221D7AL,
)

/** Iconos PNG de perfil incluidos en la app (res/drawable-nodpi/av_*.png). */
val pngAvatars: Map<String, String> = linkedMapOf(
    "png:fox" to "drawable/av_fox.png",
    "png:cat" to "drawable/av_cat.png",
    "png:panda" to "drawable/av_panda.png",
    "png:robot" to "drawable/av_robot.png",
    "png:astro" to "drawable/av_astro.png",
    "png:owl" to "drawable/av_owl.png",
    "png:alien" to "drawable/av_alien.png",
    "png:ninja" to "drawable/av_ninja.png",
    "png:bear" to "drawable/av_bear.png",
    "png:rabbit" to "drawable/av_rabbit.png",
    "png:penguin" to "drawable/av_penguin.png",
    "png:monster" to "drawable/av_monster.png",
    "png:crown" to "drawable/av_crown.png",
    "png:rocket" to "drawable/av_rocket.png",
    "png:cool" to "drawable/av_cool.png",
    "png:wolf" to "drawable/av_wolf.png"
)

val netflixAvatars = listOf(
    "nf:smile", "nf:cool", "nf:robot", "nf:cat", "nf:fox", "nf:star",
    "nf:crown", "nf:hero", "nf:cine", "nf:gamer", "nf:alien", "nf:kids",
)

/** Avatares vectoriales estilo streaming (nítidos a cualquier tamaño, sin depender de fuentes externas). */
@Composable
fun NetflixAvatarArt(id: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Brillo superior sutil estilo tarjeta glossy
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), 0f, h * 0.55f))
        val ink = Color.White
        val dark = Color(0xFF121218)
        val stroke = Stroke(width = (w * 0.085f).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (id) {
            "nf:smile" -> {
                drawCircle(ink, w * 0.085f, Offset(w * 0.34f, h * 0.40f))
                drawCircle(ink, w * 0.085f, Offset(w * 0.66f, h * 0.40f))
                drawArc(ink, 18f, 144f, false, Offset(w * 0.24f, h * 0.36f), Size(w * 0.52f, h * 0.38f), style = stroke)
            }
            "nf:cool" -> {
                drawRoundRect(dark, Offset(w * 0.16f, h * 0.31f), Size(w * 0.29f, h * 0.20f), CornerRadius(w * 0.07f, w * 0.07f))
                drawRoundRect(dark, Offset(w * 0.55f, h * 0.31f), Size(w * 0.29f, h * 0.20f), CornerRadius(w * 0.07f, w * 0.07f))
                drawLine(dark, Offset(w * 0.44f, h * 0.38f), Offset(w * 0.56f, h * 0.38f), w * 0.065f)
                drawLine(ink.copy(alpha = 0.65f), Offset(w * 0.21f, h * 0.36f), Offset(w * 0.30f, h * 0.36f), w * 0.035f, StrokeCap.Round)
                drawLine(ink.copy(alpha = 0.65f), Offset(w * 0.60f, h * 0.36f), Offset(w * 0.69f, h * 0.36f), w * 0.035f, StrokeCap.Round)
                drawArc(ink, 22f, 136f, false, Offset(w * 0.29f, h * 0.44f), Size(w * 0.42f, h * 0.28f), style = stroke)
            }
            "nf:robot" -> {
                drawLine(ink, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.25f), w * 0.06f, StrokeCap.Round)
                drawCircle(Color(0xFFFBBF24), w * 0.07f, Offset(w * 0.50f, h * 0.12f))
                drawRoundRect(ink.copy(alpha = 0.92f), Offset(w * 0.20f, h * 0.25f), Size(w * 0.60f, h * 0.52f), CornerRadius(w * 0.12f, w * 0.12f))
                drawRoundRect(dark, Offset(w * 0.27f, h * 0.36f), Size(w * 0.46f, h * 0.17f), CornerRadius(w * 0.07f, w * 0.07f))
                drawCircle(Color(0xFF34D399), w * 0.055f, Offset(w * 0.39f, h * 0.445f))
                drawCircle(Color(0xFF34D399), w * 0.055f, Offset(w * 0.61f, h * 0.445f))
                drawLine(dark, Offset(w * 0.35f, h * 0.64f), Offset(w * 0.65f, h * 0.64f), w * 0.065f, StrokeCap.Round)
            }
            "nf:cat" -> {
                val ears = Path().apply {
                    moveTo(w * 0.22f, h * 0.44f); lineTo(w * 0.26f, h * 0.18f); lineTo(w * 0.42f, h * 0.32f); close()
                    moveTo(w * 0.78f, h * 0.44f); lineTo(w * 0.74f, h * 0.18f); lineTo(w * 0.58f, h * 0.32f); close()
                }
                drawPath(ears, ink.copy(alpha = 0.9f))
                drawCircle(ink, w * 0.28f, Offset(w * 0.50f, h * 0.54f))
                drawCircle(dark, w * 0.05f, Offset(w * 0.40f, h * 0.50f))
                drawCircle(dark, w * 0.05f, Offset(w * 0.60f, h * 0.50f))
                drawCircle(Color(0xFFF472B6), w * 0.045f, Offset(w * 0.50f, h * 0.59f))
                drawLine(dark, Offset(w * 0.16f, h * 0.56f), Offset(w * 0.31f, h * 0.58f), w * 0.035f, StrokeCap.Round)
                drawLine(dark, Offset(w * 0.16f, h * 0.65f), Offset(w * 0.31f, h * 0.63f), w * 0.035f, StrokeCap.Round)
                drawLine(dark, Offset(w * 0.69f, h * 0.58f), Offset(w * 0.84f, h * 0.56f), w * 0.035f, StrokeCap.Round)
                drawLine(dark, Offset(w * 0.69f, h * 0.63f), Offset(w * 0.84f, h * 0.65f), w * 0.035f, StrokeCap.Round)
            }
            "nf:fox" -> {
                val head = Path().apply {
                    moveTo(w * 0.20f, h * 0.22f); lineTo(w * 0.42f, h * 0.36f); lineTo(w * 0.58f, h * 0.36f)
                    lineTo(w * 0.80f, h * 0.22f); lineTo(w * 0.78f, h * 0.58f); lineTo(w * 0.50f, h * 0.80f); lineTo(w * 0.22f, h * 0.58f); close()
                }
                drawPath(head, Color(0xFFFDE68A))
                val snout = Path().apply {
                    moveTo(w * 0.28f, h * 0.56f); lineTo(w * 0.50f, h * 0.54f); lineTo(w * 0.72f, h * 0.56f); lineTo(w * 0.50f, h * 0.80f); close()
                }
                drawPath(snout, ink)
                drawCircle(dark, w * 0.05f, Offset(w * 0.38f, h * 0.48f))
                drawCircle(dark, w * 0.05f, Offset(w * 0.62f, h * 0.48f))
                drawCircle(dark, w * 0.055f, Offset(w * 0.50f, h * 0.73f))
            }
            "nf:star" -> {
                val star = Path().apply {
                    val cx = w * 0.5f; val cy = h * 0.52f; val r1 = w * 0.36f; val r2 = w * 0.16f
                    for (k in 0 until 10) {
                        val a = Math.toRadians((-90 + k * 36).toDouble())
                        val r = if (k % 2 == 0) r1 else r2
                        val x = cx + (r * kotlin.math.cos(a)).toFloat()
                        val y = cy + (r * kotlin.math.sin(a)).toFloat()
                        if (k == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(star, Color(0xFFFBBF24))
                drawCircle(dark, w * 0.042f, Offset(w * 0.42f, h * 0.49f))
                drawCircle(dark, w * 0.042f, Offset(w * 0.58f, h * 0.49f))
                drawArc(dark, 20f, 140f, false, Offset(w * 0.40f, h * 0.50f), Size(w * 0.20f, h * 0.14f), style = Stroke(w * 0.055f, cap = StrokeCap.Round))
            }
            "nf:crown" -> {
                val crown = Path().apply {
                    moveTo(w * 0.18f, h * 0.70f); lineTo(w * 0.18f, h * 0.34f); lineTo(w * 0.36f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.24f); lineTo(w * 0.64f, h * 0.50f); lineTo(w * 0.82f, h * 0.34f); lineTo(w * 0.82f, h * 0.70f); close()
                }
                drawPath(crown, Color(0xFFFBBF24))
                drawRoundRect(Color(0xFFF59E0B), Offset(w * 0.18f, h * 0.67f), Size(w * 0.64f, h * 0.10f), CornerRadius(w * 0.04f, w * 0.04f))
                drawCircle(Color(0xFFE5202B), w * 0.045f, Offset(w * 0.50f, h * 0.56f))
            }
            "nf:hero" -> {
                val mask = Path().apply {
                    moveTo(w * 0.14f, h * 0.36f); lineTo(w * 0.38f, h * 0.31f); lineTo(w * 0.50f, h * 0.38f)
                    lineTo(w * 0.62f, h * 0.31f); lineTo(w * 0.86f, h * 0.36f); lineTo(w * 0.80f, h * 0.55f)
                    lineTo(w * 0.50f, h * 0.50f); lineTo(w * 0.20f, h * 0.55f); close()
                }
                drawPath(mask, dark)
                drawOval(ink, Offset(w * 0.25f, h * 0.39f), Size(w * 0.16f, h * 0.09f))
                drawOval(ink, Offset(w * 0.59f, h * 0.39f), Size(w * 0.16f, h * 0.09f))
                drawArc(ink, 25f, 130f, false, Offset(w * 0.33f, h * 0.52f), Size(w * 0.34f, h * 0.22f), style = stroke)
            }
            "nf:cine" -> {
                drawRoundRect(ink, Offset(w * 0.20f, h * 0.36f), Size(w * 0.60f, h * 0.42f), CornerRadius(w * 0.08f, w * 0.08f))
                drawRoundRect(dark, Offset(w * 0.20f, h * 0.24f), Size(w * 0.60f, h * 0.14f), CornerRadius(w * 0.05f, w * 0.05f))
                drawLine(ink, Offset(w * 0.30f, h * 0.25f), Offset(w * 0.38f, h * 0.37f), w * 0.06f)
                drawLine(ink, Offset(w * 0.48f, h * 0.25f), Offset(w * 0.56f, h * 0.37f), w * 0.06f)
                drawLine(ink, Offset(w * 0.66f, h * 0.25f), Offset(w * 0.74f, h * 0.37f), w * 0.06f)
                val play = Path().apply { moveTo(w * 0.43f, h * 0.47f); lineTo(w * 0.63f, h * 0.57f); lineTo(w * 0.43f, h * 0.67f); close() }
                drawPath(play, Color(0xFFE5202B))
            }
            "nf:gamer" -> {
                drawRoundRect(ink, Offset(w * 0.16f, h * 0.34f), Size(w * 0.68f, h * 0.36f), CornerRadius(w * 0.18f, w * 0.18f))
                drawLine(dark, Offset(w * 0.32f, h * 0.44f), Offset(w * 0.32f, h * 0.60f), w * 0.07f, StrokeCap.Round)
                drawLine(dark, Offset(w * 0.24f, h * 0.52f), Offset(w * 0.40f, h * 0.52f), w * 0.07f, StrokeCap.Round)
                drawCircle(Color(0xFFE5202B), w * 0.055f, Offset(w * 0.67f, h * 0.46f))
                drawCircle(Color(0xFF2563EB), w * 0.055f, Offset(w * 0.59f, h * 0.56f))
                drawCircle(Color(0xFF059669), w * 0.055f, Offset(w * 0.75f, h * 0.56f))
            }
            "nf:alien" -> {
                drawLine(ink, Offset(w * 0.34f, h * 0.28f), Offset(w * 0.24f, h * 0.14f), w * 0.06f, StrokeCap.Round)
                drawLine(ink, Offset(w * 0.66f, h * 0.28f), Offset(w * 0.76f, h * 0.14f), w * 0.06f, StrokeCap.Round)
                drawCircle(Color(0xFF34D399), w * 0.06f, Offset(w * 0.24f, h * 0.14f))
                drawCircle(Color(0xFF34D399), w * 0.06f, Offset(w * 0.76f, h * 0.14f))
                drawOval(ink, Offset(w * 0.22f, h * 0.24f), Size(w * 0.56f, h * 0.56f))
                drawOval(dark, Offset(w * 0.31f, h * 0.42f), Size(w * 0.14f, h * 0.18f))
                drawOval(dark, Offset(w * 0.55f, h * 0.42f), Size(w * 0.14f, h * 0.18f))
                drawArc(dark, 25f, 130f, false, Offset(w * 0.39f, h * 0.58f), Size(w * 0.22f, h * 0.13f), style = Stroke(w * 0.055f, cap = StrokeCap.Round))
            }
            else -> { // nf:kids
                drawCircle(Color(0xFFFDE047), w * 0.27f, Offset(w * 0.50f, h * 0.52f))
                drawCircle(dark, w * 0.055f, Offset(w * 0.40f, h * 0.46f))
                drawCircle(dark, w * 0.055f, Offset(w * 0.60f, h * 0.46f))
                drawCircle(Color(0xFFFB7185), w * 0.055f, Offset(w * 0.31f, h * 0.56f))
                drawCircle(Color(0xFFFB7185), w * 0.055f, Offset(w * 0.69f, h * 0.56f))
                drawArc(dark, 15f, 150f, false, Offset(w * 0.36f, h * 0.47f), Size(w * 0.28f, h * 0.22f), style = Stroke(w * 0.065f, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
fun Avatar(name: String, color: Long, size: Int = 90, emoji: String = "") {
    val dark = avatarPairs[color] ?: 0xFF222228L
    val isImg = emoji.startsWith("file:") || emoji.startsWith("content:") || emoji.startsWith("http")
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 6).dp)).background(Brush.linearGradient(listOf(Color(color.toInt()), Color(dark.toInt())))), contentAlignment = Alignment.Center) {
        when {
            isImg -> {
                val px = (size * 3).coerceAtLeast(120)
                val src: Any = if (emoji.startsWith("file://")) java.io.File(emoji.removePrefix("file://")) else emoji
                Text(name.take(1).uppercase(), color = Color.White, fontSize = (size / 2).sp, fontWeight = FontWeight.Black)
                AsyncImage(
                    ImageRequest.Builder(coil3.compose.LocalPlatformContext.current).data(src).size(CoilSize(px, px)).crossfade(80).build(),
                    contentDescription = name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            emoji.startsWith("png:") -> pngAvatars[emoji]?.let { rid -> androidx.compose.foundation.Image(resPainter(rid), name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            emoji.startsWith("nf:") -> NetflixAvatarArt(emoji, Modifier.fillMaxSize())
            emoji.isNotEmpty() -> Text(emoji, fontSize = (size / 2).sp)
            else -> Text(name.take(1).uppercase(), color = Color.White, fontSize = (size / 2).sp, fontWeight = FontWeight.Black)
        }
    }
}

fun fmtTime(sec: Long): String {
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}

/** Rejilla de esqueleto con brillo suave mientras carga el contenido (en vez de un texto "Cargando…"). */
@Composable
fun SkeletonGrid(modifier: Modifier = Modifier) {
    val ph = LocalPhone.current
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "sk")
    val a by tr.animateFloat(0.35f, 0.75f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Adaptive(if (ph) 108.dp else 150.dp), modifier,
        horizontalArrangement = Arrangement.spacedBy(if (ph) 10.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (ph) 12.dp else 16.dp), userScrollEnabled = false) {
        items(24) {
            Column {
                Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).background(Color(0xFF26262E).copy(alpha = a), RoundedCornerShape(10.dp)))
                Box(Modifier.padding(top = 10.dp).fillMaxWidth(0.8f).height(12.dp).background(Color(0xFF26262E).copy(alpha = a * 0.8f), RoundedCornerShape(6.dp)))
                Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.5f).height(10.dp).background(Color(0xFF26262E).copy(alpha = a * 0.6f), RoundedCornerShape(5.dp)))
            }
        }
    }
}

/** Carátula de reemplazo con diseño propio (inicial grande + título limpio) cuando un título no trae imagen. */
@Composable
fun NoCover(m: Media) {
    val h = Math.abs(m.name.hashCode())
    val tint = listOf(Color(0xFF3B5BDB), Color(0xFF9C36B5), Color(0xFF0C8599), Color(0xFFD9480F), Color(0xFF2F9E44), Color(0xFFC2255C))[h % 6]
    val title = cleanTitle(m.name)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF22232A), Color(0xFF121216)))), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = 0.40f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(0f, 0f), radius = 600f)))
        Text(title.take(1).uppercase(), Modifier.align(Alignment.TopEnd).padding(end = 10.dp), color = Color.White.copy(alpha = 0.07f), fontSize = 96.sp, fontWeight = FontWeight.Black)
        Text(title, Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}
