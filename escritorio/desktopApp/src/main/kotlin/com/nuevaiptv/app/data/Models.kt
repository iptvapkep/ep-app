package com.nuevaiptv.app.data

import java.net.URLEncoder

enum class Kind { MOVIE, SERIES }

/** Nombre para mostrar: quita prefijos de idioma/versión ("EN ", "Sub ", "ES: ") y el año final "(2026)". */
fun cleanTitle(s: String): String {
    var r = s.trim()
    r = r.replace(Regex("^(?:EN|ES|CA|LAT|LATAM|FR|PT|DE|IT|MX|CAST|SU|VOSE|DUAL|SUB|DUB|Sub|Dub)\\b[\\s|:\\-]+"), "")
    val tag = Regex("\\s*[\\(\\[](?:(?:19|20)\\d{2}|[a-z]{2}-[a-z]{2}|subt[ií]tulos?|subtitulad[oa]|latino|castellano|dual|multi|hd|fhd|4k|uhd)[\\)\\]]\\s*$", RegexOption.IGNORE_CASE)
    while (tag.containsMatchIn(r)) r = r.replace(tag, "")
    return r.ifBlank { s.trim() }
}

data class Account(
    val server: String,
    val user: String,
    val pass: String,
    val formats: List<String> = emptyList(),
    val status: String = "",
    val expiry: Long = 0,
    val maxConn: String = "",
) {
    private fun e(s: String) = URLEncoder.encode(s, "UTF-8")
    fun api(action: String? = null, extra: String = ""): String =
        "$server/player_api.php?username=${e(user)}&password=${e(pass)}" +
            (if (action != null) "&action=$action" else "") + extra

    fun liveUrl(id: String, forceExt: String? = null): String {
        // Igual que n.apk: se prefiere ts; m3u8 solo si el servidor no ofrece ts.
        val ext = forceExt ?: LivePref.ext?.takeIf { p -> formats.isEmpty() || formats.any { it.equals(p, true) } } ?: if (formats.isEmpty() || formats.any { it.equals("ts", true) }) "ts" else "m3u8"
        return "$server/live/${e(user)}/${e(pass)}/$id.$ext"
    }
    /** Catch-up (Xtream timeshift): programa que ya pasó. start = "yyyy-MM-dd HH:mm:ss" en hora del servidor. */
    fun catchupUrl(id: String, startStr: String, minutes: Int): String {
        val st = startStr.trim().substring(0, 16).replace(' ', ':').replace(':', '-').let { it.substring(0, 10) + ":" + it.substring(11) }
        return "$server/timeshift/${e(user)}/${e(pass)}/$minutes/$st/$id.ts"
    }
    fun movieUrl(id: String, ext: String) = "$server/movie/${e(user)}/${e(pass)}/$id.${ext.ifBlank { "mp4" }}"
    fun episodeUrl(id: String, ext: String) = "$server/series/${e(user)}/${e(pass)}/$id.${ext.ifBlank { "mp4" }}"
}

data class Category(val id: String, val name: String)

data class Live(
    val id: String, val name: String, val icon: String?, val catId: String,
    val epgId: String?, val num: Int, val archive: Boolean = false, val url: String? = null, val group: String = "",
)

data class Media(
    val kind: Kind,
    val id: String,
    val name: String,
    val poster: String?,
    val catId: String,
    val ext: String = "",
    val rating: Double = 0.0,
    val added: Long = 0,
    val tmdb: String? = null,
    val year: String? = null,
    val plot: String? = null,
    val backdrop: String? = null,
    val genre: String? = null,
) {
    val key: String get() = (if (kind == Kind.MOVIE) "M" else "S") + id
}

data class Episode(
    val id: String, val season: Int, val num: Int, val title: String, val ext: String,
    val plot: String?, val image: String?, val durationSecs: Long,
)

data class SeriesDetail(val media: Media, val seasons: Map<Int, List<Episode>>, val trailer: String? = null)

data class MovieInfo(val plot: String?, val genre: String?, val year: String?, val backdrop: String?,
                     val durationMin: Int, val cast: String?, val director: String?, val rating: Double, val trailer: String? = null, val cover: String? = null)

data class EpgItem(val title: String, val desc: String, val start: Long, val end: Long, val startStr: String = "")

data class Profile(
    val id: String, val name: String, val color: Long, val pin: String? = null, val kids: Boolean = false, val avatar: String = "",
    val audioLang: String = "", val subLang: String = "", val subsOn: Boolean = false, val subSize: Float = 1f,
)

data class Progress(
    val key: String,          // M<id> o S<seriesId>
    val kind: Kind,
    val mediaId: String,
    val name: String,
    val poster: String?,
    val ext: String,
    val epId: String?,
    val season: Int,
    val epNum: Int,
    val epTitle: String?,
    val pos: Long,
    val dur: Long,
    val ts: Long,
) {
    val fraction: Float get() = if (dur <= 0) 0f else (pos.toFloat() / dur).coerceIn(0f, 1f)
}

data class Settings(
    val theme: String = "premium",      // classic | premium
    val lang: String = "es",            // es | en
    val fontScale: Float = 1f,
    val safeMargin: Int = 0,            // dp extra de margen para TV
    val resize: String = "fit",         // fit | fill | zoom | 16:9 | 4:3
    val audioLang: String = "",
    val subsOn: Boolean = false,
    val subLang: String = "",
    val subSize: Float = 1f,
    val subColor: String = "white",     // white | yellow | cyan
    val subBg: String = "shadow",       // none | shadow | box
    val autoResume: Boolean = true,
    val autoNext: Boolean = true,
    val adultEnabled: Boolean = false,
    val adultPin: String = "",
    val tmdbKey: String = "",
    val tmdbRegion: String = "MX",
    val bufferMode: String = "normal",  // normal | max
    val m3uUrl: String = "",
    val liveFormat: String = "ts",      // ts | m3u8 (formato de los canales en vivo)
    val liveView: String = "list",      // list | grid (lista o mosaico)
    val sportPref: String = "",         // deporte favorito (clave de Sports) o "" para todos
    val remoteMode: Int = -1,           // Controla tu TV: -1 automático (solo en TV), 0 apagado, 1 encendido
    val tvName: String = "",            // nombre con que esta TV aparece en el teléfono
)

/** Formato de canales en vivo elegido en Ajustes (lo lee Account.liveUrl). */
object LivePref { @Volatile var ext: String? = null }
