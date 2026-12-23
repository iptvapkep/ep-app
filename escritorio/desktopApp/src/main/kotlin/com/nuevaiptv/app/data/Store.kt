package com.nuevaiptv.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Todo se guarda solo en el dispositivo (preferencias privadas de la app). */
class Store(private val sp: Prefs) {

    init { migrate() }

    /** Datos guardados antes de esta versión (sin cifrar) se leen y se vuelven a guardar cifrados, sin pedir iniciar sesión otra vez. */
    private fun migrate() {
        runCatching {
            val acc = sp.getString("account", null)
            if (acc != null && !Crypto.isEncrypted(acc)) loadAccount()?.let { saveAccount(it) }
            val st = sp.getString("settings", null)
            if (st != null && (JSONObject(st).let { !Crypto.isEncrypted(it.optString("adultPin")) && it.optString("adultPin").isNotEmpty() ||
                    !Crypto.isEncrypted(it.optString("tmdbKey")) && it.optString("tmdbKey").isNotEmpty() })) saveSettings(loadSettings())
            val pr = sp.getString("profiles", null)
            if (pr != null) { val a = JSONArray(pr); var plain = false
                for (i in 0 until a.length()) { val p = a.getJSONObject(i).optString("pin"); if (p.isNotEmpty() && !Crypto.isEncrypted(p)) plain = true }
                if (plain) saveProfiles(loadProfiles()) }
        }
    }

    // ---- cuenta ----
    fun loadAccount(): Account? {
        val j = Crypto.dec(sp.getString("account", null)) ?: return null
        return runCatching {
            val o = JSONObject(j)
            val fm = o.optJSONArray("formats")
            Account(o.getString("server"), o.getString("user"), o.getString("pass"),
                List(fm?.length() ?: 0) { fm!!.getString(it) }, o.optString("status"), o.optLong("expiry"), o.optString("maxConn"))
        }.getOrNull()
    }
    fun saveAccount(a: Account?) {
        if (a == null) { sp.edit().remove("account").apply(); return }
        val o = JSONObject().put("server", a.server).put("user", a.user).put("pass", a.pass)
            .put("formats", JSONArray(a.formats)).put("status", a.status).put("expiry", a.expiry).put("maxConn", a.maxConn)
        sp.edit().putString("account", Crypto.enc(o.toString())).apply()
    }

    // ---- ajustes ----
    fun loadSettings(): Settings {
        val j = sp.getString("settings", null) ?: return Settings()
        return runCatching {
            val o = JSONObject(j); val d = Settings()
            Settings(
                o.optString("theme", d.theme), o.optString("lang", d.lang), o.optDouble("fontScale", 1.0).toFloat(),
                o.optInt("safeMargin", 0), o.optString("resize", d.resize), o.optString("audioLang", ""),
                o.optBoolean("subsOn", false), o.optString("subLang", ""), o.optDouble("subSize", 1.0).toFloat(),
                o.optString("subColor", d.subColor), o.optString("subBg", d.subBg), o.optBoolean("autoResume", true),
                o.optBoolean("autoNext", true), o.optBoolean("adultEnabled", false), Crypto.dec(o.optString("adultPin", "")) ?: "",
                Crypto.dec(o.optString("tmdbKey", "")) ?: "", o.optString("tmdbRegion", "MX"), o.optString("bufferMode", "normal"),
                m3uUrl = Crypto.dec(o.optString("m3uUrl", "")) ?: "",
                liveFormat = o.optString("liveFormat", "ts"), liveView = o.optString("liveView", "list"), sportPref = o.optString("sportPref", ""),
                remoteMode = o.optInt("remoteMode", -1), tvName = o.optString("tvName", ""),
            )
        }.getOrDefault(Settings())
    }
    fun saveSettings(s: Settings) {
        val o = JSONObject().put("theme", s.theme).put("lang", s.lang).put("fontScale", s.fontScale.toDouble())
            .put("safeMargin", s.safeMargin).put("resize", s.resize).put("audioLang", s.audioLang).put("subsOn", s.subsOn)
            .put("subLang", s.subLang).put("subSize", s.subSize.toDouble()).put("subColor", s.subColor).put("subBg", s.subBg)
            .put("autoResume", s.autoResume).put("autoNext", s.autoNext).put("adultEnabled", s.adultEnabled)
            .put("adultPin", Crypto.enc(s.adultPin)).put("tmdbKey", Crypto.enc(s.tmdbKey)).put("tmdbRegion", s.tmdbRegion).put("bufferMode", s.bufferMode).put("m3uUrl", Crypto.enc(s.m3uUrl)).put("liveFormat", s.liveFormat).put("liveView", s.liveView).put("sportPref", s.sportPref).put("remoteMode", s.remoteMode).put("tvName", s.tvName)
        sp.edit().putString("settings", o.toString()).apply()
    }

    // ---- perfiles ----
    fun loadProfiles(): List<Profile> {
        val j = sp.getString("profiles", null)
        if (j == null) return listOf(Profile("p1", "Perfil 1", 0xFFE5202B))
        return runCatching {
            val a = JSONArray(j)
            List(a.length()) {
                val o = a.getJSONObject(it)
                Profile(o.getString("id"), o.getString("name"), o.optLong("color", 0xFFE5202B),
                    Crypto.dec(o.optString("pin"))?.ifBlank { null }, o.optBoolean("kids"), o.optString("avatar", ""), o.optString("audioLang", ""), o.optString("subLang", ""), o.optBoolean("subsOn", false), o.optDouble("subSize", 1.0).toFloat())
            }
        }.getOrDefault(listOf(Profile("p1", "Perfil 1", 0xFFE5202B)))
    }
    fun saveProfiles(l: List<Profile>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color).put("pin", Crypto.enc(it.pin ?: "")).put("kids", it.kids).put("avatar", it.avatar).put("audioLang", it.audioLang).put("subLang", it.subLang).put("subsOn", it.subsOn).put("subSize", it.subSize.toDouble())) }
        sp.edit().putString("profiles", a.toString()).apply()
    }
    var lastSync: Long
        get() = sp.getLong("lastSync", 0L)
        set(v) { sp.edit().putLong("lastSync", v).apply() }
    var currentProfileId: String?
        get() = sp.getString("currentProfile", null)
        set(v) { sp.edit().putString("currentProfile", v).apply() }

    // ---- progreso por perfil ----
    fun loadProgress(pid: String): Map<String, Progress> {
        val j = sp.getString("progress_$pid", null) ?: return emptyMap()
        return runCatching {
            val a = JSONArray(j)
            buildMap {
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    val p = Progress(o.getString("key"), Kind.valueOf(o.getString("kind")), o.getString("mediaId"), o.getString("name"),
                        o.optString("poster").ifBlank { null }, o.optString("ext"), o.optString("epId").ifBlank { null },
                        o.optInt("season"), o.optInt("epNum"), o.optString("epTitle").ifBlank { null },
                        o.optLong("pos"), o.optLong("dur"), o.optLong("ts"))
                    put(p.key, p)
                }
            }
        }.getOrDefault(emptyMap())
    }
    fun saveProgress(pid: String, m: Map<String, Progress>) {
        val a = JSONArray()
        m.values.sortedByDescending { it.ts }.take(300).forEach {
            a.put(JSONObject().put("key", it.key).put("kind", it.kind.name).put("mediaId", it.mediaId).put("name", it.name)
                .put("poster", it.poster ?: "").put("ext", it.ext).put("epId", it.epId ?: "").put("season", it.season)
                .put("epNum", it.epNum).put("epTitle", it.epTitle ?: "").put("pos", it.pos).put("dur", it.dur).put("ts", it.ts))
        }
        sp.edit().putString("progress_$pid", a.toString()).apply()
    }
    fun loadSet(name: String, pid: String): Set<String> = sp.getStringSet("${name}_$pid", emptySet()) ?: emptySet()
    fun saveSet(name: String, pid: String, v: Set<String>) { sp.edit().putStringSet("${name}_$pid", v).apply() }
    fun loadList(name: String, pid: String): List<String> =
        (sp.getString("${name}_$pid", "") ?: "").split("\n").filter { it.isNotBlank() }
    fun saveList(name: String, pid: String, v: List<String>) { sp.edit().putString("${name}_$pid", v.joinToString("\n")).apply() }
    fun clearHistory(pid: String) {
        sp.edit().remove("progress_$pid").remove("watched_$pid").remove("recentLive_$pid").remove("liveCount_$pid").remove("searches_$pid").apply()
    }

    // ---- canales más vistos (cuántas veces abriste cada uno, por perfil) ----
    fun loadCounts(pid: String): Map<String, Int> = runCatching {
        val o = JSONObject(sp.getString("liveCount_$pid", "{}") ?: "{}")
        buildMap { o.keys().forEach { put(it, o.optInt(it)) } }
    }.getOrDefault(emptyMap())
    fun saveCounts(pid: String, m: Map<String, Int>) {
        val o = JSONObject(); m.entries.sortedByDescending { it.value }.take(400).forEach { o.put(it.key, it.value) }
        sp.edit().putString("liveCount_$pid", o.toString()).apply()
    }

    // ---- récords de los juegos de la casa ----
    fun gameBest(id: String): Int = sp.getInt("best_$id", 0)
    fun setGameBest(id: String, v: Int) { sp.edit().putInt("best_$id", v).apply() }

    // ---- TV vinculada (teléfono) y llaves de los teléfonos pareados (TV) ----
    fun loadTv(): Pair<TvInfo, String>? = runCatching {
        val o = JSONObject(Crypto.dec(sp.getString("tv", null)) ?: return null)
        TvInfo(o.getString("name"), o.getString("ip"), o.optInt("port", RemoteProto.HTTP_PORT), o.optString("fp")) to o.getString("key")
    }.getOrNull()
    fun saveTv(tv: TvInfo?, key: String = "") {
        if (tv == null) { sp.edit().remove("tv").apply(); return }
        sp.edit().putString("tv", Crypto.enc(JSONObject().put("name", tv.name).put("ip", tv.ip).put("port", tv.port).put("fp", tv.fp).put("key", key).toString())).apply()
    }
    fun loadTokens(): MutableSet<String> = (Crypto.dec(sp.getString("tokens", null)) ?: "").split(",").filter { it.isNotBlank() }.toMutableSet()
    fun saveTokens(s: Set<String>) { sp.edit().putString("tokens", Crypto.enc(s.joinToString(","))).apply() }

    // ---- Recordatorios de la guía ----
    fun loadReminders(): List<com.nuevaiptv.app.Reminder> = runCatching {
        val a = JSONArray(sp.getString("reminders", "[]"))
        (0 until a.length()).map { val o = a.getJSONObject(it); com.nuevaiptv.app.Reminder(o.getString("c"), o.getString("n"), o.getString("t"), o.getLong("s")) }
            .filter { it.start * 1000 > System.currentTimeMillis() - 60_000 }
    }.getOrDefault(emptyList())
    fun saveReminders(l: List<com.nuevaiptv.app.Reminder>) {
        val a = JSONArray(); l.forEach { a.put(JSONObject().put("c", it.chId).put("n", it.chName).put("t", it.title).put("s", it.start)) }
        sp.edit().putString("reminders", a.toString()).apply()
    }
    fun removeReminder(chId: String, start: Long) = saveReminders(loadReminders().filterNot { it.chId == chId && it.start == start })
}
