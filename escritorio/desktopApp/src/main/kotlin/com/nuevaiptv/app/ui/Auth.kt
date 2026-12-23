package com.nuevaiptv.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nuevaiptv.app.AppViewModel
import com.nuevaiptv.app.Stage
import com.nuevaiptv.app.data.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, password: Boolean = false, numeric: Boolean = false,
          ime: ImeAction = ImeAction.Next, onGo: (() -> Unit)? = null) {
    OutlinedTextField(
        value, onChange, modifier = modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.NumberPassword else if (password) KeyboardType.Password else KeyboardType.Uri, imeAction = ime),
        keyboardActions = KeyboardActions(onDone = { onGo?.invoke() }, onGo = { onGo?.invoke() }),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pal.accent, unfocusedBorderColor = Pal.line,
            focusedLabelColor = Pal.accent, cursorColor = Pal.accent, focusedContainerColor = Color(0xFF1B1B21), unfocusedContainerColor = Color(0xFF1B1B21)),
    )
}

@Composable
fun LoginScreen(vm: AppViewModel) {
    // La dirección del servicio puede venir integrada en la app (configuración de compilación): entonces solo se piden usuario y contraseña.
    val fixed = com.nuevaiptv.app.BuildConfig.SERVER_URL.isNotBlank()
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val phone = LocalPhone.current
    val cfg = LocalConfiguration.current
    val landscapePhone = phone && cfg.screenWidthDp > cfg.screenHeightDp
    val go = { vm.login(if (fixed) com.nuevaiptv.app.BuildConfig.SERVER_URL else server, user, pass) }
    val userFr = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { userFr.requestFocus() }
    }

    val header: @Composable ColumnScope.() -> Unit = {
        Logo(if (phone) 44 else 64)
        Spacer(Modifier.height(6.dp))
        Text(t("Todo tu entretenimiento\nen un solo lugar", "All your entertainment\nin one place"), color = Pal.text, fontSize = if (phone) 20.sp else 30.sp, fontWeight = FontWeight.Black,
            lineHeight = if (phone) 25.sp else 36.sp, textAlign = if (landscapePhone || (!phone && !LocalNarrow.current)) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.Center)
        Text(t("TV en vivo, deportes, películas y series.", "Live TV, sports, movies and series."), color = Pal.dim, fontSize = if (phone) 13.sp else 15.sp)
    }
    val form: @Composable ColumnScope.() -> Unit = {
        Text(t("Iniciar sesión", "Sign in"), fontSize = if (phone) 20.sp else 24.sp, fontWeight = FontWeight.Black)
        if (fixed) Text(t("Escribe tu usuario y contraseña.", "Enter your username and password."), color = Pal.dim, fontSize = 13.sp)
        if (!fixed) Field(server, { server = it }, t("Dirección del servidor (ej. http://servidor:puerto)", "Server address (e.g. http://server:port)"))
        Field(user, { user = it }, t("Usuario", "Username"), Modifier.focusRequester(userFr))
        Field(pass, { pass = it }, t("Contraseña", "Password"), password = true, ime = ImeAction.Done, onGo = { if (!vm.loading) go() })
        if (!fixed && (server.trim().startsWith("http://") || (server.isNotBlank() && !server.contains("://"))))
            Text(t("Tu servicio usa conexión HTTP. Es lo normal en IPTV y la app funciona igual.", "Your service uses HTTP. This is normal for IPTV and works fine."), color = Pal.dim, fontSize = 12.sp)
        vm.error?.let { Text(it, color = Color(0xFFF87171), fontSize = 13.sp) }
        if (vm.loading) { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), color = Pal.accent); Spacer(Modifier.width(10.dp)); Text(vm.loadMsg, color = Pal.dim) } }
        else Btn(t("Entrar", "Sign in"), true, { go() }, Modifier.fillMaxWidth().padding(top = 6.dp), wide = true)
        Text(t("Tus datos se guardan solo en este dispositivo.", "Your details are stored only on this device."), color = Pal.dim, fontSize = 12.sp)
    }
    val cardMod = Modifier.background(Color(0xFF131318), RoundedCornerShape(22.dp)).border(1.dp, Pal.line, RoundedCornerShape(22.dp)).padding(if (phone) 20.dp else 34.dp)

    // fillMaxSize + scroll: si no cabe (teléfono, teclado abierto) se puede desplazar y el botón nunca queda fuera de alcance
    Box(Modifier.fillMaxSize()
        .background(Pal.bg)
        .background(Brush.radialGradient(listOf(Color(0x55E5202B), Color.Transparent), center = androidx.compose.ui.geometry.Offset(0f, 0f), radius = 1400f))
        .verticalScroll(rememberScrollState()).padding(horizontal = if (phone) 20.dp else 64.dp, vertical = if (phone) 16.dp else 40.dp),
        contentAlignment = Alignment.Center) {
        if (landscapePhone || (!phone && !LocalNarrow.current)) {
            Row(Modifier.widthIn(max = 960.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (phone) 24.dp else 56.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = header)
                Column(cardMod.widthIn(max = 440.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp), content = form)
            }
        } else {
            Column(Modifier.widthIn(max = 440.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), content = header)
                Column(cardMod.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp), content = form)
            }
        }
    }
}

@Composable
fun PinDialog(title: String, onDone: (String) -> Unit, onCancel: () -> Unit, error: String? = null) {
    var pin by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { fr.requestFocus() }
    }
    // al fallar el PIN se limpian los puntos para volver a intentar
    LaunchedEffect(error) { if (error != null) pin = "" }
    fun add(d: String) { if (pin.length < 6) pin += d }
    Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier.background(Pal.surface, RoundedCornerShape(20.dp)).border(1.dp, Pal.line, RoundedCornerShape(20.dp)).padding(horizontal = 28.dp, vertical = 22.dp)
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val c = e.utf16CodePoint.toChar()
                    when {
                        c.isDigit() -> { add(c.toString()); true }
                        e.key == androidx.compose.ui.input.key.Key.Backspace -> { pin = pin.dropLast(1); true }
                        else -> false
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            // puntos del PIN (mínimo 4)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                repeat(maxOf(4, pin.length)) { i ->
                    Box(Modifier.size(16.dp).clip(CircleShape).then(if (i < pin.length) Modifier.background(Color.White) else Modifier.border(2.dp, Color(0x88FFFFFF), CircleShape)))
                }
            }
            Text(error ?: " ", color = Color(0xFFF87171), fontSize = 13.sp)
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("✕", "0", "⌫"))
            rows.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    r.forEach { k ->
                        Focusable({ when (k) { "✕" -> pin = ""; "⌫" -> pin = pin.dropLast(1); else -> add(k) } },
                            (if (k == "1") Modifier.focusRequester(fr) else Modifier).size(width = 78.dp, height = 56.dp), RoundedCornerShape(14.dp), Color(0x22FFFFFF), 1.06f, idleBorder = false) { _ ->
                            Text(k, Modifier.align(Alignment.Center), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(t("Aceptar", "OK"), true, { if (pin.length >= 4) onDone(pin) })
                Btn(t("Cancelar", "Cancel"), false, onCancel)
            }
        }
    }
}

@Composable
fun TextDialog(title: String, initial: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var v by remember { mutableStateOf(initial) }
    Dialog(onDismissRequest = onCancel) {
        Column(Modifier.background(Pal.surface, RoundedCornerShape(16.dp)).border(1.dp, Pal.line, RoundedCornerShape(16.dp)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Field(v, { v = it }, "")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(t("Guardar", "Save"), true, { if (v.isNotBlank()) onDone(v.trim()) })
                Btn(t("Cancelar", "Cancel"), false, onCancel)
            }
        }
    }
}

private val avatarColors = listOf(0xFFE5202B, 0xFF2563EB, 0xFF059669, 0xFFD97706, 0xFF7C3AED, 0xFFDB2777, 0xFF0891B2, 0xFF4F46E5)

private fun savePickedAvatar(file: java.io.File, profileId: String): String? = runCatching {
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ProfilesScreen(vm: AppViewModel) {
    var manage by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Profile?>(null) }
    // PIN pendiente: perfil que se quiere abrir/editar, el PIN que hay que escribir y si es para editar
    var askPin by remember { mutableStateOf<Triple<Profile, String, Boolean>?>(null) }
    var askErr by remember { mutableStateOf<String?>(null) }
    val phone = LocalPhone.current
    val firstFr = remember { FocusRequester() }
    LaunchedEffect(vm.profiles.isNotEmpty(), manage) {
        if (vm.profiles.isNotEmpty()) {
            // reintenta hasta que el primer perfil ya exista en pantalla (si no, el foco se quedaba en "Salir" o sin nada)
            repeat(25) {
                withFrameNanos { }
                runCatching { firstFr.requestFocus() }; withFrameNanos { }; if (FocusNav.focused > 0) return@LaunchedEffect
                kotlinx.coroutines.delay(60)
            }
        }
    }
    val covers = remember(vm.movies, vm.series) {
        (vm.movies.asSequence().filter { !it.backdrop.isNullOrBlank() }.take(40).sortedByDescending { it.rating }.take(6).mapNotNull { it.backdrop } +
            vm.series.asSequence().filter { !it.backdrop.isNullOrBlank() }.take(40).sortedByDescending { it.rating }.take(6).mapNotNull { it.backdrop }).toList().shuffled()
    }
    var bgIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(covers) { while (covers.size > 1) { kotlinx.coroutines.delay(8000); bgIdx = (bgIdx + 1) % covers.size } }
    Box(Modifier.fillMaxSize().background(Pal.bg)) {
        if (covers.isNotEmpty()) {
            androidx.compose.animation.Crossfade(covers[bgIdx % covers.size], animationSpec = androidx.compose.animation.core.tween(1600), label = "pbg") { u -> Thumb(u, 1280, 720, Modifier.fillMaxSize(), alpha = 0.30f) }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xBB0A0A0C), Color(0x880A0A0C), Color(0xEE0A0A0C)))))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (phone) 16.dp else 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Pill("← " + t("Salir", "Sign out"), false, { vm.logout() })
                Spacer(Modifier.weight(1f))
                Logo(if (phone) 22 else 26)
            }
            Spacer(Modifier.weight(1f))
            Text(if (manage) t("Administrar perfiles", "Manage profiles") else t("¿Quién está viendo?", "Who's watching?"), fontSize = if (phone) 22.sp else 32.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(if (phone) 16.dp else 30.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(26.dp), contentPadding = PaddingValues(horizontal = 24.dp)) {
                items(vm.profiles, key = { it.id }) { p ->
                    val cardMod = if (vm.profiles.firstOrNull()?.id == p.id) Modifier.width(if (phone) 108.dp else 148.dp).focusRequester(firstFr) else Modifier.width(if (phone) 108.dp else 148.dp)
                    Focusable({
                        // el modo niños se protege con el PIN parental; cualquier perfil puede tener además su propio PIN
                        val need = if (manage && p.kids && vm.settings.adultPin.isNotBlank()) vm.settings.adultPin else p.pin
                        if (need != null) { askErr = null; askPin = Triple(p, need, manage) }
                        else if (manage) edit = p else vm.selectProfile(p)
                    }, cardMod, RoundedCornerShape(16.dp), Color.Transparent, 1.06f, idleBorder = false) { f ->
                        Column(Modifier.padding(10.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.clip(CircleShape).then(if (f) Modifier.border(3.dp, Pal.accent, CircleShape) else Modifier.border(1.5.dp, Color(0x44FFFFFF), CircleShape))) {
                                Avatar(p.name, p.color, if (phone) 82 else 110, p.avatar)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(p.name, maxLines = 1, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            if (p.kids || p.pin != null) Text((if (p.pin != null) "🔒 " else "") + (if (p.kids) t("Niños", "Kids") else "PIN"), color = Pal.dim, fontSize = 12.sp)
                        }
                    }
                }
                if (vm.profiles.size < 8) item {
                    Focusable({ edit = Profile("p" + System.currentTimeMillis(), "", avatarColors[vm.profiles.size % avatarColors.size], avatar = pngAvatars.keys.toList()[vm.profiles.size % pngAvatars.size]) },
                        Modifier.width(if (phone) 108.dp else 148.dp), RoundedCornerShape(16.dp), Color.Transparent, 1.06f, idleBorder = false) { _ ->
                        Column(Modifier.padding(10.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(if (phone) 82.dp else 110.dp).background(Color(0x6615151A), CircleShape).border(1.5.dp, Color(0x55FFFFFF), CircleShape), contentAlignment = Alignment.Center) { Text("+", fontSize = 40.sp, color = Pal.text) }
                            Spacer(Modifier.height(8.dp)); Text(t("Agregar perfil", "Add profile"), color = Pal.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Btn(if (manage) t("Listo", "Done") else t("Editar perfiles", "Edit profiles"), false, { manage = !manage }, pill = true)
            }
        }
    }
    edit?.let { p ->
        val scope = rememberCoroutineScope()
        var name by remember(p.id) { mutableStateOf(p.name) }
        var kids by remember(p.id) { mutableStateOf(p.kids) }
        var pin by remember(p.id) { mutableStateOf(p.pin) }
        var pinDlg by remember(p.id) { mutableStateOf("") }   // "own" = PIN del perfil, "parental" = crear PIN parental
        var color by remember(p.id) { mutableStateOf(p.color) }
        var emoji by remember(p.id) { mutableStateOf(p.avatar) }
        var aLang by remember(p.id) { mutableStateOf(p.audioLang) }
        var sLang by remember(p.id) { mutableStateOf(p.subLang) }
        var sOn by remember(p.id) { mutableStateOf(p.subsOn) }
        var sSize by remember(p.id) { mutableStateOf(p.subSize) }
        val exists = vm.profiles.any { it.id == p.id }
        val pickTitle = t("Elegir foto", "Choose photo")
        val imgPick = object { fun launch(@Suppress("UNUSED_PARAMETER") types: Array<String>) {
            Thread {
                val fd = java.awt.FileDialog(null as java.awt.Frame?, pickTitle, java.awt.FileDialog.LOAD); fd.isVisible = true
                val file = fd.file?.let { java.io.File(fd.directory, it) }
                if (file != null) scope.launch { val saved = withContext(Dispatchers.IO) { savePickedAvatar(file, p.id) }; if (saved != null) emoji = saved }
            }.start()
        } }
        Dialog(onDismissRequest = { edit = null }) {
            Column(Modifier.verticalScroll(rememberScrollState()).background(Pal.surface, RoundedCornerShape(16.dp)).border(1.dp, Pal.line, RoundedCornerShape(16.dp)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (exists) t("Editar perfil", "Edit profile") else t("Nuevo perfil", "New profile"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { Avatar(name.ifBlank { "?" }, color, 92, emoji) }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("📷 " + t("Elegir foto", "Choose photo"), false, { runCatching { imgPick.launch(arrayOf("image/*")) } })
                    if (emoji.startsWith("file:")) {
                        Spacer(Modifier.width(8.dp))
                        Pill(t("Quitar foto", "Remove photo"), false, { emoji = "" })
                    }
                }
                Text(t("Iconos", "Icons"), color = Pal.dim, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pngAvatars.keys.forEach { id ->
                        Focusable({ emoji = id }, Modifier.size(60.dp), RoundedCornerShape(14.dp), if (emoji == id) Color(0xFF3A3A44) else Pal.bg, 1.08f) { _ ->
                            Box(Modifier.fillMaxSize().padding(3.dp), contentAlignment = Alignment.Center) { Avatar(name.ifBlank { "?" }, color, 54, id) }
                        }
                    }
                }
                Text(t("Avatares estilo streaming", "Streaming avatars"), color = Pal.dim, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    netflixAvatars.forEach { id ->
                        Focusable({ emoji = id }, Modifier.size(52.dp), RoundedCornerShape(12.dp), if (emoji == id) Color(0xFF3A3A44) else Pal.bg, 1.08f) { _ ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Avatar(name.ifBlank { "?" }, color, 46, id) }
                        }
                    }
                }
                Text(t("Inicial o ícono", "Initial or icon"), color = Pal.dim, fontSize = 13.sp)
                val heroes = listOf("", "🦸", "🦸‍♀️", "🦹", "🥷", "🧙", "🤖", "👽", "🦊", "🐼", "🦁", "🐉", "👑", "⚡")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    heroes.forEach { e -> Focusable({ emoji = e }, Modifier.size(44.dp), RoundedCornerShape(12.dp), if (emoji == e) Color(0xFF3A3A44) else Pal.bg, 1.08f) { _ -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(if (e.isEmpty()) "Aa" else e, fontSize = 20.sp) } } }
                }
                Field(name, { name = it }, t("Nombre", "Name"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { avatarColors.forEach { c -> Focusable({ color = c }, Modifier.size(38.dp), RoundedCornerShape(50), Color(c.toInt())) { _ -> if (color == c) Text("✓", Modifier.align(Alignment.Center)) } } }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(t("Perfil de niños", "Kids profile"), kids, {
                        // el modo niños se bloquea con el PIN parental: si aún no existe, se crea ahora
                        if (!kids && vm.settings.adultPin.isBlank()) pinDlg = "parental" else kids = !kids
                    })
                    Pill(if (pin != null) "🔒 " + t("PIN del perfil: activo", "Profile PIN: on") else t("Poner PIN al perfil", "Set profile PIN"), pin != null, { pinDlg = "own" })
                    if (pin != null) Pill(t("Quitar PIN", "Remove PIN"), false, { pin = null })
                }
                Text(if (kids) t("Perfil de niños: solo ve categorías infantiles y familiares, sin Deportes ni Adultos. Ajustes y editar este perfil piden el PIN parental.",
                    "Kids profile: only kids and family categories, no Sports or Adults. Settings and editing this profile ask for the parental PIN.")
                    else t("El PIN del perfil se pide cada vez que alguien lo abre.", "The profile PIN is asked every time someone opens it."), color = Pal.dim, fontSize = 12.sp)
                val langs = listOf("", "es", "en", "pt", "fr")
                val lnMap = mapOf("es" to t("Español", "Spanish"), "en" to t("Inglés", "English"), "pt" to t("Portugués", "Portuguese"), "fr" to t("Francés", "French"))
                val lnAuto = t("Automático", "Auto")
                val langName = { l: String -> lnMap[l] ?: lnAuto }
                Text(t("Reproducción de este perfil", "Playback for this profile"), color = Pal.dim, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(t("Audio: ", "Audio: ") + langName(aLang), false, { aLang = langs[(langs.indexOf(aLang) + 1) % langs.size] })
                    Pill(t("Subtítulos: ", "Subtitles: ") + if (sOn) langName(sLang) else t("No", "Off"), sOn, {
                        if (!sOn) { sOn = true } else { val n = (langs.indexOf(sLang) + 1); if (n >= langs.size) { sOn = false; sLang = "" } else sLang = langs[n] } })
                    Pill(t("Tamaño: ", "Size: ") + "${(sSize * 100).toInt()}%", false, { val o = listOf(0.8f, 1f, 1.3f, 1.6f); sSize = o[(o.indexOf(sSize).coerceAtLeast(0) + 1) % o.size] })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn(t("Guardar", "Save"), true, {
                        if (name.isNotBlank()) { vm.saveProfile(Profile(p.id, name.trim(), color, pin, kids, emoji, aLang, sLang, sOn, sSize)); edit = null }
                    })
                    if (exists && vm.profiles.size > 1) Btn(t("Borrar", "Delete"), false, { vm.deleteProfile(p); edit = null })
                    Btn(t("Cancelar", "Cancel"), false, { edit = null })
                }
            }
        }
        if (pinDlg == "own") PinDialog(t("PIN del perfil (4 a 6 números)", "Profile PIN (4-6 digits)"), { v -> pin = v; pinDlg = "" }, { pinDlg = "" })
        if (pinDlg == "parental") PinDialog(t("Crea el PIN parental (4 a 6 números)", "Create the parental PIN (4-6 digits)"), { v ->
            vm.updateSettings { it.copy(adultPin = v) }; kids = true; pinDlg = ""
        }, { pinDlg = "" })
    }
    val wrongPin = t("PIN incorrecto", "Wrong PIN")
    askPin?.let { (p, need, manageMode) ->
        PinDialog(if (p.kids && manageMode) t("PIN parental para editar", "Parental PIN to edit") else t("PIN de ${p.name}", "PIN for ${p.name}"), { v ->
            if (v == need) { askPin = null; askErr = null; if (manageMode) edit = p else vm.selectProfile(p) } else askErr = wrongPin
        }, { askPin = null; askErr = null }, askErr)
    }
}
