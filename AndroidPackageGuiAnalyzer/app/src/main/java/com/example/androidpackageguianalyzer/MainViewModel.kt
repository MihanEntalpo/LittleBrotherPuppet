package com.example.androidpackageguianalyzer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val jsonlLogger = JsonlLogger(application)

    private val _settings = MutableStateFlow(SettingsStore.load(application))
    val settings: StateFlow<SettingsStore.Settings> = _settings

    private val _inspectorData = MutableStateFlow(InspectorData())
    val inspectorData: StateFlow<InspectorData> = _inspectorData

    val stats: StateFlow<StatsState> = LogRepository.stats
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps

    fun updateSettings(settings: SettingsStore.Settings) {
        _settings.value = settings
        SettingsStore.save(getApplication(), settings)
    }

    fun reloadInspectorData(fromAssets: Boolean) {
        viewModelScope.launch {
            val lines = withContext(Dispatchers.IO) { jsonlLogger.readAllLines(fromAssets) }
            val parsed = withContext(Dispatchers.Default) { JsonlParser.parse(lines) }
            _inspectorData.value = parsed
        }
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            jsonlLogger.clear()
            LogRepository.clear()
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = getApplication<Application>().packageManager
            val apps = pm.getInstalledApplications(0)
                .map { app ->
                    val label = app.loadLabel(pm)?.toString() ?: app.packageName
                    AppEntry(label = label, packageName = app.packageName)
                }
                .sortedWith(compareBy<AppEntry> { it.label.lowercase() }.thenBy { it.packageName })

            _apps.value = apps
        }
    }
}
