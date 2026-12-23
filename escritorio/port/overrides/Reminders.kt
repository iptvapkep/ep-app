package com.nuevaiptv.app

/** Recordatorio de un programa de la guía. En escritorio por ahora solo se guarda la lista (sin notificación del sistema). */
data class Reminder(val chId: String, val chName: String, val title: String, val start: Long)

object Reminders {
    const val LEAD_SECS = 120L
    fun id(r: Reminder) = (r.chId + "|" + r.start).hashCode()
    fun schedule(r: Reminder) {}
    fun cancel(r: Reminder) {}
}

/** Constantes de teclas de Android que usa el control remoto ("Controla tu TV"); en escritorio no se inyectan teclas. */
object AKey {
    const val KEYCODE_DPAD_UP = 19; const val KEYCODE_DPAD_DOWN = 20; const val KEYCODE_DPAD_LEFT = 21; const val KEYCODE_DPAD_RIGHT = 22
    const val KEYCODE_DPAD_CENTER = 23; const val KEYCODE_BACK = 4; const val KEYCODE_MENU = 82
    const val KEYCODE_MEDIA_PLAY_PAUSE = 85; const val KEYCODE_MEDIA_FAST_FORWARD = 90; const val KEYCODE_MEDIA_REWIND = 89
    const val KEYCODE_MEDIA_NEXT = 87; const val KEYCODE_MEDIA_PREVIOUS = 88
}
object AudioStub {
    const val STREAM_MUSIC = 3; const val ADJUST_RAISE = 1; const val ADJUST_LOWER = -1; const val ADJUST_TOGGLE_MUTE = 101; const val FLAG_SHOW_UI = 1
    fun adjustStreamVolume(a: Int, b: Int, c: Int) {}
}
