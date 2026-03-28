package com.example.littlebrotherpuppetandroid

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.littlebrotherpuppetandroid.ui.theme.LittleBrotherPuppetAndroidTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LittleBrotherPuppetAndroidTheme {
                val settings by viewModel.settings.collectAsState()
                val stats by viewModel.stats.collectAsState()
                LittleBrotherPuppetApp(
                    settings = settings,
                    stats = stats,
                    onOpenAccessibilitySettings = ::openAccessibilitySettings,
                    onUpdateScriptSettings = viewModel::updateScriptSettings,
                )
            }
        }
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
}
