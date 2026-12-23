package com.nuevaiptv.app

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuevaiptv.app.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Puente para que las tarjetas busquen su carátula cuando el servidor no la trae o el enlace está roto. */
object PosterResolver { @Volatile var fn: (suspend (Media) -> String?)? = null }

enum class Stage { LOGIN, PROFILES, MAIN }
enum class Section { HOME, LIVE, SPORTS, MOVIES, SERIES, COLLECTIONS, GAMES, ADULT }

data class PlayReq(
    val type: String, // live | movie | episode
    val title: String,
    val subtitle: String?,
    val url: String,
    val startMs: Long,
    val media: Media?,
    val live: Live? = null,
    val episodes: List<Episode> = emptyList(),
    val epIndex: Int = 0,
    val channels: List<Live> = emptyList(),
    val chIndex: Int = 0,
)

sealed interface Route {
    data class Detail(val media: Media) : Route
    data class Player(val req: PlayReq) : Route
    data object Settings : Route
    data class Search(val tab: Int = 0, val q: String = "") : Route
    data class Grid(val title: String, val items: List<Media>) : Route
    data class Explore(val kind: Kind, val pre: Group? = null) : Route
    data object Library : Route
    data object Guide : Route
    data object M3u : Route
    data class Multi(val chs: List<Live>, val pool: List<Live> = emptyList()) : Route
    data class Collection(val col: Coll) : Route
    data class Game(val id: String) : Route
    /** Controla tu TV: en la TV muestra el código; en el teléfono conecta y maneja la TV. */
    data object Remote : Route
    data class Trailer(val key: String) : Route
}

class AppViewModel : ViewModel() {
    val store = Store(Prefs(java.io.File(AppPaths.dataDir, "nova.json")))
    val api = XtreamApi(java.io.File(AppPaths.cacheDir, "catalog"))
    private val tmdb = Tmdb(api.client, AppPaths.cacheDir)

    var stage by mutableStateOf(Stage.LOGIN)
    var section by mutableStateOf(Section.HOME)
    val stack = mutableStateListOf<Route>()
    var account by mutableStateOf<Account?>(null)
    var loading by mutableStateOf(false)
    var loadMsg by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
    var ready by mutableStateOf(false)
    var inPip by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var toast by mutableStateOf<String?>(null)
    var menuOpen by mutableStateOf(false)
    var lastSync by mutableLongStateOf(store.lastSync)

    var settings by mutableStateOf(store.loadSettings())
    var profiles by mutableStateOf(store.loadProfiles())
    var profile by mutableStateOf<Profile?>(null)

    // catálogo (sin contenido adulto)
    var liveCats by mutableStateOf<List<Category>>(emptyList())
    var live by mutableStateOf<List<Live>>(emptyList())
    var vodCats by mutableStateOf<List<Category>>(emptyList())
    var movies by mutableStateOf<List<Media>>(emptyList())
    var seriesCats by mutableStateOf<List<Category>>(emptyList())
    var series by mutableStateOf<List<Media>>(emptyList())
    var movieGroups by mutableStateOf<List<Group>>(emptyList())
    var seriesGroups by mutableStateOf<List<Group>>(emptyList())
    /** Sagas, universos y temas armados con el catálogo del perfil activo. */
    var collections by mutableStateOf<List<Coll>>(emptyList())
    private var collJob: Job? = null
    private var nameIdx: Map<String, String> = emptyMap()
    // catálogo completo (sin adultos); lo que ve cada perfil sale de aquí
    private var baseLiveCats: List<Category> = emptyList(); private var baseLive: List<Live> = emptyList()
    private var baseVodCats: List<Category> = emptyList(); private var baseMovies: List<Media> = emptyList()
    private var baseSeriesCats: List<Category> = emptyList(); private var baseSeries: List<Media> = emptyList()
    private var allLiveCatNames: Map<String, String> = emptyMap()
    var sportsLive by mutableStateOf<List<Pair<Live, String>>>(emptyList())
    // adultos: separado, solo se usa si está activado con PIN
    var adultLive by mutableStateOf<List<Live>>(emptyList())
    var adultMovies by mutableStateOf<List<Media>>(emptyList())
    var adultSeries by mutableStateOf<List<Media>>(emptyList())

    // datos por perfil
    var progress by mutableStateOf<Map<String, Progress>>(emptyMap())
    var favorites by mutableStateOf<Set<String>>(emptySet())
    var watched by mutableStateOf<Set<String>>(emptySet())
    var recentLive by mutableStateOf<List<String>>(emptyList())
    /** Cuántas veces abriste cada canal (para la pestaña "Más vistos"). */
    var liveCounts by mutableStateOf<Map<String, Int>>(emptyMap())
    var recentSearches by mutableStateOf<List<String>>(emptyList())

    /** Perfil de niños: solo categorías infantiles/familiares, sin Deportes ni Adultos. */
    val kids: Boolean get() = profile?.kids == true
    /** Hasta cuándo queda abierto Ajustes en un perfil de niños tras escribir el PIN parental. */
    private var settingsUnlockUntil = 0L
    /** Ruta que espera el PIN parental (la pantalla pide el PIN y luego la abre). */
    var pinGate by mutableStateOf<Route?>(null)
    val adultVisible: Boolean get() = settings.adultEnabled && settings.adultPin.isNotBlank() && profile?.kids != true
    val isEn: Boolean get() = settings.lang == "en"

    init {
        PosterResolver.fn = { m -> resolvePoster(m) }
        LivePref.ext = settings.liveFormat
        account = store.loadAccount()
        if (account != null) {
            // actualización cada 4 h: si pasaron más de 4 h desde la última, se vuelve a pedir todo al servicio
            loadCatalog(cacheFirst = true)
            stage = Stage.PROFILES
        }
    }

    /** Aplica el perfil activo al catálogo: en modo niños se dejan solo las categorías infantiles. */
    fun applyProfileFilter() {
        val k = kids
        fun <T> keep(cats: List<Category>, items: List<T>, catOf: (T) -> String): Pair<List<Category>, List<T>> {
            if (!k) return cats to items
            val ok = cats.filter { Taxonomy.isKidsCategory(it.name) }
            val ids = ok.map { it.id }.toSet()
            return ok to items.filter { catOf(it) in ids }
        }
        val (lc, ls) = keep(baseLiveCats, baseLive) { it.catId }
        val (vc, vs) = keep(baseVodCats, baseMovies) { it.catId }
        val (sc, ss) = keep(baseSeriesCats, baseSeries) { it.catId }
        liveCats = lc; live = ls; vodCats = vc; movies = vs; seriesCats = sc; series = ss
        sportsLive = if (k) emptyList() else ls.mapNotNull { ch -> Sports.classify(ch.name, allLiveCatNames[ch.catId] ?: "")?.let { ch to it } }
        movieGroups = Taxonomy.build(vodCats, movies)
        seriesGroups = Taxonomy.build(seriesCats, series)
        if (section == Section.SPORTS && k) section = Section.HOME
        rebuildCollections()
    }

    /** Arma las colecciones en segundo plano (puede tardar un poco con catálogos de decenas de miles de títulos). */
    private fun rebuildCollections() {
        collJob?.cancel()
        val mv = movies; val sr = series
        collJob = viewModelScope.launch(Dispatchers.Default) {
            val r = runCatching { CollectionBuilder.build(mv, sr) { normName(it) } }.getOrDefault(emptyList())
            withContext(Dispatchers.Main) { collections = r }
        }
    }

    fun updateSettings(f: (Settings) -> Settings) {
        settings = f(settings); store.saveSettings(settings); LivePref.ext = settings.liveFormat
        if (section == Section.ADULT && !adultVisible) section = Section.HOME
        syncRemoteHost()
        // idioma de audio/subtítulos quedan guardados en el perfil activo
        profile?.let { p ->
            if (p.audioLang != settings.audioLang || p.subLang != settings.subLang || p.subsOn != settings.subsOn || p.subSize != settings.subSize) {
                val np = p.copy(audioLang = settings.audioLang, subLang = settings.subLang, subsOn = settings.subsOn, subSize = settings.subSize)
                profile = np; saveProfile(np)
            }
        }
    }

    // ---------- acceso ----------
    fun login(server: String, user: String, pass: String) {
        if (server.isBlank() || user.isBlank() || pass.isBlank()) { error = "Completa los tres campos"; return }
        loading = true; error = null; loadMsg = "Conectando…"
        viewModelScope.launch {
            try {
                // SERVER_URL puede traer varias direcciones separadas por coma: se prueba una por una (respaldo)
                var a: Account? = null; var last: Exception? = null
                for (sv in server.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
                    try { a = api.login(sv, user, pass); break } catch (e: Exception) { last = e }
                }
                if (a == null) throw last ?: Exception("sin dirección")
                store.saveAccount(a); account = a
                syncRemoteHost()
                loadCatalog(cacheFirst = true); stage = Stage.PROFILES
            } catch (e: Exception) {
                error = "No se pudo entrar: ${e.message ?: "revisa los datos y tu internet"}"
                loading = false
            }
        }
    }

    fun logout() {
        store.saveAccount(null); account = null; ready = false; profile = null
        movies = emptyList(); series = emptyList(); live = emptyList()
        stack.clear(); section = Section.HOME; stage = Stage.LOGIN
        syncRemoteHost()
    }

    fun loadCatalog(force: Boolean = false, silent: Boolean = false, quiet: Boolean = false, cacheFirst: Boolean = false) {
        val a = account ?: return
        if (silent && refreshing) return
        val before = Triple(live.size, movies.size, series.size)
        if (silent) refreshing = true else { loading = true; error = null; ready = false; loadMsg = "Cargando tu catálogo…" }
        viewModelScope.launch {
            try {
                loadMsg = "Cargando tu contenido…"
                api.cacheFirst = cacheFirst
                val r = coroutineScope {
                    val c1 = async { api.liveCategories(a, force) }; val s1 = async { api.liveStreams(a, force) }
                    val c2 = async { api.vodCategories(a, force) }; val s2 = async { api.vodStreams(a, force) }
                    val c3 = async { api.seriesCategories(a, force) }; val s3 = async { api.seriesList(a, force) }
                    listOf(c1.await(), s1.await(), c2.await(), s2.await(), c3.await(), s3.await())
                }
                @Suppress("UNCHECKED_CAST") val lc = r[0] as List<Category>
                @Suppress("UNCHECKED_CAST") val ls = r[1] as List<Live>
                @Suppress("UNCHECKED_CAST") val vc = r[2] as List<Category>
                @Suppress("UNCHECKED_CAST") val vs = r[3] as List<Media>
                @Suppress("UNCHECKED_CAST") val sc = r[4] as List<Category>
                @Suppress("UNCHECKED_CAST") val ss = r[5] as List<Media>
                withContext(Dispatchers.Default) {
                    val adLive = lc.filter { Taxonomy.isAdult(it.name) }.map { it.id }.toSet()
                    val adVod = vc.filter { Taxonomy.isAdult(it.name) }.map { it.id }.toSet()
                    val adSer = sc.filter { Taxonomy.isAdult(it.name) }.map { it.id }.toSet()
                    baseLiveCats = lc.filter { it.id !in adLive }; baseLive = ls.filter { it.catId !in adLive }
                    adultLive = ls.filter { it.catId in adLive }
                    baseVodCats = vc.filter { it.id !in adVod }; baseMovies = vs.filter { it.catId !in adVod }
                    adultMovies = vs.filter { it.catId in adVod }
                    baseSeriesCats = sc.filter { it.id !in adSer }; baseSeries = ss.filter { it.catId !in adSer }
                    adultSeries = ss.filter { it.catId in adSer }
                    allLiveCatNames = lc.associate { it.id to it.name }
                    nameIdx = HashMap<String, String>(ls.size + vs.size + ss.size).also { h ->
                        ls.forEach { h["L" + it.id] = Taxonomy.norm(it.name) }
                        vs.forEach { h[it.key] = Taxonomy.norm(it.name) }
                        ss.forEach { h[it.key] = Taxonomy.norm(it.name) }
                    }
                    applyProfileFilter()
                }
                ready = true; loading = false; refreshing = false
                api.cacheFirst = false
                if (cacheFirst) { enrichWithTmdb(); loadCatalog(force = true, silent = true, quiet = true); return@launch }
                if (force) { lastSync = System.currentTimeMillis(); store.lastSync = lastSync }
                if (silent && !quiet) {
                    fun d(n: Int) = if (n > 0) " (+$n)" else if (n < 0) " ($n)" else ""
                    toast = if (isEn) "Lists updated · TV ${live.size}${d(live.size - before.first)} · Movies ${movies.size}${d(movies.size - before.second)} · Series ${series.size}${d(series.size - before.third)}"
                    else "Listas actualizadas · TV ${live.size}${d(live.size - before.first)} · Películas ${movies.size}${d(movies.size - before.second)} · Series ${series.size}${d(series.size - before.third)}"
                }
                enrichWithTmdb()
            } catch (e: Exception) {
                api.cacheFirst = false
                if (silent) { refreshing = false; if (!quiet) toast = if (isEn) "Could not update. Check your connection." else "No se pudo actualizar. Revisa tu conexión." }
                else { error = "No se pudo cargar el catálogo: ${e.message}"; loading = false }
            }
        }
    }

    fun enrichWithTmdb() {
        val key = settings.tmdbKey
        if (key.isBlank() || !ready) return
        viewModelScope.launch {
            val region = settings.tmdbRegion
            val mg = tmdb.extraGroups(key, region, movies, true)
            if (mg.isNotEmpty()) movieGroups = mergeGroups(Taxonomy.build(vodCats, movies), mg)
            val sg = tmdb.extraGroups(key, region, series, false)
            if (sg.isNotEmpty()) seriesGroups = mergeGroups(Taxonomy.build(seriesCats, series), sg)
        }
    }

    // ---------- perfiles ----------
    fun selectProfile(p: Profile) {
        profile = p; store.currentProfileId = p.id
        settings = settings.copy(audioLang = p.audioLang, subLang = p.subLang, subsOn = p.subsOn, subSize = p.subSize); store.saveSettings(settings)
        progress = store.loadProgress(p.id)
        favorites = store.loadSet("fav", p.id)
        watched = store.loadSet("watched", p.id)
        recentLive = store.loadList("recentLive", p.id)
        liveCounts = store.loadCounts(p.id)
        recentSearches = store.loadList("searches", p.id)
        stack.clear(); section = Section.HOME; stage = Stage.MAIN
        settingsUnlockUntil = 0L; pinGate = null
        if (ready) { applyProfileFilter(); enrichWithTmdb() }
    }
    fun saveProfile(p: Profile) {
        profiles = if (profiles.any { it.id == p.id }) profiles.map { if (it.id == p.id) p else it } else profiles + p
        store.saveProfiles(profiles)
    }
    fun deleteProfile(p: Profile) {
        if (profiles.size <= 1) return
        profiles = profiles.filter { it.id != p.id }; store.saveProfiles(profiles)
    }

    // ---------- Controla tu TV ----------
    /** MainActivity indica si el aparato es una TV (decide si "Controla tu TV" arranca solo). */
    var isTv = false
    /** MainActivity pone aquí la función que manda una tecla a la pantalla (arriba, abajo, OK, atrás…). */
    var keyInjector: ((Int) -> Unit)? = null
    private val tokens = store.loadTokens()
    private var host: RemoteHost? = null
    var hostCode by mutableStateOf("")
    val hostRunning: Boolean get() = host?.running == true
    val tvName: String get() = settings.tvName.ifBlank { System.getProperty("os.name") ?: "PC" }
    // teléfono
    private val savedTv = store.loadTv()
    var tv by mutableStateOf(savedTv?.first)
    private var tvKey = savedTv?.second ?: ""
    var tvOnline by mutableStateOf(false)
    var tvScreen by mutableStateOf("")
    var tvTitle by mutableStateOf("")
    var discovering by mutableStateOf(false)
    var foundTvs by mutableStateOf<List<TvInfo>>(emptyList())
    var remoteMsg by mutableStateOf<String?>(null)

    /** Enciende o apaga la escucha de órdenes según el ajuste (en TV viene encendida). */
    fun syncRemoteHost() {
        val want = account != null && (settings.remoteMode == 1 || (settings.remoteMode == -1 && isTv))
        if (want && host?.running != true) {
            val h = RemoteHost({ tvName }, { account?.let { RemoteProto.fingerprint(it) } ?: "" }, { account?.let { RemoteProto.accountKey(it) } ?: "" },
                tokens, { store.saveTokens(tokens) }, { c, a -> handleRemote(c, a) }, { remoteState() })
            host = h; h.start()
        } else if (!want && host?.running == true) { host?.stop(); host = null; hostCode = "" }
    }
    fun newPairCode() { hostCode = RemoteProto.newCode(); host?.code = hostCode }
    fun clearPairCode() { hostCode = ""; host?.code = "" }
    /** Si un teléfono acaba de parearse con el código, devuelve true una sola vez. */
    fun consumePaired(): Boolean { val h = host ?: return false; return if (h.lastPaired != null) { h.lastPaired = null; true } else false }
    fun forgetPhones() { tokens.clear(); store.saveTokens(tokens) }
    val pairedPhones: Int get() = tokens.size

    private fun remoteState(): String {
        val top = stack.lastOrNull()
        val screen = when (top) { is Route.Player -> "player"; is Route.Detail -> "detail"; null -> section.name.lowercase(); else -> "other" }
        val title = when (top) { is Route.Player -> top.req.title; is Route.Detail -> top.media.name; else -> "" }
        return org.json.JSONObject().put("screen", screen).put("title", title).put("tv", tvName).toString()
    }

    private fun handleRemote(cmd: String, arg: String) {
        viewModelScope.launch(Dispatchers.Main) {
            fun key(c: Int) { keyInjector?.invoke(c) }
            val am = AudioStub
            when (cmd) {
                "key" -> when (arg) {
                    "up" -> key(AKey.KEYCODE_DPAD_UP); "down" -> key(AKey.KEYCODE_DPAD_DOWN)
                    "left" -> key(AKey.KEYCODE_DPAD_LEFT); "right" -> key(AKey.KEYCODE_DPAD_RIGHT)
                    "ok" -> key(AKey.KEYCODE_DPAD_CENTER); "back" -> key(AKey.KEYCODE_BACK)
                    "home" -> { stack.clear(); section = Section.HOME }
                    "playpause" -> key(AKey.KEYCODE_MEDIA_PLAY_PAUSE)
                    "ff" -> key(AKey.KEYCODE_MEDIA_FAST_FORWARD); "rw" -> key(AKey.KEYCODE_MEDIA_REWIND)
                    "next" -> key(AKey.KEYCODE_MEDIA_NEXT); "prev" -> key(AKey.KEYCODE_MEDIA_PREVIOUS)
                    "volup" -> am.adjustStreamVolume(AudioStub.STREAM_MUSIC, AudioStub.ADJUST_RAISE, AudioStub.FLAG_SHOW_UI)
                    "voldown" -> am.adjustStreamVolume(AudioStub.STREAM_MUSIC, AudioStub.ADJUST_LOWER, AudioStub.FLAG_SHOW_UI)
                    "mute" -> am.adjustStreamVolume(AudioStub.STREAM_MUSIC, AudioStub.ADJUST_TOGGLE_MUTE, AudioStub.FLAG_SHOW_UI)
                }
                "text" -> if (stage == Stage.MAIN && arg.isNotBlank()) { stack.clear(); push(Route.Search(0, arg)) }
                "open" -> if (stage == Stage.MAIN) (movies + series).firstOrNull { it.key == arg }?.let { stack.clear(); push(Route.Detail(it)) }
                "play" -> if (stage == Stage.MAIN) (movies + series).firstOrNull { it.key == arg }?.let { stack.clear(); if (it.kind == Kind.MOVIE) playMovie(it) else push(Route.Detail(it)) }
                "live" -> if (stage == Stage.MAIN) live.firstOrNull { it.id == arg }?.let { stack.clear(); playLive(it) }
            }
        }
    }

    private fun applyTvState(j: String?) {
        if (j == null) { tvOnline = false; return }
        tvOnline = true
        runCatching { val o = org.json.JSONObject(j); tvScreen = o.optString("screen"); tvTitle = o.optString("title") }
    }
    /** Busca TVs en la red; las de tu misma cuenta se pueden conectar con un toque. */
    fun refreshTvs() {
        if (discovering) return
        discovering = true
        viewModelScope.launch {
            val l = withContext(Dispatchers.IO) { RemoteClient.discover() }
            foundTvs = l; discovering = false
        }
    }
    val myFingerprint: String get() = account?.let { RemoteProto.fingerprint(it) } ?: ""
    fun connectTv(info: TvInfo) {
        val a = account ?: return
        remoteMsg = null
        viewModelScope.launch {
            val key = RemoteProto.accountKey(a)
            val r = withContext(Dispatchers.IO) { RemoteClient.send(api.client, info, key, "ping") }
            if (r != null) { tv = info; tvKey = key; store.saveTv(info, key); applyTvState(r); remoteMsg = null }
            else remoteMsg = if (isEn) "That TV uses another account. Type the code shown on the TV." else "Esa TV usa otra cuenta. Escribe el código que muestra la TV."
        }
    }
    fun connectWithCode(code: String) {
        val c = code.filter { it.isDigit() }
        if (c.length != 6) { remoteMsg = if (isEn) "The code has 6 digits." else "El código tiene 6 números."; return }
        remoteMsg = if (isEn) "Looking for your TV…" else "Buscando tu TV…"
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { RemoteClient.discover() }
            foundTvs = list
            if (list.isEmpty()) { remoteMsg = if (isEn) "No TV found on this Wi-Fi network. Open the app on the TV first." else "No encontré ninguna TV en esta red Wi-Fi. Abre primero la app en la TV."; return@launch }
            for (t in list) {
                val tk = withContext(Dispatchers.IO) { RemoteClient.pair(api.client, t, c) }
                if (tk != null) { tv = t; tvKey = tk; store.saveTv(t, tk); tvOnline = true; remoteMsg = null; return@launch }
            }
            remoteMsg = if (isEn) "Wrong code. Check the one on the TV." else "Código incorrecto. Revisa el que aparece en la TV."
        }
    }
    fun sendTv(cmd: String) {
        val t = tv ?: return
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { RemoteClient.send(api.client, t, tvKey, cmd) }
            applyTvState(r)
            remoteMsg = if (r != null) null else if (isEn) "No connection with the TV." else "Sin conexión con la TV. ¿Está encendida y en la misma red Wi-Fi?"
        }
    }
    fun disconnectTv() { tv = null; tvKey = ""; tvOnline = false; store.saveTv(null) }

    // ---------- navegación ----------
    fun push(r: Route) {
        // en un perfil de niños, Ajustes pide el PIN parental
        if (r is Route.Settings && kids && settings.adultPin.isNotBlank() && System.currentTimeMillis() > settingsUnlockUntil) { pinGate = r; return }
        stack.add(r)
    }
    fun unlockGate(pin: String): Boolean {
        if (pin != settings.adultPin) return false
        settingsUnlockUntil = System.currentTimeMillis() + 5 * 60_000L
        pinGate?.let { stack.add(it) }; pinGate = null
        return true
    }
    fun pop(): Boolean { if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); return true }; return false }

    // ---------- seguimiento ----------
    fun isFav(key: String) = key in favorites
    fun toggleFav(key: String) {
        val p = profile ?: return
        favorites = if (key in favorites) favorites - key else favorites + key
        store.saveSet("fav", p.id, favorites)
    }
    fun markLive(id: String) {
        val p = profile ?: return
        recentLive = (listOf(id) + recentLive.filter { it != id }).take(40)
        store.saveList("recentLive", p.id, recentLive)
        liveCounts = liveCounts + (id to ((liveCounts[id] ?: 0) + 1))
        store.saveCounts(p.id, liveCounts)
    }
    /** Guarda una búsqueda hecha (las 8 últimas, sin repetir) para ofrecerla otra vez. */
    fun rememberSearch(q: String) {
        val p = profile ?: return
        val s = q.trim(); if (s.length < 2) return
        recentSearches = (listOf(s) + recentSearches.filter { !it.equals(s, true) }).take(8)
        store.saveList("searches", p.id, recentSearches)
    }
    fun forgetSearches() { val p = profile ?: return; recentSearches = emptyList(); store.saveList("searches", p.id, emptyList()) }
    fun report(req: PlayReq, posMs: Long, durMs: Long, force: Boolean = false) {
        val p = profile ?: return
        val m = req.media ?: return
        if (durMs <= 0) return
        val ep = req.episodes.getOrNull(req.epIndex)
        val key = m.key
        val done = posMs >= durMs * 0.93
        if (done && ep != null) { watched = watched + ("E" + ep.id); store.saveSet("watched", p.id, watched) }
        if (done && req.type == "movie") {
            watched = watched + key; store.saveSet("watched", p.id, watched)
        }
        val next = if (done && ep != null) req.episodes.getOrNull(req.epIndex + 1) else null
        val entry = if (done && req.type == "movie") null
        else if (done && ep != null && next == null) null
        else if (done && next != null)
            Progress(key, m.kind, m.id, m.name, m.poster, next.ext, next.id, next.season, next.num, next.title, 0, 1, System.currentTimeMillis())
        else Progress(key, m.kind, m.id, m.name, m.poster, ep?.ext ?: m.ext, ep?.id, ep?.season ?: 0, ep?.num ?: 0, ep?.title,
            posMs, durMs, System.currentTimeMillis())
        // menos de 30 s de visto y sin avance previo: no se registra (evita llenar "Continuar viendo" con clics sueltos)
        if (entry != null && !done && entry.pos < 30_000 && progress[key] == null) return
        progress = if (entry == null) progress - key else progress + (key to entry)
        store.saveProgress(p.id, progress)
    }
    private fun isAdultKey(key: String): Boolean = adultMovies.any { it.key == key } || adultSeries.any { it.key == key }

    fun continueWatching(kind: Kind? = null): List<Progress> =
        progress.values.filter { (kind == null || it.kind == kind) && (adultVisible || !isAdultKey(it.key)) }.sortedByDescending { it.ts }
    /** Quita un título de "Continuar viendo" sin borrar el resto del historial. */
    fun removeProgress(key: String) { val p = profile ?: return; progress = progress - key; store.saveProgress(p.id, progress) }
    fun clearHistory() { profile?.let { store.clearHistory(it.id); progress = emptyMap(); watched = emptySet(); recentLive = emptyList(); liveCounts = emptyMap(); recentSearches = emptyList() } }

    // ---------- colecciones favoritas ----------
    fun isFavColl(c: Coll) = ("K" + c.key) in favorites
    fun toggleFavColl(c: Coll) = toggleFav("K" + c.key)

    fun favMedia(): List<Media> = if (favorites.isEmpty()) emptyList() else (movies + series).filter { it.key in favorites }

    fun normName(m: Media): String = nameIdx[m.key] ?: Taxonomy.norm(m.name)

    fun mediaOf(p: Progress): Media? =
        if (!adultVisible && isAdultKey(p.key)) null else
        (if (p.kind == Kind.MOVIE) movies else series).firstOrNull { it.id == p.mediaId }
            ?: (if (p.kind == Kind.MOVIE) adultMovies else adultSeries).takeIf { adultVisible }?.firstOrNull { it.id == p.mediaId }
            ?: Media(p.kind, p.mediaId, p.name, p.poster, "", p.ext)

    // ---------- reproducción ----------
    fun playMovie(m: Media, fromStart: Boolean = false) {
        val a = account ?: return
        val pr = progress[m.key]
        val start = if (fromStart || !settings.autoResume || pr == null || pr.fraction > 0.95f) 0 else pr.pos
        push(Route.Player(PlayReq("movie", m.name, null, a.movieUrl(m.id, m.ext), start, m)))
    }
    fun playEpisodes(d: SeriesDetail, eps: List<Episode>, idx: Int, fromStart: Boolean = false) {
        val a = account ?: return
        val e = eps[idx]
        val pr = progress[d.media.key]
        val start = if (fromStart || !settings.autoResume || pr?.epId != e.id) 0 else pr.pos
        push(Route.Player(PlayReq("episode", d.media.name, "T${e.season} · E${e.num}  ${e.title}",
            a.episodeUrl(e.id, e.ext), start, d.media, null, eps, idx)))
    }
    fun playLive(ch: Live, list: List<Live> = emptyList()) {
        val a = account ?: return
        if (adultLive.none { it.id == ch.id }) markLive(ch.id)
        val l = if (list.size >= 2) list else if (live.any { it.id == ch.id }) live else listOf(ch)
        push(Route.Player(PlayReq("live", ch.name, null, ch.url ?: a.liveUrl(ch.id), 0, null, ch, channels = l, chIndex = l.indexOfFirst { it.id == ch.id }.coerceAtLeast(0))))
    }
    fun replaceTop(r: Route) { if (stack.isNotEmpty()) stack[stack.lastIndex] = r }

    suspend fun detailSeries(m: Media) = api.seriesInfo(account!!, m)
    private val imgCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val imgGate = Semaphore(4)
    /** Busca la carátula real en la ficha del título (se guarda en memoria para no repetir). */
    suspend fun resolvePoster(m: Media): String? {
        imgCache[m.key]?.let { return it.ifBlank { null } }
        val a = account ?: return null
        // 1) ficha del título en el servicio (hasta 2 intentos: un fallo de red no se da por "sin imagen")
        var failed = false
        var url: String? = null
        for (attempt in 0..1) {
            val r = imgGate.withPermit {
                runCatching {
                    if (m.kind == Kind.MOVIE) api.vodInfo(a, m.id)?.let { it.cover ?: it.backdrop }
                    else api.seriesInfo(a, m).media.let { it.poster ?: it.backdrop }
                }
            }
            if (r.isSuccess) { url = r.getOrNull()?.takeIf { it.isNotBlank() }; failed = false; break }
            failed = true
            kotlinx.coroutines.delay(600)
        }
        // 2) otra versión del mismo título en el catálogo que sí tenga carátula
        if (url == null) url = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { posterFromTwin(m) }
        if (url == null && failed) return null // solo error de red: se reintentará la próxima vez
        imgCache[m.key] = url ?: ""
        return url
    }
    private var twinIdx: Map<String, String> = emptyMap()
    private var twinSize = -1
    private fun posterFromTwin(m: Media): String? {
        val n = movies.size + series.size
        if (n != twinSize) {
            val idx = HashMap<String, String>()
            for (x in movies) { val p = x.poster; if (!p.isNullOrBlank()) idx.putIfAbsent(com.nuevaiptv.app.ui.dupKey(x), p) }
            for (x in series) { val p = x.poster; if (!p.isNullOrBlank()) idx.putIfAbsent(com.nuevaiptv.app.ui.dupKey(x), p) }
            twinIdx = idx; twinSize = n
        }
        return twinIdx[com.nuevaiptv.app.ui.dupKey(m)]
    }
    suspend fun detailMovie(m: Media) = api.vodInfo(account!!, m.id)
    /** Datos extra de TMDB para la ficha (null si no hay clave o no se encontró el título). */
    suspend fun tmdbInfo(m: Media): TmdbInfo? = tmdb.details(api.client, AppPaths.cacheDir, settings.tmdbKey, settings.tmdbRegion, m)
    /** Títulos del catálogo que TMDB recomienda para éste, en el orden de TMDB. */
    fun recommendedFrom(m: Media, ids: List<String>): List<Media> {
        if (ids.isEmpty()) return emptyList()
        val pool = if (m.kind == Kind.MOVIE) movies else series
        val by = pool.filter { it.tmdb != null }.groupBy { it.tmdb!! }
        return ids.flatMap { by[it].orEmpty() }.filter { it.id != m.id }.distinctBy { it.key }
    }
    var m3uList by mutableStateOf<List<Live>>(emptyList())
    var m3uMsg by mutableStateOf<String?>(null)
    fun loadM3u() {
        val u = settings.m3uUrl.trim(); if (u.isBlank()) { m3uMsg = "Agrega primero la dirección de tu lista M3U en Ajustes."; return }
        m3uMsg = "Cargando lista…"
        viewModelScope.launch {
            try { m3uList = api.m3u(u); m3uMsg = if (m3uList.isEmpty()) "La lista no tiene canales." else null }
            catch (e: Exception) { m3uMsg = "No se pudo cargar la lista: ${e.message}" }
        }
    }
    suspend fun epg(ch: Live) = api.shortEpg(account!!, ch.id)
    suspend fun guideEpg(ch: Live) = api.shortEpg(account!!, ch.id, 12)
    var reminders by mutableStateOf(store.loadReminders())
    fun hasReminder(ch: Live, p: EpgItem) = reminders.any { it.chId == ch.id && it.start == p.start }
    fun toggleReminder(ch: Live, p: EpgItem) {
        val r = Reminder(ch.id, ch.name, p.title, p.start)
        if (hasReminder(ch, p)) { Reminders.cancel(r); reminders = reminders.filterNot { it.chId == ch.id && it.start == p.start }; toast = if (isEn) "Reminder removed" else "Recordatorio quitado" }
        else { Reminders.schedule(r); reminders = reminders + r; toast = if (isEn) "I will notify you 2 minutes before" else "Te aviso 2 minutos antes" }
        store.saveReminders(reminders)
    }
    suspend fun pastEpg(ch: Live): List<EpgItem> {
        val now = System.currentTimeMillis() / 1000
        return api.fullEpg(account!!, ch.id).filter { it.end < now && it.start > now - 3 * 86400 && it.startStr.length >= 16 }.sortedByDescending { it.start }
    }
    fun playCatchup(ch: Live, p: EpgItem) {
        val a = account ?: return
        val mins = ((p.end - p.start) / 60).toInt().coerceAtLeast(1) + 1
        push(Route.Player(PlayReq("catchup", ch.name, p.title, a.catchupUrl(ch.id, p.startStr, mins), 0, null)))
    }

    class SearchResult(val live: List<Live>, val sports: List<Live>, val movies: List<Media>, val series: List<Media>, val adult: List<Media>)

    /** Busca por sección: TV en vivo, Deportes, Películas, Series (y Adultos solo si está activado). Ignora acentos y mayúsculas. */
    fun search(q: String): SearchResult {
        val words = Taxonomy.norm(q).split(" ").filter { it.isNotBlank() }
        if (words.isEmpty() || words.joinToString("").length < 2) return SearchResult(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        fun hit(key: String): Boolean { val n = nameIdx[key] ?: return false; return words.all { n.contains(it) } }
        val adult = if (adultVisible) (adultMovies + adultSeries).filter { hit(it.key) }.take(100) else emptyList()
        return SearchResult(
            live.filter { hit("L" + it.id) }.take(150),
            sportsLive.filter { hit("L" + it.first.id) }.map { it.first }.take(150),
            movies.filter { hit(it.key) }.take(200),
            series.filter { hit(it.key) }.take(200),
            adult)
    }
}
