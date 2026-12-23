package com.nuevaiptv.app.data

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

fun JSONObject.s(k: String): String? {
    if (!has(k) || isNull(k)) return null
    val v = opt(k)?.toString() ?: return null
    return if (v.isBlank() || v == "null") null else v
}

private fun JSONObject.firstOf(vararg keys: String): String? {
    for (k in keys) s(k)?.let { return it }
    return null
}

private fun JSONObject.firstImage(k: String): String? {
    val v = opt(k) ?: return null
    return when (v) {
        is JSONArray -> if (v.length() > 0) v.optString(0).takeIf { it.isNotBlank() } else null
        is String -> v.takeIf { it.isNotBlank() && it != "null" }
        else -> null
    }
}

class XtreamApi(private val cacheDir: java.io.File) {
    /** true = usar la copia guardada aunque sea vieja (arranque rápido); luego se actualiza en segundo plano. */
    @Volatile var cacheFirst = false
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Mismo User-Agent que usa n.apk (OkHttp por defecto): algunos paneles filtran por él.
    private val UA = "okhttp/4.9.3"

    private fun fetch(url: String): String {
        val req = Request.Builder().url(url).header("User-Agent", UA).build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            return r.body?.string() ?: error("Respuesta vacía")
        }
    }

    fun normalize(raw: String): String {
        var s = raw.trim()
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
        s = s.substringBefore("/player_api.php").substringBefore("/get.php")
        return s.trimEnd('/')
    }

    suspend fun login(server: String, user: String, pass: String): Account = withContext(Dispatchers.IO) {
        val base = Account(normalize(server), user.trim(), pass.trim())
        val o = JSONObject(fetch(base.api()))
        val ui = o.optJSONObject("user_info") ?: error("El servidor no respondió como se esperaba")
        val auth = ui.s("auth")
        if (auth != "1") error("Usuario o contraseña incorrectos")
        val st = ui.s("status")
        if (st != null && !st.equals("Active", true)) error("La cuenta no está activa (estado: $st)")
        val exp = ui.s("exp_date")?.toLongOrNull()
        if (exp != null && exp in 1 until System.currentTimeMillis() / 1000) error("La cuenta está vencida")
        val fm = ui.optJSONArray("allowed_output_formats")
        val formats = buildList { if (fm != null) for (i in 0 until fm.length()) add(fm.optString(i)) }
        base.copy(
            formats = formats,
            status = ui.s("status") ?: "",
            expiry = ui.s("exp_date")?.toLongOrNull() ?: 0,
            maxConn = ui.s("max_connections") ?: "",
        )
    }

    // ---- lectura en streaming con caché en disco (rápida y ligera para el Firestick) ----
    private fun cacheFile(url: String) = File(cacheDir, "api_" + url.hashCode().toUInt().toString(16) + ".json")

    private suspend fun <T> stream(url: String, ttlMs: Long, force: Boolean, read: (JsonReader) -> T): T = withContext(Dispatchers.IO) {
        cacheDir.mkdirs()
        val f = cacheFile(url)
        // Una caché guardada comprimida por error (cabecera gzip 1f 8b) no sirve: se vuelve a descargar.
        val bad = f.exists() && runCatching { FileInputStream(f).use { it.read() == 0x1f && it.read() == 0x8b } }.getOrDefault(false)
        if (bad) f.delete()
        val fresh = !force && f.exists() && (cacheFirst || System.currentTimeMillis() - f.lastModified() < ttlMs)
        if (!fresh) {
            try {
                val tmp = File(cacheDir, f.name + ".tmp")
                // Sin Accept-Encoding manual: así OkHttp pide gzip y descomprime solo (con la cabecera manual guardaba bytes comprimidos).
                val req = Request.Builder().url(url).header("User-Agent", UA).build()
                client.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code}")
                    r.body!!.byteStream().use { i -> FileOutputStream(tmp).use { o -> i.copyTo(o, 64 * 1024) } }
                }
                if (tmp.length() > 0) tmp.renameTo(f) else tmp.delete()
            } catch (e: Exception) {
                if (!f.exists()) throw e   // sin internet: usa la copia anterior si existe
            }
        }
        JsonReader(BufferedReader(InputStreamReader(FileInputStream(f), Charsets.UTF_8), 64 * 1024)).use(read)
    }

    private fun readObj(r: JsonReader, keys: Set<String>): Map<String, String> {
        val m = HashMap<String, String>(16)
        r.beginObject()
        while (r.hasNext()) {
            val n = r.nextName()
            if (n !in keys) { r.skipValue(); continue }
            when (r.peek()) {
                JsonToken.STRING, JsonToken.NUMBER -> m[n] = r.nextString()
                JsonToken.BOOLEAN -> m[n] = r.nextBoolean().toString()
                JsonToken.NULL -> r.nextNull()
                JsonToken.BEGIN_ARRAY -> {
                    r.beginArray(); var first: String? = null
                    while (r.hasNext()) { if (r.peek() == JsonToken.STRING && first == null) first = r.nextString() else r.skipValue() }
                    r.endArray(); if (first != null) m[n] = first
                }
                else -> r.skipValue()
            }
        }
        r.endObject()
        return m
    }

    private fun <T : Any> readList(r: JsonReader, keys: Set<String>, build: (Map<String, String>, Int) -> T?): List<T> {
        val out = ArrayList<T>()
        if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); return out }
        r.beginArray(); var i = 0
        while (r.hasNext()) {
            if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue }
            build(readObj(r, keys), i++)?.let { out.add(it) }
        }
        r.endArray()
        return out
    }

    private fun Map<String, String>.v(k: String): String? = this[k]?.takeIf { it.isNotBlank() && it != "null" }
    private fun Map<String, String>.first(vararg ks: String): String? { for (k in ks) v(k)?.let { return it }; return null }

    private val HOUR = 3_600_000L
    private val catKeys = setOf("category_id", "category_name")
    private suspend fun cats(url: String, force: Boolean) = stream(url, HOUR, force) { r ->
        readList(r, catKeys) { m, _ -> Category(m.v("category_id") ?: return@readList null, m.v("category_name") ?: "") }
    }

    suspend fun liveCategories(a: Account, force: Boolean = false) = cats(a.api("get_live_categories"), force)
    suspend fun vodCategories(a: Account, force: Boolean = false) = cats(a.api("get_vod_categories"), force)
    suspend fun seriesCategories(a: Account, force: Boolean = false) = cats(a.api("get_series_categories"), force)

    private val liveKeys = setOf("stream_id", "name", "stream_icon", "category_id", "epg_channel_id", "num", "tv_archive")
    /** Canales: caché de 5 min para que los eventos nuevos (deportes, PPV) aparezcan pronto. */
    suspend fun liveStreams(a: Account, force: Boolean = false): List<Live> = stream(a.api("get_live_streams"), 5 * 60_000L, force) { r ->
        readList(r, liveKeys) { m, i ->
            Live(m.v("stream_id") ?: return@readList null, m.v("name") ?: "", m.v("stream_icon"), m.v("category_id") ?: "",
                m.v("epg_channel_id"), m.v("num")?.toIntOrNull() ?: i, m.v("tv_archive") == "1")
        }
    }

    private val vodKeys = setOf("stream_id", "name", "stream_icon", "category_id", "container_extension", "rating", "rating_5based", "added", "tmdb", "tmdb_id", "year")
    suspend fun vodStreams(a: Account, force: Boolean = false): List<Media> = stream(a.api("get_vod_streams"), HOUR, force) { r ->
        readList(r, vodKeys) { m, _ ->
            Media(Kind.MOVIE, m.v("stream_id") ?: return@readList null, m.v("name") ?: "", m.v("stream_icon"), m.v("category_id") ?: "",
                ext = m.v("container_extension") ?: "mp4", rating = m.first("rating_5based", "rating")?.toDoubleOrNull() ?: 0.0,
                added = m.v("added")?.toLongOrNull() ?: 0, tmdb = m.first("tmdb", "tmdb_id")?.takeIf { it != "0" }, year = m.v("year"))
        }
    }

    private val serKeys = setOf("series_id", "name", "cover", "category_id", "rating", "rating_5based", "last_modified", "tmdb", "tmdb_id",
        "year", "releaseDate", "release_date", "plot", "backdrop_path", "genre")
    suspend fun seriesList(a: Account, force: Boolean = false): List<Media> = stream(a.api("get_series"), HOUR, force) { r ->
        readList(r, serKeys) { m, _ ->
            Media(Kind.SERIES, m.v("series_id") ?: return@readList null, m.v("name") ?: "", m.v("cover"), m.v("category_id") ?: "",
                rating = m.first("rating_5based", "rating")?.toDoubleOrNull() ?: 0.0, added = m.v("last_modified")?.toLongOrNull() ?: 0,
                tmdb = m.first("tmdb", "tmdb_id")?.takeIf { it != "0" }, year = m.first("year", "releaseDate", "release_date")?.take(4),
                plot = m.v("plot"), backdrop = m.v("backdrop_path"), genre = m.v("genre"))
        }
    }

    suspend fun vodInfo(a: Account, id: String): MovieInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val o = JSONObject(fetch(a.api("get_vod_info", "&vod_id=$id")))
            val i = o.optJSONObject("info") ?: return@runCatching null
            MovieInfo(
                plot = i.firstOf("plot", "description"), genre = i.s("genre"),
                year = i.firstOf("releasedate", "release_date")?.take(4),
                backdrop = i.firstImage("backdrop_path"),
                durationMin = (i.s("duration_secs")?.toLongOrNull()?.div(60))?.toInt() ?: 0,
                cast = i.firstOf("cast", "actors"), director = i.s("director"),
                rating = i.firstOf("rating", "rating_5based")?.toDoubleOrNull() ?: 0.0,
                trailer = i.firstOf("youtube_trailer", "trailer"),
                cover = i.firstImage("cover_big") ?: i.firstImage("movie_image"),
            )
        }.getOrNull()
    }

    suspend fun seriesInfo(a: Account, m: Media): SeriesDetail = withContext(Dispatchers.IO) {
        val o = JSONObject(fetch(a.api("get_series_info", "&series_id=${m.id}")))
        val info = o.optJSONObject("info")
        val eps = o.optJSONObject("episodes")
        val seasons = sortedMapOf<Int, List<Episode>>()
        if (eps != null) {
            val keys = eps.keys()
            while (keys.hasNext()) {
                val sk = keys.next()
                val arr = eps.optJSONArray(sk) ?: continue
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val e = arr.optJSONObject(i) ?: continue
                        val inf = e.optJSONObject("info")
                        add(Episode(
                            id = e.s("id") ?: continue,
                            season = e.s("season")?.toIntOrNull() ?: sk.toIntOrNull() ?: 1,
                            num = e.s("episode_num")?.toIntOrNull() ?: (i + 1),
                            title = e.s("title") ?: "",
                            ext = e.s("container_extension") ?: "mp4",
                            plot = inf?.s("plot"), image = inf?.s("movie_image"),
                            durationSecs = inf?.s("duration_secs")?.toLongOrNull() ?: 0,
                        ))
                    }
                }.sortedBy { it.num }
                seasons[sk.toIntOrNull() ?: 1] = list
            }
        }
        val enriched = m.copy(
            poster = m.poster?.takeIf { it.isNotBlank() } ?: info?.firstImage("cover"),
            plot = info?.s("plot") ?: m.plot,
            backdrop = info?.firstImage("backdrop_path") ?: m.backdrop,
            genre = info?.s("genre") ?: m.genre,
            year = info?.firstOf("releaseDate", "release_date")?.take(4) ?: m.year,
        )
        SeriesDetail(enriched, seasons, trailer = info?.firstOf("youtube_trailer", "trailer"))
    }

    private fun b64(s: String?): String = try {
        if (s.isNullOrBlank()) "" else String(java.util.Base64.getMimeDecoder().decode(s), Charsets.UTF_8)
    } catch (_: Exception) { s ?: "" }

    /** Lista M3U/M3U8 externa: #EXTINF con logo y grupo, seguido de la URL del canal. */
    suspend fun m3u(url: String): List<Live> = withContext(Dispatchers.IO) {
        val text = fetch(url)
        val out = ArrayList<Live>()
        var name = ""; var logo: String? = null; var group = ""
        val attr = Regex("([\\w-]+)=\"([^\"]*)\"")
        for (raw in text.lineSequence()) {
            val l = raw.trim()
            if (l.startsWith("#EXTINF")) {
                val at = attr.findAll(l).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                logo = at["tvg-logo"]?.ifBlank { null }; group = at["group-title"] ?: ""
                name = l.substringAfterLast(',', "").trim().ifBlank { at["tvg-name"] ?: "Canal" }
            } else if (l.isNotEmpty() && !l.startsWith("#")) {
                out.add(Live("m3u" + out.size, name.ifBlank { "Canal ${out.size + 1}" }, logo, group, null, out.size, false, l, group))
                name = ""; logo = null
            }
        }
        out
    }

    /** Guía completa del canal (incluye programas pasados) para catch-up. */
    suspend fun fullEpg(a: Account, streamId: String): List<EpgItem> = withContext(Dispatchers.IO) {
        runCatching {
            val o = JSONObject(fetch(a.api("get_simple_data_table", "&stream_id=$streamId")))
            val arr = o.optJSONArray("epg_listings") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i) ?: continue
                    val st = e.s("start_timestamp")?.toLongOrNull() ?: continue
                    val en = e.s("stop_timestamp")?.toLongOrNull() ?: continue
                    add(EpgItem(b64(e.s("title")), b64(e.s("description")), st, en, e.s("start") ?: ""))
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun shortEpg(a: Account, streamId: String, limit: Int = 4): List<EpgItem> = withContext(Dispatchers.IO) {
        runCatching {
            val o = JSONObject(fetch(a.api("get_short_epg", "&stream_id=$streamId&limit=$limit")))
            val arr = o.optJSONArray("epg_listings") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i) ?: continue
                    val st = e.s("start_timestamp")?.toLongOrNull() ?: continue
                    val en = e.s("stop_timestamp")?.toLongOrNull() ?: continue
                    add(EpgItem(b64(e.s("title")), b64(e.s("description")), st, en))
                }
            }
        }.getOrDefault(emptyList())
    }
}
