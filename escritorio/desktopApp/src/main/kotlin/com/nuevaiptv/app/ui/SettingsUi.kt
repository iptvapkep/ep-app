package com.nuevaiptv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuevaiptv.app.*
import com.nuevaiptv.app.data.*

private fun <T> next(list: List<T>, cur: T): T = list[(list.indexOf(cur) + 1).mod(list.size)]

@Composable
private fun SRow(title: String, value: String = "", onClick: () -> Unit) {
    Focusable(onClick, Modifier.fillMaxWidth(), RoundedCornerShape(10.dp), Pal.surface, 1.01f) { _ ->
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f).padding(end = 8.dp), fontSize = 15.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis); Text(value, Modifier.widthIn(max = 140.dp), color = Pal.dim, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SHead(s: String) { Text(s, Modifier.padding(top = 18.dp, bottom = 4.dp), color = Pal.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp) }


private data class SecDef(val id: String, val es: String, val en: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val SECS = listOf(
    SecDef("profile", "Perfil y cuenta", "Profile & account", Icons.Rounded.Person),
    SecDef("look", "Apariencia", "Appearance", Icons.Rounded.Palette),
    SecDef("play", "Reproducción", "Playback", Icons.Rounded.PlayCircleFilled),
    SecDef("live", "Formato de canales", "Channel format", Icons.Rounded.LiveTv),
    SecDef("sports", "Deportes", "Sports", Icons.Rounded.SportsSoccer),
    SecDef("subs", "Subtítulos", "Subtitles", Icons.Rounded.ClosedCaption),
    SecDef("content", "Contenido y fuentes", "Content & sources", Icons.Rounded.Storage),
    SecDef("parental", "Control parental", "Parental control", Icons.Rounded.Lock),
    SecDef("about", "Acerca de", "About", Icons.Rounded.Info),
)

@Composable
private fun MenuItem(sc: SecDef, selected: Boolean, onFocus: () -> Unit, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Focusable(onClick, Modifier.fillMaxWidth().height(66.dp), shape, Color.Transparent, 1.02f, onFocus = onFocus, idleBorder = false) { _ ->
        Box(Modifier.fillMaxSize().background(if (selected) Brush.horizontalGradient(listOf(Color(0xFF14090B), Color(0xFF8E1016))) else Pal.metal(Pal.surface))
            .then(if (selected) Modifier.border(1.5.dp, Pal.accent, shape) else Modifier.border(1.dp, Pal.rim, shape)))
        Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Icon(sc.icon, null, Modifier.size(28.dp), tint = if (selected) Color.White else Pal.text.copy(alpha = 0.85f))
            Text(t(sc.es, sc.en), fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SRadio(title: String, selected: Boolean, onClick: () -> Unit) {
    Focusable(onClick, Modifier.fillMaxWidth(), RoundedCornerShape(14.dp), Pal.surface, 1.01f) { _ ->
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Box(Modifier.size(22.dp).border(2.dp, if (selected) Pal.accent else Pal.dim, CircleShape), contentAlignment = Alignment.Center) {
                if (selected) Box(Modifier.size(11.dp).background(Pal.accent, CircleShape))
            }
            Spacer(Modifier.width(14.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SDesc(s: String) { Text(s, Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Pal.dim, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val s = vm.settings
    var dlg by remember { mutableStateOf("") }
    val pickTitle = t("Elegir archivo", "Choose file")
    val pick = object { fun launch(@Suppress("UNUSED_PARAMETER") types: Array<String>) {
        Thread {
            val fd = java.awt.FileDialog(null as java.awt.Frame?, pickTitle, java.awt.FileDialog.LOAD); fd.isVisible = true
            val f = fd.file?.let { java.io.File(fd.directory, it) }
            if (f != null) javax.swing.SwingUtilities.invokeLater { vm.push(Route.Player(PlayReq("movie", f.name, null, f.toURI().toString(), 0, null))) }
        }.start()
    } }
    var err by remember { mutableStateOf<String?>(null) }
    var tmp by remember { mutableStateOf("") }
    val yes = t("Sí", "Yes"); val no = "No"; val wrong = t("PIN incorrecto", "Wrong PIN")
    fun onoff(b: Boolean) = if (b) yes else no
    val ph = LocalPhone.current
    var sel by remember { mutableStateOf("live") }

    val secItems: androidx.compose.foundation.lazy.LazyListScope.(String) -> Unit = { id ->
        when (id) {
            "profile" -> {
                item { SRow(t("Cambiar de perfil", "Switch profile"), vm.profile?.name ?: "") { vm.stage = Stage.PROFILES; vm.stack.clear() } }
                item { SRow(t("Limpiar historial y continuar viendo", "Clear history & continue watching"), "") { vm.clearHistory() } }
                item { SRow(t("Controla tu TV", "Control your TV"), if (vm.isTv) (if (vm.hostRunning) t("Activo", "On") else t("Apagado", "Off")) else (vm.tv?.name ?: "")) { vm.push(Route.Remote) } }
                if (vm.isTv) item { SRow(t("Control desde el teléfono", "Phone control"), if (s.remoteMode == 0) t("Apagado", "Off") else t("Activo", "On")) { vm.updateSettings { it.copy(remoteMode = if (it.remoteMode == 0) 1 else 0) } } }
                item { SRow(t("Cerrar sesión", "Sign out"), vm.account?.user ?: "") { vm.logout() } }
            }
            "look" -> {
                item { SRow(t("Tema", "Theme"), if (s.theme == "classic") t("Clásico", "Classic") else "Premium") { vm.updateSettings { it.copy(theme = if (it.theme == "classic") "premium" else "classic") } } }
                item { SRow(t("Tamaño de letra", "Text size"), "${(s.fontScale * 100).toInt()}%") { vm.updateSettings { it.copy(fontScale = next(listOf(0.85f, 1f, 1.15f, 1.3f), it.fontScale)) } } }
                item { SRow(t("Ajuste de pantalla (margen para TV)", "Screen fit (TV margin)"), "${s.safeMargin} dp") { vm.updateSettings { it.copy(safeMargin = next(listOf(0, 12, 24, 36, 48), it.safeMargin)) } } }
                item { SRow(t("Idioma de la app", "App language"), if (s.lang == "en") "English" else "Español") { vm.updateSettings { it.copy(lang = if (it.lang == "en") "es" else "en") } } }
            }
            "play" -> {
                item { SRow(t("Formato de imagen", "Picture format"), when (s.resize) { "fill" -> t("Llenar", "Fill"); "zoom" -> "Zoom"; else -> t("Ajustar", "Fit") }) { vm.updateSettings { it.copy(resize = next(listOf("fit", "fill", "zoom"), it.resize)) } } }
                item { SRow(t("Idioma de audio preferido", "Preferred audio language"), s.audioLang.ifBlank { t("Automático", "Auto") }) { vm.updateSettings { it.copy(audioLang = next(listOf("", "es", "en", "pt", "fr", "ja"), it.audioLang)) } } }
                item { SRow(t("Estabilidad de reproducción", "Playback stability"), if (s.bufferMode == "max") t("Máxima (más buffer)", "Maximum (more buffer)") else t("Normal (arranque rápido)", "Normal (fast start)")) { vm.updateSettings { it.copy(bufferMode = if (it.bufferMode == "max") "normal" else "max") } } }
                item { SRow(t("Reanudar donde me quedé", "Resume where I left off"), onoff(s.autoResume)) { vm.updateSettings { it.copy(autoResume = !it.autoResume) } } }
                item { SRow(t("Pasar al siguiente episodio", "Auto-play next episode"), onoff(s.autoNext)) { vm.updateSettings { it.copy(autoNext = !it.autoNext) } } }
            }
            "live" -> {
                item { SDesc(t("Formato de reproducción de todos los canales en vivo (TV en vivo, Deportes y Adultos).", "Playback format for all live channels (Live TV, Sports and Adults).")) }
                item { SRadio(t("mpegts (ts) — recomendado", "mpegts (ts) — recommended"), s.liveFormat == "ts") { vm.updateSettings { it.copy(liveFormat = "ts") } } }
                item { SRadio("hls (m3u8)", s.liveFormat == "m3u8") { vm.updateSettings { it.copy(liveFormat = "m3u8") } } }
                item { Text(t("Vista de los canales", "Channel view"), Modifier.fillMaxWidth().padding(top = 14.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                item { SDesc(t("Lista o mosaico en TV en vivo, Deportes y canales de Adultos.", "List or mosaic in Live TV, Sports and Adults channels.")) }
                item { SRadio(t("Lista", "List"), s.liveView == "list") { vm.updateSettings { it.copy(liveView = "list") } } }
                item { SRadio(t("Mosaico", "Mosaic"), s.liveView == "grid") { vm.updateSettings { it.copy(liveView = "grid") } } }
            }
            "sports" -> {
                item { SDesc(t("Elige tu deporte favorito: la pantalla Deportes abrirá directamente con sus partidos, marcadores y canales.", "Pick your favorite sport: the Sports screen will open with its matches, scores and channels.")) }
                item { SRadio(t("Todos los deportes", "All sports"), s.sportPref.isBlank()) { vm.updateSettings { it.copy(sportPref = "") } } }
                Sports.list.forEach { sp -> item { SRadio(t(sp.es, sp.en), s.sportPref == sp.key) { vm.updateSettings { it.copy(sportPref = sp.key) } } } }
            }
            "subs" -> {
                item { SRow(t("Mostrar subtítulos", "Show subtitles"), onoff(s.subsOn)) { vm.updateSettings { it.copy(subsOn = !it.subsOn) } } }
                item { SRow(t("Idioma preferido", "Preferred language"), s.subLang.ifBlank { t("Automático", "Auto") }) { vm.updateSettings { it.copy(subLang = next(listOf("", "es", "en", "pt", "fr"), it.subLang)) } } }
                item { SRow(t("Tamaño", "Size"), "${(s.subSize * 100).toInt()}%") { vm.updateSettings { it.copy(subSize = next(listOf(0.8f, 1f, 1.3f, 1.6f), it.subSize)) } } }
                item { SRow(t("Color", "Color"), when (s.subColor) { "yellow" -> t("Amarillo", "Yellow"); "cyan" -> t("Cian", "Cyan"); else -> t("Blanco", "White") }) { vm.updateSettings { it.copy(subColor = next(listOf("white", "yellow", "cyan"), it.subColor)) } } }
                item { SRow(t("Fondo", "Background"), when (s.subBg) { "none" -> t("Sin fondo", "None"); "box" -> t("Caja negra", "Black box"); else -> t("Sombra", "Shadow") }) { vm.updateSettings { it.copy(subBg = next(listOf("none", "shadow", "box"), it.subBg)) } } }
                item {
                    val c = when (s.subColor) { "yellow" -> Color(0xFFFFEB3B); "cyan" -> Color(0xFF4DD0E1); else -> Color.White }
                    Box(Modifier.fillMaxWidth().height(70.dp).background(Color(0xFF30343C), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Text(t("Así se verán los subtítulos", "This is how subtitles look"), color = c, fontSize = (16 * s.subSize).sp, modifier = Modifier.then(if (s.subBg == "box") Modifier.background(Color.Black).padding(4.dp) else Modifier))
                    }
                }
            }
            "content" -> {
                item { SRow(t("Llave de TMDB (para plataformas y países)", "TMDB key (for platforms & countries)"), if (s.tmdbKey.isBlank()) t("Sin configurar", "Not set") else "••••" + s.tmdbKey.takeLast(4)) { dlg = "tmdb" } }
                item { SRow(t("País para plataformas", "Platform country"), s.tmdbRegion) { vm.updateSettings { it.copy(tmdbRegion = next(listOf("MX", "US", "ES", "AR", "CO", "CL", "PE"), it.tmdbRegion)) }; vm.enrichWithTmdb() } }
                item { SRow(t("Actualizar catálogo ahora", "Refresh catalog now"), "") { vm.pop(); vm.loadCatalog(force = true, silent = true) } }
                item { SRow(t("Lista M3U (dirección)", "M3U list (URL)"), if (s.m3uUrl.isBlank()) t("Sin configurar", "Not set") else "✓") { dlg = "m3u" } }
                if (s.m3uUrl.isNotBlank()) item { SRow(t("Abrir lista M3U", "Open M3U list"), "") { vm.loadM3u(); vm.push(Route.M3u) } }
                item { SRow(t("Reproducir archivo del dispositivo", "Play a file from this device"), "") { pick.launch(arrayOf("video/*", "audio/*", "*/*")) } }
            }
            "parental" -> {
                item {
                    val shown = s.adultEnabled && s.adultPin.isNotBlank()
                    SRow(t("Contenido restringido (+18)", "Restricted content (18+)"), if (shown) t("Visible", "Visible") else t("Oculto", "Hidden")) {
                        err = null
                        dlg = when {
                            s.adultPin.isBlank() -> "adult_setup"
                            s.adultEnabled -> "adult_lock"
                            else -> "adult_unlock"
                        }
                    }
                }
                item {
                    Text(
                        if (s.adultEnabled && s.adultPin.isNotBlank()) t("Visible en el menú (requiere PIN al entrar). Al ocultarlo se conserva tu PIN y no aparece en menús ni búsquedas.", "Visible in menus (PIN asked on entry). Hiding keeps your PIN and removes it from menus and search.")
                        else t("Oculto por completo en menús, búsquedas e historial. Solo se puede mostrar ingresando el PIN.", "Completely hidden from menus, search and history. Can only be shown by entering the PIN."),
                        color = Pal.dim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                if (s.adultPin.isNotBlank()) item { SRow(t("Cambiar PIN parental", "Change parental PIN"), "") { err = null; dlg = "adult_chg0" } }
            }
            else -> {
                item { SRow(t("Acerca de", "About"), "EP 0.6.8") {} }
            }
        }
    }

    if (ph) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentPadding = PaddingValues(top = 24.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Text("⚙ " + t("Ajustes", "Settings"), fontSize = 26.sp, fontWeight = FontWeight.Black) }
            SECS.forEach { sc -> item { SHead(t(sc.es, sc.en).uppercase()) }; secItems(sc.id) }
        }
    } else {
        Column(Modifier.fillMaxSize().padding(top = 28.dp, bottom = 24.dp)) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 40.dp), contentAlignment = Alignment.Center) {
                Focusable({ vm.pop() }, Modifier.align(Alignment.CenterStart).size(60.dp), CircleShape, Color(0x3315151A), 1.06f) { _ ->
                    Icon(Icons.Rounded.ArrowBackIosNew, t("Atrás", "Back"), Modifier.align(Alignment.Center).size(24.dp), tint = Color.White)
                }
                Text(t("Configuración", "Settings"), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.weight(1f).padding(horizontal = 40.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                LazyColumn(Modifier.weight(0.38f).fillMaxHeight(), contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(SECS.size) { i -> val sc = SECS[i]; MenuItem(sc, sel == sc.id, { sel = sc.id }, { sel = sc.id }) }
                }
                LazyColumn(Modifier.weight(0.62f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item(key = "title-$sel") { SECS.firstOrNull { it.id == sel }?.let { Text(t(it.es, it.en), Modifier.fillMaxWidth().padding(bottom = 6.dp), fontSize = 32.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
                    secItems(sel)
                }
            }
        }
    }
    when (dlg) {
        "m3u" -> TextDialog(t("Dirección de tu lista M3U (vacío para quitarla)", "Your M3U list URL (empty to remove)"), s.m3uUrl, { k -> vm.updateSettings { it.copy(m3uUrl = k.trim()) }; dlg = "" }, { dlg = "" })
        "tmdb" -> TextDialog(t("Pega tu llave gratuita de TMDB", "Paste your free TMDB key"), s.tmdbKey, { k -> vm.updateSettings { it.copy(tmdbKey = k) }; vm.enrichWithTmdb(); dlg = "" }, { dlg = "" })
        "adult_setup" -> PinDialog(t("Crea un PIN parental (4 a 6 números)", "Create parental PIN (4-6 digits)"), { p -> vm.updateSettings { it.copy(adultEnabled = true, adultPin = p) }; dlg = "" }, { dlg = "" })
        "adult_unlock" -> PinDialog(t("Escribe tu PIN para mostrar contenido restringido", "Enter PIN to show restricted content"), { p -> if (p == s.adultPin) { vm.updateSettings { it.copy(adultEnabled = true) }; dlg = "" } else err = wrong }, { dlg = "" }, err)
        "adult_lock" -> PinDialog(t("Escribe tu PIN para ocultar contenido restringido", "Enter PIN to hide restricted content"), { p -> if (p == s.adultPin) { vm.updateSettings { it.copy(adultEnabled = false) }; dlg = "" } else err = wrong }, { dlg = "" }, err)
        "adult_chg0" -> PinDialog(t("PIN actual", "Current PIN"), { p -> if (p == s.adultPin) { err = null; dlg = "adult_chg1" } else err = wrong }, { dlg = "" }, err)
        "adult_chg1" -> PinDialog(t("PIN nuevo", "New PIN"), { p -> vm.updateSettings { it.copy(adultPin = p) }; dlg = "" }, { dlg = "" })
    }
}
