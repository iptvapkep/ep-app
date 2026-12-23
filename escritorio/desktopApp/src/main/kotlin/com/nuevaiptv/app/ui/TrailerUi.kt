package com.nuevaiptv.app.ui

import androidx.compose.runtime.*
import com.nuevaiptv.app.*

/** Id de YouTube a partir de una clave suelta o de un enlace; null si no es de YouTube. */
internal fun ytIdOf(s: String): String? {
    if (!s.startsWith("http")) return s.takeIf { Regex("[A-Za-z0-9_-]{6,20}").matches(it) }
    return Regex("(?:v=|youtu\\.be/|embed/)([A-Za-z0-9_-]{6,20})").find(s)?.groupValues?.get(1)
}

/** En escritorio el tráiler se abre en el navegador (YouTube) y se regresa a la pantalla anterior. */
@Composable
fun TrailerScreen(vm: AppViewModel, key: String) {
    LaunchedEffect(key) { openUrl("https://www.youtube.com/watch?v=$key"); vm.pop() }
}
