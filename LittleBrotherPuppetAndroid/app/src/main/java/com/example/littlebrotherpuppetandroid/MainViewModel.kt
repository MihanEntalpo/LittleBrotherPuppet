package com.example.littlebrotherpuppetandroid

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _settings = MutableStateFlow(SettingsStore.load(application))
    val settings: StateFlow<AppSettings> = _settings

    val stats: StateFlow<StatsState> = LogRepository.stats

    fun updateSettings(settings: AppSettings) {
        _settings.value = settings
        SettingsStore.save(getApplication(), settings)
    }

    fun updateScriptSettings(scriptId: ScriptId, transform: (ScriptSettings) -> ScriptSettings) {
        val updated = _settings.value.updateScript(scriptId, transform(_settings.value.scriptSettings(scriptId)))
        updateSettings(updated)
    }
}
