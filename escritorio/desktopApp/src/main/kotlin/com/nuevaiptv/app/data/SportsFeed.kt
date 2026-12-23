package com.nuevaiptv.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class SideTeam(val name: String, val logo: String?, val score: String?)

/** Un partido real. state: "pre" (próximo), "in" (en vivo) o "post" (terminado). */
data class Match(
    val id: String, val league: String, val home: SideTeam, val away: SideTeam,
    val state: String, val detail: String, val startMs: Long,
)

/**
 * Marcadores y resultados reales desde el servicio público de marcadores de ESPN (sin clave).
 * Es un servicio no oficial: si cambia o no responde, la pantalla simplemente no muestra tarjetas.
 */
object SportsFeed {
    private val leagues = listOf(
        "basketball/nba" to "NBA", "football/nfl" to "NFL", "baseball/mlb" to "MLB", "hockey/nhl" to "NHL",
        "soccer/mex.1" to "Liga MX", "soccer/esp.1" to "LaLiga", "soccer/eng.1" to "Premier League",
        "soccer/uefa.champions" to "Champions League", "soccer/usa.1" to "MLS", "soccer/conmebol.libertadores" to "Libertadores",
        "soccer/ger.1" to "Bundesliga", "soccer/ita.1" to "Serie A", "soccer/fra.1" to "Ligue 1", "soccer/arg.1" to "Liga Argentina",
        "soccer/bra.1" to "Brasileirão", "soccer/conmebol.sudamericana" to "Sudamericana", "soccer/concacaf.champions" to "Concacaf Champions",
        "basketball/wnba" to "WNBA", "football/college-football" to "NCAA Football",
    )
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()

    private fun get(url: String): JSONObject? = runCatching {
        http.newCall(Request.Builder().url(url).header("User-Agent", "okhttp/4.9.3").build()).execute().use { r ->
            if (!r.isSuccessful) null else JSONObject(r.body?.string() ?: return@use null)
        }
    }.getOrNull()

    private fun parse(j: JSONObject, league: String): List<Match> {
        val ev = j.optJSONArray("events") ?: return emptyList()
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return (0 until ev.length()).mapNotNull { i ->
            runCatching {
                val e = ev.getJSONObject(i)
                val st = e.getJSONObject("status")
                val type = st.getJSONObject("type")
                val comp = e.getJSONArray("competitions").getJSONObject(0).getJSONArray("competitors")
                fun side(ha: String): SideTeam? = (0 until comp.length()).map { comp.getJSONObject(it) }.firstOrNull { it.optString("homeAway") == ha }?.let { c ->
                    val tm = c.getJSONObject("team")
                    SideTeam(tm.optString("displayName", tm.optString("name")), tm.optString("logo").ifBlank { null }, c.optString("score").ifBlank { null })
                }
                val home = side("home") ?: return@runCatching null
                val away = side("away") ?: return@runCatching null
                val state = type.optString("state", "pre")
                Match(e.optString("id"), league, home, away, state, type.optString("shortDetail"), iso.parse(e.optString("date"))?.time ?: 0L)
            }.getOrNull()
        }
    }

    /**
     * Descarga marcadores en paralelo. Sin parámetros: todas las ligas, hoy y ayer.
     * Con "only": solo esas ligas y solo hoy (refresco ligero para las que tienen partidos en vivo).
     */
    @Volatile private var cache: List<Match> = emptyList()
    @Volatile private var cacheAt = 0L
    suspend fun fetch(only: Set<String>? = null): List<Match> {
        if (only == null && cache.isNotEmpty() && System.currentTimeMillis() - cacheAt < 30_000L) return cache
        val r = load(only)
        if (only == null && r.isNotEmpty()) { cache = r; cacheAt = System.currentTimeMillis() }
        return r
    }
    private suspend fun load(only: Set<String>?): List<Match> = withContext(Dispatchers.IO) {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val yesterday = fmt.format(Date(System.currentTimeMillis() - 24 * 3600_000L))
        val gate = Semaphore(6)
        val queries = if (only == null) listOf("", "?dates=$yesterday") else listOf("")
        val all = coroutineScope {
            leagues.filter { only == null || it.second in only }.flatMap { (path, name) ->
                queries.map { q ->
                    async { gate.withPermit { get("https://site.api.espn.com/apis/site/v2/sports/$path/scoreboard$q")?.let { parse(it, name) } ?: emptyList() } }
                }
            }.awaitAll().flatten()
        }
        all.distinctBy { it.league + it.id }
    }
}
