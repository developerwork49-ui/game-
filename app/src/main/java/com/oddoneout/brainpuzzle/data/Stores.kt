package com.oddoneout.brainpuzzle.data

import android.content.Context
import androidx.core.content.edit
import com.oddoneout.brainpuzzle.game.Progress
import com.oddoneout.brainpuzzle.game.ProgressCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists [Progress] as a small JSON document in SharedPreferences.
 * Everything stays on the device; nothing is sent anywhere.
 */
class ProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)
    private val _progress = MutableStateFlow(ProgressCodec.decode(prefs.getString(KEY, null)))
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    val current: Progress get() = _progress.value

    @Synchronized
    fun update(transform: (Progress) -> Progress) {
        val next = transform(_progress.value)
        if (next != _progress.value) {
            _progress.value = next
            prefs.edit { putString(KEY, ProgressCodec.encode(next)) }
        }
    }

    fun reset() = update { Progress() }

    private companion object {
        const val KEY = "progress_v1"
    }
}

data class Settings(val sound: Boolean = true, val haptics: Boolean = true, val seenTutorial: Boolean = false)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(
        Settings(
            sound = prefs.getBoolean("sound", true),
            haptics = prefs.getBoolean("haptics", true),
            seenTutorial = prefs.getBoolean("seenTutorial", false),
        ),
    )
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    val current: Settings get() = _settings.value

    fun update(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit {
            putBoolean("sound", next.sound)
            putBoolean("haptics", next.haptics)
            putBoolean("seenTutorial", next.seenTutorial)
        }
    }
}
