package com.nuevaiptv.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurfaceAdapters
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat
import java.nio.ByteBuffer

/** ¿Está VLC instalado? El reproductor de escritorio usa VLC (reproduce ts, m3u8, mkv, etc.). */
object Vlc {
    val available: Boolean by lazy { runCatching { NativeDiscovery().discover() }.getOrDefault(false) }
}

interface PlayerListener {
    fun onPlayingChanged(playing: Boolean) {}
    fun onError() {}
    fun onBuffering(b: Boolean) {}
    fun onEnded() {}
}

data class TrackInfo(val id: Int, val name: String) { val label: String? get() = name; val language: String? get() = null }

/** Reproductor de escritorio sobre VLC. Los cuadros se dibujan en Compose para poder poner los controles encima. */
class VlcPlayer(userAgent: String, cacheMs: Int) {
    private val factory = MediaPlayerFactory("--no-video-title-show", "--quiet", "--no-osd", "--http-user-agent=$userAgent",
        "--network-caching=$cacheMs", "--live-caching=$cacheMs", "--avcodec-hw=any", "--http-reconnect",
        *(if (System.getenv("EP_VLC_LOG") != null) arrayOf("--verbose=2", "--file-logging", "--logfile=${System.getenv("EP_VLC_LOG")}") else emptyArray()))
    val mp: EmbeddedMediaPlayer = factory.mediaPlayers().newEmbeddedMediaPlayer()
    var frame by mutableStateOf<ImageBitmap?>(null); private set
    var videoW by mutableIntStateOf(16); private set
    var videoH by mutableIntStateOf(9); private set
    private val listeners = mutableListOf<PlayerListener>()
    @Volatile var isPlaying = false; private set
    @Volatile private var released = false
    private var lastUrl: String? = null

    private var bitmap: Bitmap? = null
    private var pixels = ByteArray(0)
    private var info: ImageInfo? = null

    init {
        val fmt = object : BufferFormatCallback {
            private var w = 0; private var h = 0
            override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat { w = sourceWidth; h = sourceHeight; return RV32BufferFormat(sourceWidth, sourceHeight) }
            override fun allocatedBuffers(buffers: Array<ByteBuffer>) {
                pixels = ByteArray(buffers[0].capacity()); info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL); bitmap = Bitmap()
                videoW = w; videoH = h
            }
        }
        val render = RenderCallback { _, bufs, bf ->
            val b = bitmap ?: return@RenderCallback; val i = info ?: return@RenderCallback
            val src = bufs[0]; src.rewind(); src.get(pixels, 0, minOf(pixels.size, src.remaining()))
            b.installPixels(i, pixels, bf.width * 4)
            frame = b.asComposeImageBitmap()
        }
        mp.videoSurface().set(CallbackVideoSurface(fmt, render, true, VideoSurfaceAdapters.getVideoSurfaceAdapter()))
        mp.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun playing(m: MediaPlayer) { isPlaying = true; listeners.forEach { it.onBuffering(false); it.onPlayingChanged(true) } }
            override fun paused(m: MediaPlayer) { isPlaying = false; listeners.forEach { it.onPlayingChanged(false) } }
            override fun stopped(m: MediaPlayer) { isPlaying = false; listeners.forEach { it.onPlayingChanged(false) } }
            override fun buffering(m: MediaPlayer, newCache: Float) { listeners.forEach { it.onBuffering(newCache < 100f) } }
            override fun finished(m: MediaPlayer) { System.err.println("EPDBG finished"); isPlaying = false; listeners.forEach { it.onEnded() } }
            override fun error(m: MediaPlayer) { System.err.println("EPDBG error"); isPlaying = false; listeners.forEach { it.onError() } }
        })
    }

    fun addListener(l: PlayerListener) { listeners.add(l) }
    fun removeListener(l: PlayerListener) { listeners.remove(l) }

    fun open(url: String, startMs: Long = 0) {
        System.err.println("EPDBG open $url")
        lastUrl = url
        listeners.forEach { it.onBuffering(true) }
        if (startMs > 0) mp.media().play(url, ":start-time=${startMs / 1000.0}") else mp.media().play(url)
    }
    fun retry(posMs: Long) { lastUrl?.let { open(it, posMs) } }
    fun play() { mp.controls().play() }
    fun pause() { if (mp.status().isPlaying) mp.controls().pause() }
    val currentPosition: Long get() = mp.status().time().coerceAtLeast(0)
    val duration: Long get() = mp.status().length().coerceAtLeast(0)
    fun seekTo(ms: Long) { mp.controls().setTime(ms.coerceAtLeast(0)) }
    fun setSpeed(r: Float) { mp.controls().setRate(r) }
    var volume: Int get() = mp.audio().volume(); set(v) { mp.audio().setVolume(v.coerceIn(0, 200)) }

    fun audioTracks(): List<TrackInfo> = mp.audio().trackDescriptions().filter { it.id() >= 0 }.map { TrackInfo(it.id(), it.description()) }
    fun selectedAudio(): Int = mp.audio().track()
    fun selectAudio(id: Int) { mp.audio().setTrack(id) }
    fun subTracks(): List<TrackInfo> = mp.subpictures().trackDescriptions().filter { it.id() >= 0 }.map { TrackInfo(it.id(), it.description()) }
    fun selectedSub(): Int = mp.subpictures().track()
    fun selectSub(id: Int) { mp.subpictures().setTrack(id) }   // -1 = desactivados

    fun release() {
        if (released) return; released = true
        listeners.clear()
        Thread { runCatching { mp.controls().stop(); mp.release(); factory.release() } }.start()
    }
}

/** Dibuja el video según el modo de pantalla: fit (original), fill (estirar), zoom, 16:9, 4:3. */
@Composable
fun VideoSurface(p: VlcPlayer, mode: String, modifier: Modifier = Modifier.fillMaxSize()) {
    val f = p.frame
    Canvas(modifier) {
        val img = f ?: return@Canvas
        val cw = size.width; val ch = size.height
        val vw = p.videoW.toFloat(); val vh = p.videoH.toFloat()
        val target = when (mode) { "16:9" -> 16f / 9f; "4:3" -> 4f / 3f; else -> vw / vh }
        val (dw, dh) = when (mode) {
            "fill" -> cw to ch
            "zoom" -> { val s = maxOf(cw / (vh * target), ch / vh); (vh * target * s) to (vh * s) }
            else -> { val s = minOf(cw / (vh * target), ch / vh); (vh * target * s) to (vh * s) }
        }
        clipRect {
            drawImage(img, srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height),
                dstOffset = IntOffset(((cw - dw) / 2).toInt(), ((ch - dh) / 2).toInt()), dstSize = IntSize(dw.toInt(), dh.toInt()))
        }
    }
}
