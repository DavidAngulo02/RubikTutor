// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.core.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Offline Spanish Text-to-Speech helper so beginners can follow physical hand instructions
 * without taking their eyes off the Rubik's cube.
 */
class SpanishTtsHelper(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready: Boolean = false

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ready = false
            return
        }
        val engine = tts ?: return
        val mx = Locale.Builder().setLanguage("es").setRegion("MX").build()
        val es = Locale.Builder().setLanguage("es").build()
        val resMx = engine.setLanguage(mx)
        if (resMx == TextToSpeech.LANG_MISSING_DATA || resMx == TextToSpeech.LANG_NOT_SUPPORTED) {
            val resEs = engine.setLanguage(es)
            ready = resEs != TextToSpeech.LANG_MISSING_DATA && resEs != TextToSpeech.LANG_NOT_SUPPORTED
        } else {
            ready = true
        }
        engine.setSpeechRate(0.95f)
    }

    fun speak(text: String) {
        if (!ready) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rubiktutor_step")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
