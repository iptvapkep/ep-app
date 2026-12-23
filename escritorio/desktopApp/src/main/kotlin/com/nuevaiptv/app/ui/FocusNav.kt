package com.nuevaiptv.app.ui

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Respaldo para el D-pad (Fire Stick). Compose a veces mueve el foco "a la nada" en listas largas
 * (p. ej. al bajar de la barra superior a las filas). Cada Focusable se registra aquí; si tras mover el
 * foco no queda nada enfocado, se elige el vecino más cercano en esa dirección y se le da el foco.
 */
object FocusNav {
    class Entry(val fr: FocusRequester) { @Volatile var rect: Rect = Rect.Zero; @Volatile var has = false }
    val entries: MutableSet<Entry> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<Entry, Boolean>())
    @Volatile var focused = 0
    @Volatile var anyFocus = false
    @Volatile var last: Rect? = null
    @Volatile var lastFr: FocusRequester? = null

    /** dir: 0 arriba, 1 abajo, 2 izquierda, 3 derecha */
    fun pick(dir: Int): Entry? {
        val s = last ?: return null
        val sc = s.center
        var best: Entry? = null; var bs = Float.MAX_VALUE
        for (e in entries) {
            val r = e.rect
            if (r.width <= 1f || r.height <= 1f) continue
            val c = r.center
            val major: Float; val minor: Float
            when (dir) {
                0 -> { major = sc.y - c.y; minor = abs(c.x - sc.x) }
                1 -> { major = c.y - sc.y; minor = abs(c.x - sc.x) }
                2 -> { major = sc.x - c.x; minor = abs(c.y - sc.y) }
                else -> { major = c.x - sc.x; minor = abs(c.y - sc.y) }
            }
            if (major <= 4f) continue
            val score = 13f * major * major + minor * minor
            if (score < bs) { bs = score; best = e }
        }
        return best
    }
}


/** Marca en FocusNav dónde está el foco (para elementos que no usan Focusable, como las pestañas de la barra superior). */
@androidx.compose.runtime.Composable
fun androidx.compose.ui.Modifier.trackFocus(): androidx.compose.ui.Modifier {
    val rect = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Rect.Zero) }
    val fr = androidx.compose.runtime.remember { FocusRequester() }
    return this.onGloballyPositioned { rect.value = it.boundsInWindow() }
        .onFocusChanged { if (it.isFocused) { FocusNav.last = rect.value; FocusNav.lastFr = fr } }
        .focusRequester(fr)
}

/** false = esta parte de la pantalla está tapada por otra (Ajustes, ficha…): el respaldo del D-pad no debe mandar el foco ahí. */
val LocalFocusOk = androidx.compose.runtime.compositionLocalOf { true }
