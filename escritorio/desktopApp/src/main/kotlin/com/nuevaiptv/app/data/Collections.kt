package com.nuevaiptv.app.data

/** Una colección (saga, universo o tema): títulos del catálogo que van juntos, en orden de estreno. */
data class Coll(val key: String, val title: String, val items: List<Media>, val blurb: String? = null) {
    val movies: Int get() = items.count { it.kind == Kind.MOVIE }
    val shows: Int get() = items.count { it.kind == Kind.SERIES }
    /** Años del primer y último estreno (si los títulos traen año). */
    val years: Pair<Int, Int>? get() {
        val ys = items.mapNotNull { it.year?.take(4)?.toIntOrNull()?.takeIf { y -> y in 1900..2100 } }
        return if (ys.isEmpty()) null else ys.min() to ys.max()
    }
    val cover: Media? get() = items.firstOrNull { !it.backdrop.isNullOrBlank() } ?: items.firstOrNull { !it.poster.isNullOrBlank() } ?: items.firstOrNull()
}

/**
 * Arma las colecciones del catálogo. Dos fuentes:
 *  1) sagas y universos conocidos (se buscan por nombre, con o sin acentos y en español o inglés);
 *  2) secuelas detectadas solas: varios títulos que comparten el mismo nombre base ("Rambo 2", "Rambo III"…).
 */
object CollectionBuilder {
    private class Saga(val title: String, val words: List<String>, val blurb: String? = null)

    private fun s(title: String, vararg w: String) = Saga(title, w.toList())

    private val sagas = listOf(
        s("Universo Marvel", "iron man", "thor", "captain america", "capitan america", "avengers", "vengadores", "guardians of the galaxy", "guardianes de la galaxia", "ant man",
            "hombre hormiga", "doctor strange", "doctor extrano", "black panther", "pantera negra", "captain marvel", "capitana marvel", "shang chi", "eternals", "eternos", "black widow",
            "viuda negra", "the marvels", "wandavision", "loki", "hawkeye", "ojo de halcon", "moon knight", "she hulk", "ms marvel", "daredevil", "punisher", "x men", "xmen", "wolverine", "deadpool", "incredible hulk", "hulk"),
        s("Universo Spider-Man", "spider man", "spiderman", "hombre arana", "spider verse", "aranaverso", "venom", "morbius", "madame web", "kraven"),
        s("Universo DC", "batman", "superman", "wonder woman", "mujer maravilla", "aquaman", "justice league", "liga de la justicia", "suicide squad", "escuadron suicida", "joker", "the flash",
            "shazam", "black adam", "blue beetle", "green lantern", "linterna verde", "birds of prey", "aves de presa", "man of steel", "hombre de acero", "peacemaker", "teen titans", "jovenes titanes", "watchmen"),
        s("Star Wars", "star wars", "guerra de las galaxias", "mandalorian", "andor", "obi wan", "ahsoka", "clone wars", "rogue one", "boba fett", "bad batch"),
        s("Harry Potter y Animales Fantásticos", "harry potter", "fantastic beasts", "animales fantasticos"),
        s("El Señor de los Anillos", "senor de los anillos", "lord of the rings", "hobbit", "rings of power", "anillos de poder"),
        s("Rápidos y Furiosos", "fast furious", "fast and furious", "rapidos y furiosos", "rapidos furiosos", "fast x", "hobbs shaw", "hobbs and shaw"),
        s("John Wick", "john wick"),
        s("Misión: Imposible", "mission impossible", "mision imposible"),
        s("Jurassic Park y Jurassic World", "jurassic", "jurasico", "parque jurasico", "mundo jurasico"),
        s("Piratas del Caribe", "pirates of the caribbean", "piratas del caribe"),
        s("Matrix", "^matrix", "the matrix"),
        s("Toy Story", "toy story", "buzz lightyear"),
        s("Shrek y El Gato con Botas", "shrek", "puss in boots", "gato con botas"),
        s("La Era de Hielo", "ice age", "era de hielo"),
        s("Kung Fu Panda", "kung fu panda"),
        s("Madagascar", "madagascar", "pinguinos de madagascar"),
        s("Mi Villano Favorito y Minions", "despicable me", "mi villano favorito", "minions"),
        s("Cómo entrenar a tu dragón", "how to train your dragon", "como entrenar a tu dragon"),
        s("Hotel Transilvania", "hotel transylvania", "hotel transilvania"),
        s("Los Increíbles", "incredibles", "increibles"),
        s("Frozen", "^frozen"),
        s("Zootrópolis", "zootopia", "zootropolis"),
        s("Terminator", "terminator"),
        s("Alien y Depredador", "^alien", "^aliens", "^prometheus", "^predator", "^depredador", "-alien tv", "-alien abduction", "-alien invasion", "-aliens in the attic", "-aliens in the wild"),
        s("Rocky y Creed", "^rocky", "^creed"),
        s("Rambo", "^rambo", "first blood", "rambo"),
        s("Los Indestructibles", "expendables", "indestructibles", "los mercenarios"),
        s("Duro de Matar", "die hard", "duro de matar", "la jungla de cristal"),
        s("Arma Letal", "lethal weapon", "arma mortal"),
        s("Volver al Futuro", "back to the future", "volver al futuro", "regreso al futuro"),
        s("Indiana Jones", "indiana jones"),
        s("Jason Bourne", "bourne"),
        s("James Bond 007", "james bond", "007", "skyfall", "spectre", "casino royale", "quantum of solace", "goldfinger", "thunderball", "no time to die", "sin tiempo para morir", "die another day"),
        s("Star Trek", "star trek", "viaje a las estrellas"),
        s("El Planeta de los Simios", "planet of the apes", "planeta de los simios", "reino del planeta de los simios"),
        s("Mad Max", "mad max", "furiosa"),
        s("Transformers", "transformers"),
        s("Los Juegos del Hambre", "hunger games", "juegos del hambre"),
        s("Crepúsculo", "twilight", "crepusculo"),
        s("Divergente", "divergent", "divergente", "insurgente", "allegiant"),
        s("Maze Runner", "maze runner", "correr o morir"),
        s("Percy Jackson", "percy jackson"),
        s("Las Crónicas de Narnia", "narnia"),
        s("Resident Evil", "resident evil"),
        s("Inframundo (Underworld)", "underworld", "inframundo"),
        s("El Conjuro y su universo", "conjuring", "el conjuro", "annabelle", "la monja", "the nun", "la llorona", "expediente warren"),
        s("Saw", "^saw", "jigsaw"),
        s("Scream", "^scream", "scream"),
        s("Halloween", "^halloween"),
        s("Pesadilla en Elm Street", "nightmare on elm street", "pesadilla en elm street"),
        s("Viernes 13", "friday the 13th", "viernes 13"),
        s("Insidious", "insidious", "insidioso"),
        s("Actividad Paranormal", "paranormal activity", "actividad paranormal"),
        s("La Purga", "the purge", "la purga"),
        s("Destino Final", "final destination", "destino final"),
        s("Búsqueda Implacable", "^taken", "busqueda implacable"),
        s("¿Qué pasó ayer?", "hangover", "resacon", "que paso ayer"),
        s("American Pie", "american pie", "american wedding", "american reunion"),
        s("Scary Movie", "scary movie"),
        s("Austin Powers", "austin powers"),
        s("Mi Pobre Angelito", "home alone", "mi pobre angelito", "solo en casa"),
        s("Bad Boys", "bad boys", "dos policias rebeldes"),
        s("Ocean's", "ocean s", "oceans"),
        s("Karate Kid y Cobra Kai", "karate kid", "cobra kai"),
        s("Barbie", "^barbie"),
        s("Sonic", "^sonic"),
        s("Chucky", "chucky", "child s play", "juego de ninos"),
        s("Pokémon", "pokemon"),
        s("Dragon Ball", "dragon ball", "dragonball"),
        s("One Piece", "one piece"),
        s("Naruto y Boruto", "naruto", "boruto"),
        s("Los Simpson", "simpson", "simpsons"),
        s("El Padrino", "godfather", "el padrino"),
        s("Cazafantasmas", "ghostbusters", "cazafantasmas"),
        s("Hombres de Negro", "men in black", "hombres de negro"),
        s("Godzilla y Kong", "godzilla", "^king kong", "^kong", "^kong skull island"),
        s("Avatar", "^avatar"),
        s("Sherlock Holmes", "sherlock"),
        s("El Exorcista", "exorcist", "exorcista"),
        s("La Familia Addams y Merlina", "addams", "merlina", "wednesday"),
        s("Scooby-Doo", "scooby"),
        s("Tom y Jerry", "tom and jerry", "tom y jerry"),
        s("La Patrulla Canina", "paw patrol", "patrulla canina"),
        s("Bob Esponja", "bob esponja", "spongebob"),
        s("Narcoseries y crimen", "narcos", "el chapo", "senor de los cielos", "pablo escobar", "patron del mal", "reina del sur", "cartel de los sapos", "el cartel"),
        Saga("Especial de Navidad", listOf("christmas", "navidad", "navideno", "navidena", "navidenos", "santa claus", "grinch", "polar express", "nochebuena", "rudolph", "frosty", "cascanueces", "nutcracker", "krampus", "papa noel", "reyes magos"),
            "Para ver en familia: lo mejor de la temporada."),
    )

    private val roman = Regex("\\s+(\\d{1,2}|i{1,3}|iv|v|vi{0,3}|ix|x)$")
    private val partWord = Regex("\\s+(parte|part|capitulo|chapter|volumen|vol)(\\s+\\d+)?$")
    private val stopStems = setOf("la casa", "el amor", "mi amor", "love", "the", "el", "la", "los", "las", "una", "un", "amor", "la vida", "mi vida", "my", "the last", "el ultimo", "la ultima")

    private fun matches(n: String, padded: String, w: String): Boolean =
        if (w.startsWith("^")) { val x = w.substring(1); n == x || n.startsWith("$x ") } else { val i = padded.indexOf(" $w "); i >= 0 && padded.substring(0, i).count { it == ' ' } <= 3 }

    /** `norm` devuelve el nombre ya normalizado (sin acentos ni símbolos). */
    fun build(movies: List<Media>, series: List<Media>, norm: (Media) -> String): List<Coll> {
        data class Row(val m: Media, val n: String, val p: String)
        // una sola versión de cada título (mismo id TMDB o nombre casi igual)
        val seen = HashSet<String>()
        val rows = ArrayList<Row>(movies.size + series.size)
        for (m in movies) { val k = dupKeyOf(m); if (seen.add(k)) norm(m).let { rows.add(Row(m, it, " $it ")) } }
        for (m in series) { val k = dupKeyOf(m); if (seen.add(k)) norm(m).let { rows.add(Row(m, it, " $it ")) } }

        val out = ArrayList<Coll>()
        val inSaga = HashSet<String>()
        for (sg in sagas) {
            var hits = rows.filter { r -> sg.words.any { w -> !w.startsWith("-") && matches(r.n, r.p, w) } && sg.words.none { w -> w.startsWith("-") && matches(r.n, r.p, "^" + w.substring(1)) } }.map { it.m }
            if (hits.size > 60) hits = hits.filter { !it.poster.isNullOrBlank() }.sortedByDescending { it.rating }.take(60)
            if (hits.size >= 2) {
                out.add(Coll("s:" + Taxonomy.norm(sg.title).replace(' ', '_'), sg.title, ordered(hits), sg.blurb))
                hits.forEach { inSaga.add(it.key) }
            }
        }
        // secuelas detectadas solas
        val byStem = HashMap<String, MutableList<Media>>()
        for (r in rows) {
            if (r.m.key in inSaga) continue
            stem(r.m)?.let { byStem.getOrPut(it) { ArrayList() }.add(r.m) }
        }
        for ((st, list) in byStem) {
            if (list.size < 3 || st in stopStems) continue
            val title = list.minByOrNull { cleanTitle(it.name).length }!!.let { cleanTitle(it.name).split(Regex("\\s*[:\\-–—]\\s+"), 2)[0].replace(Regex("\\s+(\\d{1,2}|[IVX]{1,4})$"), "").trim() }
            if (title.length < 4) continue
            out.add(Coll("a:$st", "$title " + "– Colección", ordered(list)))
        }
        return out.sortedWith(compareByDescending<Coll> { it.items.size.coerceAtMost(12) }.thenByDescending { it.items.count { m -> !m.poster.isNullOrBlank() } }.thenBy { it.title })
    }

    private fun dupKeyOf(m: Media): String {
        m.tmdb?.takeIf { it.isNotBlank() && it != "0" }?.let { return m.kind.name + it }
        return m.kind.name + Taxonomy.norm(cleanTitle(m.name)).replace(Regex("\\b(4k|uhd|fhd|hd|sd|1080p|720p|latino|castellano|subtitulado|sub|dual|multi|hdr)\\b"), " ").replace(Regex("\\s+"), " ").trim()
    }

    private fun ordered(l: List<Media>): List<Media> =
        l.sortedWith(compareBy<Media> { it.year?.take(4)?.toIntOrNull()?.takeIf { y -> y in 1900..2100 } ?: 9999 }.thenBy { Taxonomy.norm(cleanTitle(it.name)) })

    private fun stem(m: Media): String? {
        val base = cleanTitle(m.name).split(Regex("\\s*[:\\-–—]\\s+"), 2)[0]
        var s = Taxonomy.norm(base)
        s = s.replace(partWord, "").replace(roman, "").trim()
        if (s.length < 7 || !s.contains(' ') && s.length < 9) return null
        return s
    }
}
