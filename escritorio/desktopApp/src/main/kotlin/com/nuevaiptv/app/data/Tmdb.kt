package com.nuevaiptv.app.data

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/** Usa TMDB solo para saber qué títulos del servicio pertenecen a una plataforma o país. */
class Tmdb(private val client: OkHttpClient, private val cacheDir: File) {
    private fun call(key: String, path: String, query: String): JSONObject? {
        val bearer = key.startsWith("eyJ")
        val url = "https://api.themoviedb.org/3/$path?$query" + if (bearer) "" else "&api_key=$key"
        val rb = Request.Builder().url(url)
        if (bearer) rb.header("Authorization", "Bearer $key")
        return runCatching {
            client.newCall(rb.build()).execute().use { r ->
                if (!r.isSuccessful) null else JSONObject(r.body?.string() ?: return@use null)
            }
        }.getOrNull()
    }

    private suspend fun discoverIds(key: String, isMovie: Boolean, filter: String, pages: Int): Set<String> = coroutineScope {
        val cacheFile = File(cacheDir, "tmdb_" + (if (isMovie) "m_" else "s_") + filter.hashCode() + ".txt")
        if (cacheFile.exists() && System.currentTimeMillis() - cacheFile.lastModified() < 7L * 86400_000) {
            return@coroutineScope cacheFile.readText().split(",").filter { it.isNotBlank() }.toSet()
        }
        val sem = Semaphore(6)
        val path = if (isMovie) "discover/movie" else "discover/tv"
        val jobs = (1..pages).map { p ->
            async(Dispatchers.IO) {
                sem.withPermit {
                    val o = call(key, path, "language=es-MX&sort_by=popularity.desc&page=$p&$filter") ?: return@withPermit emptyList<String>()
                    val arr = o.optJSONArray("results") ?: return@withPermit emptyList<String>()
                    List(arr.length()) { arr.getJSONObject(it).optInt("id").toString() }
                }
            }
        }
        val ids = jobs.awaitAll().flatten().toSet()
        if (ids.isNotEmpty()) runCatching { cacheFile.writeText(ids.joinToString(",")) }
        ids
    }

    /** Devuelve grupos extra (plataformas y países) sobre los títulos que el servicio sí tiene. */
    suspend fun extraGroups(key: String, region: String, items: List<Media>, isMovie: Boolean): List<Group> = coroutineScope {
        if (key.isBlank() || items.isEmpty()) return@coroutineScope emptyList()
        val byTmdb = items.filter { it.tmdb != null }.groupBy { it.tmdb!! }
        if (byTmdb.isEmpty()) return@coroutineScope emptyList()
        val pf = Taxonomy.platforms.map { p ->
            async {
                val ids = discoverIds(key, isMovie, "with_watch_providers=${p.tmdbId}&watch_region=$region&watch_monetization_types=flatrate", 20)
                val list = ids.flatMap { byTmdb[it].orEmpty() }.distinctBy { it.key }
                if (list.size >= 3) Group("p:${p.key}", p.title, GroupKind.PLATFORM, list.sortedByDescending { it.added }) else null
            }
        }
        val ct = Taxonomy.countries.filter { it.iso.isNotEmpty() }.map { c ->
            async {
                val ids = discoverIds(key, isMovie, "with_origin_country=${c.iso}", 15)
                val list = ids.flatMap { byTmdb[it].orEmpty() }.distinctBy { it.key }
                if (list.size >= 3) Group("c:${c.key}", c.title, GroupKind.COUNTRY, list.sortedByDescending { it.added }, c.flag) else null
            }
        }
        (pf + ct).awaitAll().filterNotNull()
    }
}

fun mergeGroups(base: List<Group>, extra: List<Group>): List<Group> {
    val map = linkedMapOf<String, Group>()
    base.forEach { map[it.key] = it }
    extra.forEach { e ->
        val b = map[e.key]
        map[e.key] = if (b == null) e else b.copy(items = (b.items + e.items).distinctBy { it.key })
    }
    return map.values.sortedByDescending { it.items.size }
}

data class CastMember(val name: String, val role: String, val photo: String?)
data class TmdbInfo(
    val id: String,
    val logo: String?,            // logotipo del título (PNG con transparencia)
    val backdrop: String?,
    val score: Double,            // nota de 0 a 10
    val cert: String?,            // clasificación por edades del país elegido (AA, B, PG-13…)
    val cast: List<CastMember>,
    val crew: String?,            // dirección o creación
    val trailerKey: String?,      // clave de YouTube
    val recommended: List<String>, // ids de TMDB parecidos
    val tagline: String? = null,
)

object TmdbImg { fun url(path: String?, size: String = "w500") = path?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/$size$it" } }

/** Ficha completa de un título desde TMDB (una sola llamada con todo lo necesario). Se guarda 7 días. */
suspend fun Tmdb.details(client: OkHttpClient, cacheDir: File, key: String, region: String, m: Media): TmdbInfo? = withContext(Dispatchers.IO) {
    if (key.isBlank()) return@withContext null
    val isMovie = m.kind == Kind.MOVIE
    val type = if (isMovie) "movie" else "tv"
    fun get(path: String, query: String): JSONObject? {
        val bearer = key.startsWith("eyJ")
        val rb = Request.Builder().url("https://api.themoviedb.org/3/$path?$query" + if (bearer) "" else "&api_key=$key")
        if (bearer) rb.header("Authorization", "Bearer $key")
        return runCatching { client.newCall(rb.build()).execute().use { r -> if (!r.isSuccessful) null else JSONObject(r.body?.string() ?: return@use null) } }.getOrNull()
    }
    val cache = File(cacheDir, "tmdbinfo_${type}_${m.id}_$region.json")
    var o: JSONObject? = if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < 7L * 86400_000) runCatching { JSONObject(cache.readText()) }.getOrNull() else null
    if (o == null) {
        var id = m.tmdb?.takeIf { it.isNotBlank() && it != "0" }
        if (id == null) {
            val title = cleanTitle(m.name)
            val q = "query=" + java.net.URLEncoder.encode(title, "UTF-8") + "&language=es-MX" + (m.year?.takeIf { it.length == 4 }?.let { if (isMovie) "&year=$it" else "&first_air_date_year=$it" } ?: "")
            id = get("search/$type", q)?.optJSONArray("results")?.optJSONObject(0)?.optInt("id")?.takeIf { it > 0 }?.toString()
        }
        if (id == null) return@withContext null
        o = get("$type/$id", "language=es-MX&append_to_response=credits,videos,images,release_dates,content_ratings,recommendations&include_image_language=es,en,null&include_video_language=es,en,null") ?: return@withContext null
        runCatching { cache.writeText(o.toString()) }
    }
    val j = o!!
    val logos = j.optJSONObject("images")?.optJSONArray("logos")
    var logo: String? = null
    if (logos != null) {
        val list = List(logos.length()) { logos.getJSONObject(it) }
        logo = (list.firstOrNull { it.optString("iso_639_1") == "es" } ?: list.firstOrNull { it.optString("iso_639_1") == "en" } ?: list.firstOrNull())?.optString("file_path")
    }
    val cert: String? = if (isMovie) {
        val rs = j.optJSONObject("release_dates")?.optJSONArray("results")
        fun certOf(iso: String): String? = (0 until (rs?.length() ?: 0)).map { rs!!.getJSONObject(it) }.firstOrNull { it.optString("iso_3166_1") == iso }
            ?.optJSONArray("release_dates")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).optString("certification") }.firstOrNull { it.isNotBlank() } }
        certOf(region) ?: certOf("US")
    } else {
        val rs = j.optJSONObject("content_ratings")?.optJSONArray("results")
        fun certOf(iso: String): String? = (0 until (rs?.length() ?: 0)).map { rs!!.getJSONObject(it) }.firstOrNull { it.optString("iso_3166_1") == iso }?.optString("rating")?.takeIf { it.isNotBlank() }
        certOf(region) ?: certOf("US")
    }
    val castArr = j.optJSONObject("credits")?.optJSONArray("cast")
    val cast = List(minOf(castArr?.length() ?: 0, 14)) { castArr!!.getJSONObject(it) }.map { CastMember(it.optString("name"), it.optString("character"), TmdbImg.url(it.optString("profile_path"), "w185")) }
    val crewArr = j.optJSONObject("credits")?.optJSONArray("crew")
    val crew = if (isMovie) (0 until (crewArr?.length() ?: 0)).map { crewArr!!.getJSONObject(it) }.filter { it.optString("job") == "Director" }.joinToString(", ") { it.optString("name") }.ifBlank { null }
        else j.optJSONArray("created_by")?.let { a -> (0 until a.length()).joinToString(", ") { a.getJSONObject(it).optString("name") } }?.ifBlank { null }
    val vids = j.optJSONObject("videos")?.optJSONArray("results")
    val vl = List(vids?.length() ?: 0) { vids!!.getJSONObject(it) }.filter { it.optString("site") == "YouTube" }
    val trailer = (vl.firstOrNull { it.optString("type") == "Trailer" && it.optString("iso_639_1") == "es" } ?: vl.firstOrNull { it.optString("type") == "Trailer" } ?: vl.firstOrNull())?.optString("key")
    val rec = j.optJSONObject("recommendations")?.optJSONArray("results")
    TmdbInfo(
        j.optInt("id").toString(), TmdbImg.url(logo, "w500"), TmdbImg.url(j.optString("backdrop_path"), "w1280"),
        j.optDouble("vote_average", 0.0), cert, cast, crew, trailer,
        List(rec?.length() ?: 0) { rec!!.getJSONObject(it).optInt("id").toString() }, j.optString("tagline").ifBlank { null })
}
