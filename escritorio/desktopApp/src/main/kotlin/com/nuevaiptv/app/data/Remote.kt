package com.nuevaiptv.app.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * "Controla tu TV": el teléfono manda órdenes a la app que corre en la TV, por la misma red Wi-Fi.
 *  - La TV abre un puerto local (HTTP) y responde a un aviso UDP para que el teléfono la encuentre.
 *  - Misma cuenta = se reconoce sola (llave derivada de la cuenta, nunca viaja por la red).
 *  - Otra cuenta = se escribe el código de 6 números que muestra la TV (de un solo uso y con límite de intentos).
 */
object RemoteProto {
    const val HTTP_PORT = 8767
    const val UDP_PORT = 8768
    private fun sha(s: String): String = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    /** Huella pública de la cuenta (sirve para saber si dos aparatos usan la misma, sin revelar nada). */
    fun fingerprint(a: Account): String = sha("f|${a.user}|${a.server}").take(16)
    /** Llave secreta que solo conocen los aparatos con la misma cuenta. */
    fun accountKey(a: Account): String = sha("k|${a.user}|${a.pass}|${a.server}")
    fun newToken(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    fun newCode(): String = "%06d".format(SecureRandom().nextInt(1_000_000))
    fun same(a: String, b: String): Boolean = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
}

data class TvInfo(val name: String, val ip: String, val port: Int, val fp: String)

/** Lado TV: recibe órdenes. `onCommand(cmd, arg)` corre en un hilo de red; quien lo da debe pasar al hilo principal si hace falta. */
class RemoteHost(
    private val name: () -> String,
    private val fp: () -> String,
    private val key: () -> String,
    private val tokens: MutableSet<String>,
    private val saveTokens: () -> Unit,
    private val onCommand: (String, String) -> Unit,
    private val state: () -> String,
) {
    @Volatile var code: String = ""
    @Volatile var running = false
        private set
    @Volatile var lastPaired: String? = null
    private var server: ServerSocket? = null
    private var udp: DatagramSocket? = null
    private val pool = Executors.newCachedThreadPool { r -> Thread(r, "ep-remote").apply { isDaemon = true } }
    private val fails = ConcurrentHashMap<String, MutableList<Long>>()

    fun start() {
        if (running) return
        running = true
        pool.execute {
            runCatching {
                val ss = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(RemoteProto.HTTP_PORT)) }
                server = ss
                while (running) { val c = ss.accept(); pool.execute { runCatching { handle(c) }; runCatching { c.close() } } }
            }
        }
        pool.execute {
            runCatching {
                val ds = DatagramSocket(null).apply { reuseAddress = true; bind(InetSocketAddress(RemoteProto.UDP_PORT)); broadcast = true }
                udp = ds
                val buf = ByteArray(256)
                while (running) {
                    val p = DatagramPacket(buf, buf.size); ds.receive(p)
                    if (String(p.data, 0, p.length).trim() == "EPTV?") {
                        val j = JSONObject().put("name", name()).put("port", RemoteProto.HTTP_PORT).put("fp", fp()).toString().toByteArray()
                        runCatching { ds.send(DatagramPacket(j, j.size, p.address, p.port)) }
                    }
                }
            }
        }
    }

    fun stop() {
        running = false
        runCatching { server?.close() }; runCatching { udp?.close() }
        server = null; udp = null
    }

    private fun tooManyFails(ip: String): Boolean {
        val now = System.currentTimeMillis()
        val l = fails.getOrPut(ip) { ArrayList() }
        synchronized(l) { l.removeAll { now - it > 60_000 }; return l.size >= 5 }
    }
    private fun addFail(ip: String) { val l = fails.getOrPut(ip) { ArrayList() }; synchronized(l) { l.add(System.currentTimeMillis()) } }

    private fun authorized(k: String?): Boolean = !k.isNullOrBlank() && (RemoteProto.same(k, key()) || tokens.any { RemoteProto.same(k, it) })

    private fun handle(c: Socket) {
        c.soTimeout = 4000
        val inp = BufferedInputStream(c.getInputStream())
        fun line(): String? { val sb = StringBuilder(); while (true) { val b = inp.read(); if (b < 0) return if (sb.isEmpty()) null else sb.toString(); if (b == '\n'.code) return sb.toString().trimEnd('\r'); if (sb.length > 2048) return null; sb.append(b.toChar()) } }
        val first = line() ?: return
        val parts = first.split(' ')
        if (parts.size < 2) return
        val method = parts[0]; val path = parts[1].substringBefore('?')
        var len = 0; var k: String? = null
        while (true) { val h = line() ?: break; if (h.isEmpty()) break
            val i = h.indexOf(':'); if (i > 0) { val n = h.substring(0, i).trim().lowercase(); val v = h.substring(i + 1).trim(); if (n == "content-length") len = v.toIntOrNull() ?: 0; if (n == "x-key") k = v } }
        val body = if (len in 1..4096) { val b = ByteArray(len); var r = 0; while (r < len) { val n = inp.read(b, r, len - r); if (n < 0) break; r += n }; String(b, 0, r) } else ""
        val ip = c.inetAddress?.hostAddress ?: "?"
        fun reply(codeN: Int, text: String, json: String) {
            val out = json.toByteArray()
            c.getOutputStream().apply { write("HTTP/1.1 $codeN $text\r\nContent-Type: application/json\r\nContent-Length: ${out.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(out); flush() }
        }
        when {
            method == "GET" && path == "/info" -> reply(200, "OK", JSONObject().put("app", "ep").put("name", name()).put("fp", fp()).put("v", 1).toString())
            method == "POST" && path == "/pair" -> {
                if (tooManyFails(ip)) { reply(429, "Too Many Requests", "{}"); return }
                val c0 = code
                if (c0.isNotEmpty() && RemoteProto.same(body.trim(), c0)) {
                    val tk = RemoteProto.newToken(); tokens.add(tk); saveTokens(); code = ""; lastPaired = ip
                    reply(200, "OK", JSONObject().put("token", tk).put("name", name()).toString())
                } else { addFail(ip); reply(403, "Forbidden", "{}") }
            }
            !authorized(k) -> { addFail(ip); reply(401, "Unauthorized", "{}") }
            method == "GET" && path == "/state" -> reply(200, "OK", state())
            method == "POST" && path == "/cmd" -> {
                val cmd = body.substringBefore(' ').trim(); val arg = if (body.contains(' ')) body.substringAfter(' ').trim() else ""
                if (cmd.isNotEmpty()) onCommand(cmd, arg)
                reply(200, "OK", state())
            }
            else -> reply(404, "Not Found", "{}")
        }
    }
}

/** Lado teléfono: busca TVs y les manda órdenes. Todo es bloqueante: llamar desde un hilo de fondo. */
object RemoteClient {
    private val json = "text/plain".toMediaType()

    fun discover(timeoutMs: Int = 1500): List<TvInfo> {
        val found = LinkedHashMap<String, TvInfo>()
        runCatching {
            DatagramSocket().use { ds ->
                ds.broadcast = true; ds.soTimeout = 300
                val msg = "EPTV?".toByteArray()
                val targets = LinkedHashSet<InetAddress>()
                targets.add(InetAddress.getByName("255.255.255.255"))
                runCatching { NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }.forEach { ni -> ni.interfaceAddresses.mapNotNull { it.broadcast }.forEach { targets.add(it) } } }
                val end = System.currentTimeMillis() + timeoutMs
                var sent = 0L
                val buf = ByteArray(512)
                while (System.currentTimeMillis() < end) {
                    if (System.currentTimeMillis() - sent > 500) { targets.forEach { runCatching { ds.send(DatagramPacket(msg, msg.size, it, RemoteProto.UDP_PORT)) } }; sent = System.currentTimeMillis() }
                    try {
                        val p = DatagramPacket(buf, buf.size); ds.receive(p)
                        val j = JSONObject(String(p.data, 0, p.length))
                        val ip = p.address.hostAddress ?: continue
                        found[ip] = TvInfo(j.optString("name", "TV"), ip, j.optInt("port", RemoteProto.HTTP_PORT), j.optString("fp"))
                    } catch (_: java.net.SocketTimeoutException) {} catch (_: Exception) {}
                }
            }
        }
        return found.values.toList()
    }

    /** Pide pareo con el código de la TV; devuelve la llave (token) o null si el código no es el correcto. */
    fun pair(client: OkHttpClient, tv: TvInfo, code: String): String? = runCatching {
        client.newBuilder().callTimeout(java.time.Duration.ofSeconds(4)).build()
            .newCall(Request.Builder().url("http://${tv.ip}:${tv.port}/pair").post(code.trim().toRequestBody(json)).build()).execute().use { r ->
                if (!r.isSuccessful) null else JSONObject(r.body?.string() ?: return@use null).optString("token").ifBlank { null }
            }
    }.getOrNull()

    /** Manda una orden y devuelve el estado que responde la TV (null si no hubo conexión o la llave no vale). */
    fun send(client: OkHttpClient, tv: TvInfo, key: String, cmd: String): String? = runCatching {
        client.newBuilder().callTimeout(java.time.Duration.ofSeconds(4)).build()
            .newCall(Request.Builder().url("http://${tv.ip}:${tv.port}/cmd").header("X-Key", key).post(cmd.toRequestBody(json)).build()).execute().use { r ->
                if (!r.isSuccessful) null else r.body?.string() ?: "{}"
            }
    }.getOrNull()
}
