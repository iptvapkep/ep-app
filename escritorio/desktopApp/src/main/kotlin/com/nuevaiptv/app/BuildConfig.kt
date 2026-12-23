package com.nuevaiptv.app

/** Valores fijados al compilar (dirección del servicio). */
object BuildConfig {
    val SERVER_URL: String = runCatching {
        val p = java.util.Properties()
        BuildConfig::class.java.getResourceAsStream("/ep-config.properties")?.use { p.load(it) }
        p.getProperty("server", "").trim()
    }.getOrDefault("")
}
