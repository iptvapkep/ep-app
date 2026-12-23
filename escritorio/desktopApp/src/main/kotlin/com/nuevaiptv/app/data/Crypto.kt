package com.nuevaiptv.app.data

import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifra datos sensibles (usuario, clave, PIN) con AES-GCM. La llave se crea una vez y se guarda en la carpeta de datos del usuario
 * con permisos solo para él. Texto cifrado = "v1:" + base64(iv + datos). Sin ese prefijo se toma como dato sin cifrar.
 */
object Crypto {
    private const val PREFIX = "v1:"
    var keyFile: File = File(AppPaths.dataDir, "ep.key")

    private val key: SecretKeySpec? by lazy {
        runCatching {
            val f = keyFile
            val raw = if (f.exists() && f.length() == 32L) f.readBytes() else ByteArray(32).also {
                SecureRandom().nextBytes(it); f.parentFile?.mkdirs(); f.writeBytes(it)
                runCatching { f.setReadable(false, false); f.setReadable(true, true); f.setWritable(false, false); f.setWritable(true, true) }
            }
            SecretKeySpec(raw, "AES")
        }.getOrNull()
    }

    fun isEncrypted(s: String?) = s != null && s.startsWith(PREFIX)

    fun enc(plain: String): String {
        if (plain.isEmpty()) return plain
        val k = key ?: return plain
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, k) }
            PREFIX + Base64.getEncoder().encodeToString(c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)))
        } catch (_: Exception) { plain }
    }

    /** Devuelve el texto original; null si estaba cifrado y no se pudo descifrar. */
    fun dec(stored: String?): String? {
        if (stored == null) return null
        if (!stored.startsWith(PREFIX)) return stored
        val k = key ?: return null
        return try {
            val raw = Base64.getDecoder().decode(stored.removePrefix(PREFIX))
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, raw, 0, 12)) }
            String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
        } catch (_: Exception) { null }
    }
}
