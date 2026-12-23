package com.nuevaiptv.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Comprobación ligera de canales: pide solo el primer KB del stream y cierra enseguida (uno a la vez, para no ocupar conexiones de la cuenta). */
object ChannelProbe {
    private val http = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).callTimeout(8, TimeUnit.SECONDS).followRedirects(true).build()

    /** true = responde, false = caído, null = no se pudo saber (p. ej. sin internet): en duda se muestra. */
    suspend fun alive(url: String): Boolean? = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(url).header("Range", "bytes=0-1023").build()).execute().use { r ->
                if (r.code !in 200..299) return@use if (r.code in 400..599 && r.code != 429 && r.code != 458 && r.code != 884) false else null
                val n = r.body?.source()?.let { s -> runCatching { s.request(1); s.buffer.size }.getOrDefault(0L) } ?: 0L
                n > 0
            }
        }.getOrNull()
    }
}
