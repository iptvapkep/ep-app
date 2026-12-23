package com.nuevaiptv.app.ui

import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size as CoilSize

private val tmdbRx = Regex("(image\\.tmdb\\.org/t/p/)(original|w\\d+|h\\d+)(/)")

/** Si la imagen viene de TMDB, pide una versión del tamaño justo (las "original" pesan varios MB). */
fun sizedUrl(url: String?, w: Int): String? {
    if (url.isNullOrBlank()) return null
    val b = when { w <= 185 -> "w185"; w <= 342 -> "w342"; w <= 500 -> "w500"; w <= 780 -> "w780"; else -> "w1280" }
    return tmdbRx.replace(url) { "${it.groupValues[1]}$b${it.groupValues[3]}" }
}

/** Imagen reducida al tamaño pedido (menos memoria y descarga más rápida). */
@Composable
fun Thumb(url: String?, w: Int, h: Int, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop, alpha: Float = 1f, desc: String? = null, onGiveUp: (() -> Unit)? = null) {
    val ctx = coil3.compose.LocalPlatformContext.current
    val cleanUrl = remember(url) { url?.trim()?.takeIf { it.isNotEmpty() } }
    // intento 0: tamaño reducido; 1: URL original; 2: otro reintento rápido; después se rinde (el Poster muestra el título)
    var tries by remember(cleanUrl) { mutableIntStateOf(0) }
    var failed by remember(cleanUrl) { mutableStateOf(false) }
    LaunchedEffect(tries) { if (tries == 2) { kotlinx.coroutines.delay(800); tries = 3 } }
    if (cleanUrl == null || failed) { if (failed && desc != null) Box(modifier.background(Color(0xFF1B1B21)), contentAlignment = Alignment.Center) { Text(desc, Modifier.padding(8.dp), color = Color(0xFFF3F5F9), fontSize = 12.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }; return }
    val data = if (tries == 0) sizedUrl(cleanUrl, w) else cleanUrl
    val req = ImageRequest.Builder(ctx).data(data).size(CoilSize(w, h)).crossfade(240).listener(onError = { _, _ -> if (tries >= 3) { failed = true; onGiveUp?.invoke() } else tries++ }).build()
    Box(modifier.background(Color(0xFF1B1B21))) { AsyncImage(req, desc, Modifier.fillMaxSize(), contentScale = scale, alpha = alpha) }
}

/** Descarga por adelantado las primeras imágenes para que las filas salgan al instante. */
fun prefetch(ctx: coil3.PlatformContext, urls: List<String?>, w: Int, h: Int) {
    val loader = coil3.SingletonImageLoader.get(ctx)
    urls.filter { !it.isNullOrBlank() }.distinct().forEach { loader.enqueue(ImageRequest.Builder(ctx).data(sizedUrl(it, w)).size(CoilSize(w, h)).build()) }
}
