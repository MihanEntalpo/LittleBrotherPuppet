package com.example.androidpackageguianalyzer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import com.example.androidpackageguianalyzer.ui.theme.AndroidPackageGuiAnalyzerTheme
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AndroidPackageGuiAnalyzerTheme {
                val screenState = remember { mutableStateOf(Screen.Settings) }
                val settings by viewModel.settings.collectAsState()
                val inspectorData by viewModel.inspectorData.collectAsState()
                val stats by viewModel.stats.collectAsState()
                val apps by viewModel.apps.collectAsState()

                Scaffold(modifier = Modifier.fillMaxSize()) { _ ->
                    when (screenState.value) {
                        Screen.Settings -> SettingsScreen(
                            settings = settings,
                            apps = apps,
                            onSettingsChanged = { viewModel.updateSettings(it) },
                            onOpenAccessibilitySettings = { openAccessibilitySettings() },
                            onOpenInspector = { screenState.value = Screen.Inspector },
                            onOpenDebug = { screenState.value = Screen.Debug },
                            onExportLogs = { exportLogs() },
                            onClearLogs = { viewModel.clearLogs() },
                            onLoadApps = { viewModel.loadInstalledApps() },
                        )
                        Screen.Inspector -> InspectorScreen(
                            settings = settings,
                            inspectorData = inspectorData,
                            onBack = { screenState.value = Screen.Settings },
                            onReloadRequested = { fromAssets -> viewModel.reloadInspectorData(fromAssets) },
                        )
                        Screen.Debug -> DebugScreen(
                            stats = stats,
                            onBack = { screenState.value = Screen.Settings },
                        )
                    }
                }
            }
        }
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun exportLogs() {
        val file = File(filesDir, "access_tree.jsonl")
        if (!file.exists()) {
            AccessTreeLog.w("No log file to export")
            return
        }
        val uri: Uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.export_logs)))
    }
}

private enum class Screen {
    Settings,
    Inspector,
    Debug,
}
