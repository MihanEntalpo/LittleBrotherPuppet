package com.example.androidpackageguianalyzer

import android.content.Context
import android.content.SharedPreferences

object SettingsStore {
    private const val PREFS_NAME = "access_tree_settings"
    private const val KEY_TARGET_PACKAGE = "target_package"
    private const val KEY_ENABLE_LOGGING = "enable_logging"
    private const val KEY_MASK_TEXT = "mask_text"
    private const val KEY_WRITE_JSONL = "write_jsonl"
    private const val KEY_WRITE_LOGCAT = "write_logcat"
    private const val KEY_FOREGROUND_ONLY = "foreground_only"
    private const val KEY_CAPTURE_FULL_TREE = "capture_full_tree"
    private const val KEY_MOCK_MODE = "mock_mode"
    private const val KEY_SCRIPT_SKIP_MAX_CHANNELS = "script_skip_max_channels"

    data class Settings(
        val targetPackage: String,
        val enableLogging: Boolean,
        val maskText: Boolean,
        val writeJsonl: Boolean,
        val writeLogcat: Boolean,
        val foregroundOnly: Boolean,
        val captureFullTree: Boolean,
        val mockMode: Boolean,
        val scriptSkipMaxChannels: Boolean,
    )

    fun load(context: Context): Settings {
        val prefs = prefs(context)
        return Settings(
            targetPackage = prefs.getString(KEY_TARGET_PACKAGE, "") ?: "",
            enableLogging = prefs.getBoolean(KEY_ENABLE_LOGGING, true),
            maskText = prefs.getBoolean(KEY_MASK_TEXT, true),
            writeJsonl = prefs.getBoolean(KEY_WRITE_JSONL, true),
            writeLogcat = prefs.getBoolean(KEY_WRITE_LOGCAT, true),
            foregroundOnly = prefs.getBoolean(KEY_FOREGROUND_ONLY, true),
            captureFullTree = prefs.getBoolean(KEY_CAPTURE_FULL_TREE, true),
            mockMode = prefs.getBoolean(KEY_MOCK_MODE, false),
            scriptSkipMaxChannels = prefs.getBoolean(KEY_SCRIPT_SKIP_MAX_CHANNELS, false),
        )
    }

    fun save(context: Context, settings: Settings) {
        prefs(context).edit()
            .putString(KEY_TARGET_PACKAGE, settings.targetPackage)
            .putBoolean(KEY_ENABLE_LOGGING, settings.enableLogging)
            .putBoolean(KEY_MASK_TEXT, settings.maskText)
            .putBoolean(KEY_WRITE_JSONL, settings.writeJsonl)
            .putBoolean(KEY_WRITE_LOGCAT, settings.writeLogcat)
            .putBoolean(KEY_FOREGROUND_ONLY, settings.foregroundOnly)
            .putBoolean(KEY_CAPTURE_FULL_TREE, settings.captureFullTree)
            .putBoolean(KEY_MOCK_MODE, settings.mockMode)
            .putBoolean(KEY_SCRIPT_SKIP_MAX_CHANNELS, settings.scriptSkipMaxChannels)
            .apply()
    }

    fun registerListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(context: Context, listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
}
