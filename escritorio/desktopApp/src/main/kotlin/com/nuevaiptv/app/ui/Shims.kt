package com.nuevaiptv.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource

/** Carga una imagen empaquetada con la app (carpeta resources/). */
@Composable
fun resPainter(path: String): Painter = remember(path) { BitmapPainter(useResource(path, ::loadImageBitmap)) }

/** Sustituto sin sonido del generador de tonos de Android (juegos). */
class ToneStub {
    fun startTone(tone: Int, ms: Int) { runCatching { java.awt.Toolkit.getDefaultToolkit().beep() } }
    fun release() {}
    companion object { const val TONE_DTMF_1 = 1; const val TONE_DTMF_5 = 5; const val TONE_DTMF_9 = 9; const val TONE_DTMF_D = 13; const val TONE_CDMA_ABBR_ALERT = 97 }
}

/** Aviso cuando VLC no está instalado (el reproductor de escritorio lo necesita). */
@Composable
fun NoVlc(onBack: () -> Unit) {
    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).padding(32.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        androidx.compose.material3.Text(t("Falta instalar VLC", "VLC is not installed"), color = androidx.compose.ui.graphics.Color.White, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
        androidx.compose.material3.Text(t("EP usa VLC para reproducir video. Instálalo (gratis) desde videolan.org y vuelve a abrir EP.", "EP uses VLC to play video. Install it (free) from videolan.org and reopen EP."), color = Pal.dim, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(16.dp))
        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            Pill(t("Abrir videolan.org", "Open videolan.org"), onClick = { openUrl("https://www.videolan.org/vlc/") })
            Pill(t("Volver", "Back"), onClick = onBack)
        }
    }
}
