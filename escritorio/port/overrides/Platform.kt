package com.nuevaiptv.app.ui

import androidx.compose.runtime.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

/** Tamaño de ventana en dp (equivale a LocalConfiguration de Android). */
class Cfg(val screenWidthDp: Int, val screenHeightDp: Int)
object LocalConfiguration { val current: Cfg @Composable get() {
    val s = LocalWindowInfo.current.containerSize; val d = LocalDensity.current.density
    return Cfg((s.width / d).toInt(), (s.height / d).toInt())
} }

/** "Atrás" en escritorio = tecla Esc (o retroceso fuera de campos de texto). Gana el último registrado. */
object BackBus {
    private val handlers = mutableListOf<() -> Unit>()
    fun push(h: () -> Unit) { handlers.add(h) }
    fun remove(h: () -> Unit) { handlers.remove(h) }
    fun fire(): Boolean { val h = handlers.lastOrNull() ?: return false; h(); return true }
    fun onKey(e: KeyEvent): Boolean = e.type == KeyEventType.KeyUp && e.key == Key.Escape && fire()
}

@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    val cur by rememberUpdatedState(onBack)
    if (enabled) DisposableEffect(Unit) { val h = { cur() }; BackBus.push(h); onDispose { BackBus.remove(h) } }
}

fun openUrl(url: String) { runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) } }
