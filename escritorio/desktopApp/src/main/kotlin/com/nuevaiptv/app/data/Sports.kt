package com.nuevaiptv.app.data

object Sports {
    data class Sport(val key: String, val es: String, val en: String, val icon: String, val words: List<String>)

    val list = listOf(
        Sport("nfl", "Fútbol americano", "American football", "🏈", listOf("nfl", "americano", "ncaa football", "college football", "super bowl")),
        Sport("soccer", "Fútbol", "Soccer", "⚽", listOf("futbol", "soccer", "liga", "champions", "uefa", "libertadores", "fifa", "premier league", "laliga", "bundesliga", "serie a", "mls", "copa", "tudn", "liga mx", "eredivisie")),
        Sport("mlb", "Béisbol", "Baseball", "⚾", listOf("mlb", "beisbol", "baseball", "lmb", "serie del caribe")),
        Sport("nba", "Baloncesto", "Basketball", "🏀", listOf("nba", "basket", "baloncesto", "wnba", "euroliga")),
        Sport("wrestling", "Lucha / Combate", "Wrestling / Fighting", "🥊", listOf("ufc", "wwe", "aew", "lucha", "boxeo", "boxing", "mma", "combate", "fight")),
        Sport("golf", "Golf", "Golf", "⛳", listOf("golf", "pga")),
        Sport("hockey", "Hockey", "Hockey", "🏒", listOf("nhl", "hockey")),
        Sport("motor", "Motor", "Motorsport", "🏎️", listOf("f1", "formula", "motogp", "nascar", "indycar", "motor", "racing")),
        Sport("tennis", "Tenis", "Tennis", "🎾", listOf("tenis", "tennis", "atp", "wta", "roland garros", "wimbledon")),
    )
    private val general = listOf("deporte", "deportes", "sport", "sports", "espn", "dazn", "bein", "directv sports", "win sports", "tnt sports",
        "sky sports", "eurosport", "claro sports", "fox sports", "movistar deportes", "gol tv", "golazo", "vamos", "tyc", "tudn", "marca", "sportv", "ppv", "evento", "events")

    private fun has(n: String, w: String) = " $n ".contains(" $w ")

    /** Devuelve la clave del deporte, "general" si es de deportes sin deporte concreto, o null si no es deportivo. */
    fun classify(name: String, catName: String): String? {
        val n = Taxonomy.norm(name); val c = Taxonomy.norm(catName)
        for (s in list) if (s.words.any { has(n, it) || has(c, it) }) return s.key
        if (general.any { has(n, it) || has(c, it) }) return "general"
        return null
    }
    fun title(key: String, en: Boolean) = list.firstOrNull { it.key == key }?.let { if (en) it.en else it.es } ?: if (en) "Sports" else "Deportes"
    fun icon(key: String) = list.firstOrNull { it.key == key }?.icon ?: "🏆"
}
