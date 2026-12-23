package com.nuevaiptv.app.data

import java.io.File

/** Carpetas de la app en cada sistema: datos (cuenta, perfiles) y caché (catálogo, imágenes). */
object AppPaths {
    private val home = System.getProperty("user.home")
    private val os = System.getProperty("os.name").lowercase()
    val dataDir: File = File(when {
        os.contains("mac") -> "$home/Library/Application Support/EP"
        os.contains("win") -> (System.getenv("APPDATA") ?: "$home/AppData/Roaming") + "/EP"
        else -> "$home/.local/share/EP"
    })
    val cacheDir: File = File(when {
        os.contains("mac") -> "$home/Library/Caches/EP"
        os.contains("win") -> (System.getenv("LOCALAPPDATA") ?: "$home/AppData/Local") + "/EP/cache"
        else -> "$home/.cache/EP"
    })
}
