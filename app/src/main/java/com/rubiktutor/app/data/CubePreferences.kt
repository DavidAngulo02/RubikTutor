// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.data

import android.content.Context
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.FaceLabelMode

data class SavedSession(
    val cube: CubeState,
    val stepIndex: Int,
    val focusMode: Boolean,
    val showSymbols: Boolean,
    val showDetailedWhy: Boolean,
    val playSpeed: Float,
    val voiceEnabled: Boolean,
    val faceLabelMode: FaceLabelMode
)

class CubePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "rubiktutor_prefs",
        Context.MODE_PRIVATE
    )

    fun saveSession(
        cube: CubeState,
        stepIndex: Int,
        focusMode: Boolean,
        showSymbols: Boolean,
        showDetailedWhy: Boolean,
        playSpeed: Float,
        voiceEnabled: Boolean,
        faceLabelMode: FaceLabelMode
    ) {
        prefs.edit()
            .putString(KEY_CUBE, cube.serialize())
            .putInt(KEY_STEP, stepIndex)
            .putBoolean(KEY_FOCUS, focusMode)
            .putBoolean(KEY_SYMBOLS, showSymbols)
            .putBoolean(KEY_DETAILED, showDetailedWhy)
            .putFloat(KEY_SPEED, playSpeed)
            .putBoolean(KEY_VOICE, voiceEnabled)
            .putString(KEY_LABEL_MODE, faceLabelMode.name)
            .apply()
    }

    fun loadSession(): SavedSession? {
        val rawCube = prefs.getString(KEY_CUBE, null) ?: return null
        val cube = CubeState.deserialize(rawCube) ?: return null
        val modeName = prefs.getString(KEY_LABEL_MODE, FaceLabelMode.HANDS.name)
        val labelMode = FaceLabelMode.entries.firstOrNull { it.name == modeName } ?: FaceLabelMode.HANDS
        return SavedSession(
            cube = cube,
            stepIndex = prefs.getInt(KEY_STEP, 0).coerceAtLeast(0),
            focusMode = prefs.getBoolean(KEY_FOCUS, true),
            showSymbols = prefs.getBoolean(KEY_SYMBOLS, false),
            showDetailedWhy = prefs.getBoolean(KEY_DETAILED, false),
            playSpeed = prefs.getFloat(KEY_SPEED, 1.0f),
            voiceEnabled = prefs.getBoolean(KEY_VOICE, false),
            faceLabelMode = labelMode
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_CUBE)
            .remove(KEY_STEP)
            .apply()
    }

    companion object {
        private const val KEY_CUBE = "saved_cube"
        private const val KEY_STEP = "saved_step"
        private const val KEY_FOCUS = "pref_focus"
        private const val KEY_SYMBOLS = "pref_symbols"
        private const val KEY_DETAILED = "pref_detailed"
        private const val KEY_SPEED = "pref_speed"
        private const val KEY_VOICE = "pref_voice"
        private const val KEY_LABEL_MODE = "pref_label_mode"
    }
}
