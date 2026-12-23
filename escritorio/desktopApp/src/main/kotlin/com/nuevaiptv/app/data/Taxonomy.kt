package com.nuevaiptv.app.data

import java.text.Normalizer

enum class GroupKind { PLATFORM, COUNTRY, GENRE }

data class Group(val key: String, val title: String, val kind: GroupKind, val items: List<Media>, val flag: String? = null)

object Taxonomy {
    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9+]+"), " ").trim()

    // plataformas: clave, título, palabras que las identifican, id de TMDB
    data class Platform(val key: String, val title: String, val words: List<String>, val tmdbId: Int)
    val platforms = listOf(
        Platform("netflix", "Netflix", listOf("netflix"), 8),
        Platform("prime", "Prime Video", listOf("prime", "amazon"), 119),
        Platform("max", "Max / HBO", listOf("max", "hbo"), 1899),
        Platform("disney", "Disney+", listOf("disney"), 337),
        Platform("apple", "Apple TV+", listOf("apple"), 350),
        Platform("hulu", "Hulu", listOf("hulu"), 15),
        Platform("paramount", "Paramount+", listOf("paramount"), 531),
        Platform("crunchy", "Crunchyroll", listOf("crunchyroll"), 283),
        Platform("star", "Star+", listOf("star+", "starplus"), 619),
        Platform("peacock", "Peacock", listOf("peacock"), 386),
        Platform("vix", "ViX", listOf("vix"), 554),
        Platform("claro", "Claro Video", listOf("claro"), 167),
    )

    data class Country(val key: String, val title: String, val flag: String, val words: List<String>, val iso: String)
    val countries = listOf(
        Country("mx", "México", "🇲🇽", listOf("mexico", "mexicano", "mexicanas", "mexicanos"), "MX"),
        Country("es", "España", "🇪🇸", listOf("espana", "spain", "espanol", "espanolas"), "ES"),
        Country("ar", "Argentina", "🇦🇷", listOf("argentina", "argentino"), "AR"),
        Country("co", "Colombia", "🇨🇴", listOf("colombia", "colombiano"), "CO"),
        Country("cl", "Chile", "🇨🇱", listOf("chile", "chileno"), "CL"),
        Country("pe", "Perú", "🇵🇪", listOf("peru", "peruano"), "PE"),
        Country("ve", "Venezuela", "🇻🇪", listOf("venezuela", "venezolano"), "VE"),
        Country("br", "Brasil", "🇧🇷", listOf("brasil", "brazil", "brasileno"), "BR"),
        Country("us", "Estados Unidos", "🇺🇸", listOf("usa", "eeuu", "estados unidos", "united states", "americano"), "US"),
        Country("gb", "Reino Unido", "🇬🇧", listOf("uk", "reino unido", "united kingdom", "britanico"), "GB"),
        Country("fr", "Francia", "🇫🇷", listOf("francia", "france", "frances"), "FR"),
        Country("it", "Italia", "🇮🇹", listOf("italia", "italy", "italiano"), "IT"),
        Country("de", "Alemania", "🇩🇪", listOf("alemania", "germany", "aleman"), "DE"),
        Country("kr", "Corea", "🇰🇷", listOf("corea", "korea", "coreano", "kdrama", "k drama"), "KR"),
        Country("jp", "Japón", "🇯🇵", listOf("japon", "japan", "japones", "anime"), "JP"),
        Country("in", "India", "🇮🇳", listOf("india", "bollywood"), "IN"),
        Country("tr", "Turquía", "🇹🇷", listOf("turquia", "turkey", "turco"), "TR"),
        Country("cn", "China", "🇨🇳", listOf("china", "chino"), "CN"),
        Country("lat", "Latinoamérica", "🌎", listOf("latino", "latinoamerica", "latinoamericano"), ""),
    )

    // sinónimos de géneros (inglés → clave en español) para fusionar duplicados
    private val genreMap = linkedMapOf(
        "accion" to listOf("action", "accion"),
        "aventura" to listOf("adventure", "aventura", "aventuras"),
        "animacion" to listOf("animation", "animacion", "animados", "animated", "infantil", "kids", "ninos"),
        "comedia" to listOf("comedy", "comedia", "comedias"),
        "crimen" to listOf("crime", "crimen", "policial", "policiaco"),
        "documental" to listOf("documentary", "documental", "documentales"),
        "drama" to listOf("drama", "dramas"),
        "familia" to listOf("family", "familia", "familiar"),
        "fantasia" to listOf("fantasy", "fantasia"),
        "historia" to listOf("history", "historia", "historico"),
        "terror" to listOf("horror", "terror"),
        "musica" to listOf("music", "musica", "musical"),
        "misterio" to listOf("mystery", "misterio"),
        "romance" to listOf("romance", "romantico"),
        "ciencia ficcion" to listOf("science fiction", "sci fi", "scifi", "ciencia ficcion", "ficcion"),
        "suspenso" to listOf("thriller", "suspenso", "suspense"),
        "guerra" to listOf("war", "guerra", "belico"),
        "western" to listOf("western", "oeste"),
        "novelas" to listOf("novela", "novelas", "telenovela", "telenovelas"),
        "anime" to listOf("anime"),
        "navidad" to listOf("navidad", "christmas"),
        "estrenos" to listOf("estreno", "estrenos", "new releases", "cine"),
    )
    private val genreTitles = mapOf(
        "accion" to "Acción", "aventura" to "Aventura", "animacion" to "Animación", "comedia" to "Comedia",
        "crimen" to "Crimen", "documental" to "Documentales", "drama" to "Drama", "familia" to "Familia",
        "fantasia" to "Fantasía", "historia" to "Historia", "terror" to "Terror", "musica" to "Música",
        "misterio" to "Misterio", "romance" to "Romance", "ciencia ficcion" to "Ciencia ficción",
        "suspenso" to "Suspenso", "guerra" to "Guerra", "western" to "Western", "novelas" to "Novelas",
        "anime" to "Anime", "navidad" to "Navidad", "estrenos" to "Estrenos",
    )

    private val noise = setOf("peliculas", "pelicula", "movies", "movie", "series", "serie", "vod", "hd", "fhd", "uhd",
        "4k", "hevc", "de", "del", "la", "las", "los", "el", "en", "para", "ver", "online", "lat", "latino", "es", "en", "us", "mx", "sd")

    private fun hasWord(text: String, w: String) = " $text ".contains(" $w ")

    fun isAdult(name: String): Boolean {
        val n = norm(name)
        return listOf("xxx", "adult", "adulto", "adultos", "porn", "18", "erotic", "erotico", "hentai", "sexo", "xx", "sex", "sexy", "porno", "playboy", "hustler", "brazzers", "onlyfans", "x-rated")
            .any { hasWord(n, it) } || n.contains("18+") || n.contains("+18")
    }

    private fun isSport(n: String) = false

    private val kidsWords = listOf("infantil", "infantiles", "kids", "kid", "ninos", "nino", "animacion", "animados", "animado", "animated",
        "animation", "familia", "familiar", "family", "disney", "pixar", "nickelodeon", "nick", "cartoon", "cartoons", "dibujos", "junior", "baby",
        "dreamworks", "boomerang", "tooncast", "toons", "clan", "peques", "preescolar", "anime kids")
    private val notKidsWords = listOf("terror", "horror", "gore", "crimen", "crime", "violencia", "guerra", "war", "thriller", "suspenso", "slasher", "+16", "+18", "16+", "18+")

    /** Categorías aptas para un perfil de niños (solo las que dicen ser infantiles/familiares y no traen etiquetas de terror o violencia). */
    fun isKidsCategory(name: String): Boolean {
        if (isAdult(name)) return false
        val n = norm(name)
        if (notKidsWords.any { hasWord(n, norm(it)) } || n.contains("18+") || n.contains("+18")) return false
        return kidsWords.any { hasWord(n, it) }
    }

    /** Construye grupos de plataforma, país y género a partir de las categorías del servicio. */
    fun build(cats: List<Category>, items: List<Media>): List<Group> {
        val byCat = items.groupBy { it.catId }
        val acc = linkedMapOf<String, MutableList<Media>>()
        val meta = hashMapOf<String, Triple<GroupKind, String, String?>>()
        for (c in cats) {
            val list = byCat[c.id] ?: continue
            val n = norm(c.name)
            if (n.isBlank()) continue
            var key: String; var kind: GroupKind; var title: String; var flag: String? = null
            val pf = platforms.firstOrNull { p -> p.words.any { hasWord(n, it) } }
            val ct = countries.firstOrNull { c2 -> c2.words.any { hasWord(n, it) } }
            val genre = genreMap.entries.firstOrNull { (_, ws) -> ws.any { hasWord(n, it) } }?.key
            if (pf != null) { key = "p:${pf.key}"; kind = GroupKind.PLATFORM; title = pf.title }
            else if (ct != null && genre == null) { key = "c:${ct.key}"; kind = GroupKind.COUNTRY; title = ct.title; flag = ct.flag }
            else if (genre != null) { key = "g:$genre"; kind = GroupKind.GENRE; title = genreTitles[genre] ?: genre }
            else {
                val rest = n.split(" ").filter { it !in noise && it.length > 1 }.joinToString(" ")
                if (rest.isBlank()) continue
                key = "g:$rest"; kind = GroupKind.GENRE
                title = rest.split(" ").joinToString(" ") { it.replaceFirstChar { ch -> ch.uppercase() } }
            }
            acc.getOrPut(key) { mutableListOf() }.addAll(list)
            meta.putIfAbsent(key, Triple(kind, title, flag))
        }
        return acc.map { (k, v) ->
            val m = meta.getValue(k)
            Group(k, m.second, m.first, v.distinctBy { it.key }.sortedByDescending { it.added }, m.third)
        }.sortedByDescending { it.items.size }
    }
}
