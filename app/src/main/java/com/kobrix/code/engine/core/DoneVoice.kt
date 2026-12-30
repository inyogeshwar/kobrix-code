package com.kobrix.code.engine.core

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Ported from AgentMT core (`DoneVoice.kt`):
 * Speaks a crisp status alert when an autonomous coding run finishes on-device.
 */
class DoneVoice(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    fun speak(text: String = "Your task is completed.") {
        val t = tts
        if (t != null && ready) {
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kobrix-done")
            return
        }
        pending = text
        if (t == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    runCatching { tts?.language = Locale.getDefault() }
                    pending?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "kobrix-done") }
                }
                pending = null
            }
        }
    }

    fun shutdown() {
        runCatching { tts?.stop(); tts?.shutdown() }
        tts = null
        ready = false
    }
}
