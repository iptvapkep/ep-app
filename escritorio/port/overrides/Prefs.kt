package com.nuevaiptv.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Preferencias guardadas en un archivo JSON dentro de la carpeta de datos del usuario (equivale a SharedPreferences). */
class Prefs(private val file: File) {
    private val map = LinkedHashMap<String, Any>()
    init {
        runCatching {
            if (file.exists()) {
                val o = JSONObject(file.readText())
                for (k in o.keys()) {
                    val v = o.get(k)
                    map[k] = if (v is JSONArray) List(v.length()) { v.getString(it) }.toSet() else v
                }
            }
        }
    }
    @Synchronized private fun flush() {
        runCatching {
            file.parentFile?.mkdirs()
            val o = JSONObject()
            for ((k, v) in map) o.put(k, if (v is Set<*>) JSONArray(v.toList()) else v)
            val tmp = File(file.path + ".tmp"); tmp.writeText(o.toString()); tmp.renameTo(file)
        }
    }
    @Synchronized fun getString(k: String, d: String?): String? = map[k] as? String ?: d
    @Synchronized fun getLong(k: String, d: Long): Long = (map[k] as? Number)?.toLong() ?: d
    @Synchronized fun getInt(k: String, d: Int): Int = (map[k] as? Number)?.toInt() ?: d
    @Suppress("UNCHECKED_CAST") @Synchronized fun getStringSet(k: String, d: Set<String>?): Set<String>? = (map[k] as? Set<String>) ?: d
    inner class Editor {
        private val ops = ArrayList<() -> Unit>()
        fun putString(k: String, v: String?) = apply { ops.add { if (v == null) map.remove(k) else map[k] = v } }
        fun putInt(k: String, v: Int) = apply { ops.add { map[k] = v } }
        fun putLong(k: String, v: Long) = apply { ops.add { map[k] = v } }
        fun putStringSet(k: String, v: Set<String>?) = apply { ops.add { if (v == null) map.remove(k) else map[k] = v.toSet() } }
        fun remove(k: String) = apply { ops.add { map.remove(k) } }
        fun apply() { synchronized(this@Prefs) { ops.forEach { it() }; flush() } }
    }
    fun edit() = Editor()
}
